package dev.padviewer.overlay

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.padviewer.shizuku.ShizukuBridge
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Lighting of the Vader 5 Pro's lower LED strip, read from Flydroid PAD (which talks to
 * the controller). The controller plays a list of stored frames in a loop; this replays
 * the same frames so the overlay shows what the strip is showing.
 *
 * Frame layout (Flydroid PAD's LedConfig): 3,4 loop start/end frame, 5 frame length,
 * 6 brightness 0..100, 7 LEDs per frame, 8 effect id, frames from byte 20 (RGB per LED).
 */
object LedSync {
    const val AUTHORITY = "dev.flydroid.pad.lights"
    private val URI: Uri = Uri.parse("content://$AUTHORITY/current")

    /** Length of one frame per unit of the "frame length" byte (not documented; approximate). */
    private const val MS_PER_UNIT = 10L

    enum class Status { UNAVAILABLE, NO_DATA, SYNCED }

    /** Where the lighting came from. */
    enum class Source { FLYDROID, BACKUP }

    class Anim(
        val frames: Array<IntArray>,
        val loopStart: Int,
        val loopEnd: Int,
        val frameMs: Long,
        val effect: Int,
        val brightness: Int,
        val slot: Int,
        val connected: Boolean,
        val source: Source,
    ) {
        val animated: Boolean = loopEnd > loopStart &&
            (loopStart..loopEnd).any { !frames[it].contentEquals(frames[loopStart]) }
    }

    var status by mutableStateOf(Status.UNAVAILABLE)
        private set
    var anim by mutableStateOf<Anim?>(null)
        private set

    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var users = 0
    private val poll = object : Runnable {
        override fun run() {
            refresh()
            main.postDelayed(this, 30_000)
        }
    }
    private val observer = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = refresh()
    }

    fun addListener(l: () -> Unit) {
        listeners += l
    }

    fun removeListener(l: () -> Unit) {
        listeners -= l
    }

    /** Start following Flydroid PAD while something shows the Vader design. */
    fun acquire(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (users++ == 0) {
            runCatching { ctx.contentResolver.registerContentObserver(URI, false, observer) }
            main.post(poll)
        }
    }

    fun release() {
        if (users == 0) return
        if (--users == 0) {
            main.removeCallbacks(poll)
            appContext?.let { runCatching { it.contentResolver.unregisterContentObserver(observer) } }
        }
    }

    fun refresh() {
        val ctx = appContext ?: return
        Thread {
            // 1) Flydroid PAD's lighting provider (current active profile, live)
            val result = runCatching {
                ctx.contentResolver.call(Uri.parse("content://$AUTHORITY"), "current", null, null)
            }.getOrNull()
            var parsed = result?.getByteArray("blob")?.let {
                parse(it, result.getInt("slot", -1), result.getBoolean("connected", false), Source.FLYDROID)
            }
            // 2) Older Flydroid PAD without the provider: its latest saved lighting, read through Shizuku
            if (result == null) parsed = viaShizuku()
            main.post {
                status = when {
                    parsed != null -> Status.SYNCED
                    result != null -> Status.NO_DATA
                    else -> Status.UNAVAILABLE
                }
                anim = parsed
                listeners.forEach { it() }
            }
        }.start()
    }

    /**
     * Flydroid PAD keeps a copy of every lighting setting it reads from the controller.
     * Its APK is a debug build, so the shell can read that copy with run-as.
     */
    private fun viaShizuku(): Anim? {
        val svc = ShizukuBridge.service ?: return null
        val script = "f=\$(run-as dev.flydroid.pad ls -t files/backups 2>/dev/null | grep '^led_' | head -n 1); " +
            "[ -n \"\$f\" ] || exit 0; echo \"@@FILE \$f\"; run-as dev.flydroid.pad base64 \"files/backups/\$f\""
        val out = runCatching { svc.run(arrayOf("sh", "-c", script)) }.getOrNull() ?: return null
        val at = out.indexOf("@@FILE ")
        if (at < 0) return null
        val nl = out.indexOf('\n', at)
        if (nl < 0) return null
        val name = out.substring(at + 7, nl).trim()
        val slot = Regex("^led_s(\\d+)_").find(name)?.groupValues?.get(1)?.toIntOrNull()?.minus(1) ?: -1
        val bytes = runCatching { android.util.Base64.decode(out.substring(nl + 1), android.util.Base64.DEFAULT) }
            .getOrNull() ?: return null
        return parse(bytes, slot, false, Source.BACKUP)
    }

    private fun parse(b: ByteArray, slot: Int, connected: Boolean, source: Source): Anim? {
        if (b.size <= 20) return null
        fun u(i: Int) = b[i].toInt() and 0xFF
        val leds = u(7).let { if (it == 0) 10 else it }
        val count = (b.size - 20) / (3 * leds)
        if (count <= 0) return null
        val frames = Array(count) { f ->
            IntArray(leds) { l ->
                val o = 20 + (f * leds + l) * 3
                (0xFF shl 24) or (u(o) shl 16) or (u(o + 1) shl 8) or u(o + 2)
            }
        }
        val start = u(3).coerceIn(0, count - 1)
        val end = u(4).coerceIn(start, count - 1)
        return Anim(frames, start, end, maxOf(1, u(5)) * MS_PER_UNIT, u(8), u(6), slot, connected, source)
    }

    /**
     * Colours to show now (brightness applied) into [out]; returns ms until the next frame
     * (or -1 if it doesn't change), or null if there is nothing to show.
     */
    fun colorsNow(out: IntArray): Long? {
        val a = anim ?: return null
        val n = a.loopEnd - a.loopStart + 1
        val now = SystemClock.uptimeMillis()
        val step = now / a.frameMs
        val frame = a.frames[a.loopStart + (step % n).toInt()]
        // LEDs look brighter than their duty cycle suggests; keep dim settings visible.
        val level = if (a.brightness <= 0) 0f else 0.4f + 0.6f * (a.brightness / 100f)
        for (i in out.indices) {
            val c = frame[(i * frame.size) / out.size]
            out[i] = if ((c and 0xFFFFFF) == 0) 0xFF2A2A2E.toInt() else scale(c, level)
        }
        return if (a.animated) a.frameMs - (now % a.frameMs) else -1
    }

    private fun scale(c: Int, k: Float): Int {
        val r = (((c shr 16) and 0xFF) * k).toInt()
        val g = (((c shr 8) and 0xFF) * k).toInt()
        val b = ((c and 0xFF) * k).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun effectName(id: Int): String = when (id) {
        0 -> "消灯"
        1 -> "流れる"
        3 -> "呼吸"
        4 -> "単色"
        5 -> "グラデーション"
        6 -> "虹色"
        8 -> "点滅"
        else -> "カスタム"
    }
}
