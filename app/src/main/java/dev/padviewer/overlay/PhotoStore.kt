package dev.padviewer.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import dev.padviewer.render.AndroidGfx
import dev.padviewer.render.Skin
import dev.padviewer.render.Skins
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Photos the user imported for each design. On import the photo is placed into skin
 * space (exactly, if it is the photo the design was traced from; otherwise by fitting
 * the controller's bounding box) and cut out along the traced outline, so the overlay
 * shows only the controller. Photos stay on the device; none ship with the app.
 */
object PhotoStore {
    /** Pixels per skin unit of the stored cut-out. */
    private const val RES = 1.5f

    var version by mutableIntStateOf(0)
        private set
    private val cache = HashMap<String, Bitmap?>()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    private fun file(ctx: Context, id: String) = File(File(ctx.filesDir, "photos"), "$id.png")

    fun has(ctx: Context, id: String) = file(ctx, id).exists()

    fun get(ctx: Context, id: String): Bitmap? = synchronized(cache) {
        if (cache.containsKey(id)) return cache[id]
        val f = file(ctx, id)
        val b = if (f.exists()) runCatching { BitmapFactory.decodeFile(f.path) }.getOrNull() else null
        cache[id] = b
        b
    }

    fun addListener(l: () -> Unit) {
        listeners += l
    }

    fun removeListener(l: () -> Unit) {
        listeners -= l
    }

    private fun changed() {
        main.post {
            version++
            listeners.forEach { it() }
        }
    }

    fun delete(ctx: Context, id: String) {
        file(ctx, id).delete()
        synchronized(cache) { cache.remove(id) }
        changed()
    }

    /** Import a photo for design [id]. Runs on the calling thread (call off the main thread). Returns an error or null. */
    fun import(ctx: Context, id: String, uri: Uri): String? {
        return try {
            val src = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > 3200) d.setTargetSampleSize((longest + 3199) / 3200)
            }
            val skin = Skins.create(id)
            val (scale, ox, oy) = placement(skin, src)
            val out = Bitmap.createBitmap((Skin.W * RES).roundToInt(), (Skin.H * RES).roundToInt(),
                Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            c.scale(RES, RES)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            c.drawPath(AndroidGfx.toPath(skin.silhouette()), p)
            // Pre-scale for a cleaner downsample, then keep only what lies inside the outline.
            val w = (src.width * scale * RES).roundToInt().coerceAtLeast(1)
            val h = (src.height * scale * RES).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(src, w, h, true)
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            p.isFilterBitmap = true
            val m = Matrix()
            m.setScale(1f / RES, 1f / RES)
            m.postTranslate(ox, oy)
            c.drawBitmap(scaled, m, p)
            val f = file(ctx, id)
            f.parentFile?.mkdirs()
            FileOutputStream(f).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            synchronized(cache) { cache[id] = out }
            changed()
            null
        } catch (t: Throwable) {
            t.message ?: t.toString()
        }
    }

    /** Scale and offset that put [src] into skin space. */
    private fun placement(skin: Skin, src: Bitmap): Triple<Float, Float, Float> {
        val ref = skin.photoRef() // w, h, scale, ox, oy
        val aspect = src.width.toFloat() / src.height
        val refAspect = ref[0] / ref[1]
        if (abs(aspect - refAspect) / refAspect < 0.015f) {
            // The photo the design was traced from (any resolution): exact.
            return Triple(ref[2] * ref[0] / src.width, ref[3], ref[4])
        }
        // Another photo: fit the controller's bounding box onto the traced outline's.
        val box = foreground(src) ?: return Triple(ref[2] * ref[0] / src.width, ref[3], ref[4])
        val target = skin.silhouette().bounds()
        val s = (target[2] - target[0]) / (box[2] - box[0])
        val ox = (target[0] + target[2]) / 2f - (box[0] + box[2]) / 2f * s
        val oy = target[1] - box[1] * s
        return Triple(s, ox, oy)
    }

    /** Bounding box of non-background pixels (background = white or transparent), in source pixels. */
    private fun foreground(src: Bitmap): FloatArray? {
        val k = minOf(1f, 512f / maxOf(src.width, src.height))
        val sw = (src.width * k).roundToInt().coerceAtLeast(1)
        val sh = (src.height * k).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, sw, sh, true)
        val px = IntArray(sw * sh)
        small.getPixels(px, 0, sw, 0, 0, sw, sh)
        var l = sw
        var t = sh
        var r = -1
        var b = -1
        for (y in 0 until sh) for (x in 0 until sw) {
            val c = px[y * sw + x]
            if ((c ushr 24) < 128) continue
            val mn = minOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
            if (255 - mn > 40) {
                if (x < l) l = x
                if (x > r) r = x
                if (y < t) t = y
                if (y > b) b = y
            }
        }
        if (r <= l || b <= t) return null
        return floatArrayOf(l / k, t / k, (r + 1) / k, (b + 1) / k)
    }
}
