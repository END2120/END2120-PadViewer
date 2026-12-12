package dev.padviewer.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.padviewer.IInputCallback
import dev.padviewer.IInputService
import dev.padviewer.Settings
import dev.padviewer.render.PadState
import dev.padviewer.shizuku.ShizukuBridge
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * Collects controller state from two sources:
 *  - Shizuku: raw /dev/input nodes, works while any app (a game) is in front.
 *  - This app's own window: normal Android input events, used for the in-app preview
 *    when Shizuku isn't available.
 */
object InputEngine {
    enum class Status { NO_SHIZUKU, SEARCHING, STREAMING, ERROR }

    data class DeviceInfo(
        val key: String,
        val name: String,
        val path: String,
        val vendor: Int,
        val product: Int,
        val layout: String,
        val mapping: String,
        val touchpad: Boolean,
        val analogTriggers: Boolean,
    )

    private class Slot(val key: String, val name: String, val vendor: Int, val product: Int) {
        val state = PadState()
        var decoder: PadDecoder? = null
        var touch: TouchDecoder? = null
        var app: AppPad? = null
    }

    // ---- UI-observable state (main thread only)
    var status by mutableStateOf(Status.NO_SHIZUKU)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var devices by mutableStateOf<List<DeviceInfo>>(emptyList())
        private set
    var activeName by mutableStateOf<String?>(null)
        private set
    /** Design id matching the active controller, or null if unknown. */
    var activeDesign by mutableStateOf<String?>(null)
        private set

    /** Bumped on every input change. */
    val version = AtomicLong()
    private val listeners = CopyOnWriteArrayList<Runnable>()

    private val lock = Any()
    @Volatile private var streamSlots: Array<Slot?> = emptyArray()
    @Volatile private var streamTouch: BooleanArray = BooleanArray(0)
    private val appSlots = HashMap<Int, Slot>()
    private var active: Slot? = null

    private val main = Handler(Looper.getMainLooper())
    private lateinit var worker: Handler
    private var users = 0
    private var appContext: Context? = null
    private val rediscover = Runnable { discover() }

    fun init(context: Context) {
        appContext = context.applicationContext
        val t = HandlerThread("pad-engine")
        t.start()
        worker = Handler(t.looper)
        val im = context.getSystemService(InputManager::class.java)
        im.registerInputDeviceListener(object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = schedule(700)
            override fun onInputDeviceRemoved(deviceId: Int) {
                synchronized(lock) { appSlots.remove(deviceId) }
                schedule(400)
            }
            override fun onInputDeviceChanged(deviceId: Int) = schedule(700)
        }, main)
        ShizukuBridge.onChanged = { onSourceChanged() }
        Settings.addListener { reselect() }
    }

    // ------------------------------------------------------------------ lifecycle

    /** Something wants live input (the overlay, or the visible app). */
    fun acquire() {
        users++
        if (users == 1) onSourceChanged()
    }

    fun release() {
        users = maxOf(0, users - 1)
        if (users == 0) {
            val svc = ShizukuBridge.service
            worker.post { runCatching { svc?.unwatch() } }
        }
    }

    fun onSourceChanged() {
        if (ShizukuBridge.service == null) {
            status = Status.NO_SHIZUKU
            streamSlots = emptyArray()
            synchronized(lock) { if (active?.app == null) active = null }
            publishDevices(emptyList())
            changed()
            return
        }
        if (users > 0) schedule(0)
    }

    /** Re-scan controllers (e.g. after plugging one in). */
    fun rescan() = schedule(0)

    private fun schedule(delayMs: Long) {
        if (!::worker.isInitialized) return
        worker.removeCallbacks(rediscover)
        worker.postDelayed(rediscover, delayMs)
    }

    // ------------------------------------------------------------------ Shizuku source

    private fun discover() {
        val svc = ShizukuBridge.service ?: return
        if (users == 0) return
        main.post { if (status != Status.STREAMING) status = Status.SEARCHING }
        try {
            val evText = svc.run(arrayOf("getevent", "-i")) ?: ""
            val nodes = EvDevice.parse(evText)
            val hub = runCatching { HubInfo.parse(svc.run(arrayOf("dumpsys", "input")) ?: "") }.getOrDefault(emptyMap())
            val pads = nodes.filter { it.isGamepad }
            val pads2 = nodes.filter { it.isTouchpad }

            val paths = ArrayList<String>()
            val slots = ArrayList<Slot?>()
            val touchFlags = ArrayList<Boolean>()
            val infos = ArrayList<DeviceInfo>()
            for (d in pads) {
                val (text, source) = readLayout(svc, d, hub[d.path]?.keyLayoutFile)
                val layout = if (text != null) KeyLayout.parse(text, source) else KeyLayout.generic()
                val slot = Slot(keyOf(d.vendor, d.product, d.name), d.name, d.vendor, d.product)
                val dec = PadDecoder(d, layout, slot.state)
                slot.decoder = dec
                paths += d.path
                slots += slot
                touchFlags += false
                val tp = pads2.firstOrNull { it.name.removeSuffix("Touchpad").trim() == d.name.trim() }
                if (tp != null) {
                    slot.touch = TouchDecoder(tp, slot.state)
                    paths += tp.path
                    slots += slot
                    touchFlags += true
                }
                infos += DeviceInfo(
                    slot.key, d.name, d.path, d.vendor, d.product, layout.source, dec.summary,
                    tp != null, dec.hasAnalogTriggers(),
                )
            }
            synchronized(lock) {
                streamSlots = slots.toTypedArray()
                streamTouch = touchFlags.toBooleanArray()
                val previous = active?.key
                active = slots.firstOrNull { it?.key == previous } ?: pickDefault(slots)
            }
            val err: String = if (paths.isEmpty()) {
                svc.unwatch()
                ""
            } else {
                svc.watch(paths.toTypedArray(), callback) ?: ""
            }
            main.post {
                status = Status.STREAMING
                error = err.takeIf { it.isNotBlank() }
                publishDevices(infos)
                updateActiveInfo()
            }
            changed()
        } catch (t: Throwable) {
            main.post {
                status = Status.ERROR
                error = t.message ?: t.toString()
            }
        }
    }

    private fun pickDefault(slots: List<Slot?>): Slot? {
        val want = Settings.device
        if (want != "auto") slots.firstOrNull { it?.key == want }?.let { return it }
        return slots.firstOrNull()
    }

    private fun keyOf(vendor: Int, product: Int, name: String) = "%04x:%04x:%s".format(vendor, product, name)

    /** Finds the .kl file Android uses for this node (same search order as Android). */
    private fun readLayout(svc: IInputService, d: EvDevice, fromHub: String?): Pair<String?, String> {
        val dirs = listOf("/odm/usr/keylayout", "/vendor/usr/keylayout", "/system/usr/keylayout",
            "/data/system/devices/keylayout", "/product/usr/keylayout")
        val c = ArrayList<String>()
        if (!fromHub.isNullOrBlank() && fromHub.startsWith("/")) c += fromHub
        if (d.vendor != 0 || d.product != 0) {
            val v = "%04x".format(d.vendor)
            val p = "%04x".format(d.product)
            val ver = "%04x".format(d.version)
            dirs.forEach { c += "$it/Vendor_${v}_Product_${p}_Version_${ver}.kl" }
            dirs.forEach { c += "$it/Vendor_${v}_Product_${p}.kl" }
        }
        val byName = d.name.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
        if (byName.isNotEmpty()) dirs.forEach { c += "$it/$byName.kl" }
        dirs.forEach { c += "$it/Generic.kl" }
        val list = c.distinct().joinToString(" ") { "'" + it.replace("'", "") + "'" }
        val script = "for f in $list; do if [ -r \"\$f\" ]; then echo \"@@KL \$f\"; cat \"\$f\"; exit 0; fi; done; echo @@NONE"
        val out = runCatching { svc.run(arrayOf("sh", "-c", script)) }.getOrNull() ?: return null to "built-in"
        val first = out.indexOf("@@KL ")
        if (first < 0) return null to "built-in Generic"
        val nl = out.indexOf('\n', first)
        if (nl < 0) return null to "built-in Generic"
        val path = out.substring(first + 5, nl).trim()
        return out.substring(nl + 1) to path
    }

    private val callback = object : IInputCallback.Stub() {
        override fun onEvents(index: Int, data: IntArray?) {
            if (data == null) return
            val slots = streamSlots
            val touch = streamTouch
            if (index < 0 || index >= slots.size) return
            val slot = slots[index] ?: return
            var switched = false
            synchronized(lock) {
                if (touch.getOrElse(index) { false }) {
                    slot.touch?.apply(data, 0, data.size)
                } else {
                    val significant = slot.decoder?.apply(data, 0, data.size) ?: false
                    if (significant) switched = markActive(slot)
                }
                if (active == null) {
                    active = slot
                    switched = true
                }
            }
            if (switched) main.post { updateActiveInfo() }
            changed()
        }

        override fun onGone(index: Int) {
            schedule(300)
        }
    }

    // ------------------------------------------------------------------ in-app source

    /** Feed a key event from this app's window. Returns true if it was a controller event. */
    fun onAppKey(ev: KeyEvent): Boolean {
        if (!isGamepad(ev.device)) return false
        if (status == Status.STREAMING) return true // Shizuku already sees it
        val slot = appSlot(ev.device ?: return false)
        val switched: Boolean
        synchronized(lock) {
            val changedState = slot.app!!.key(ev.keyCode, ev.action == KeyEvent.ACTION_DOWN)
            switched = if (changedState && ev.action == KeyEvent.ACTION_DOWN) markActive(slot) else false
        }
        if (switched) updateActiveInfo()
        changed()
        return true
    }

    fun onAppMotion(ev: MotionEvent): Boolean {
        if (ev.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK) return false
        if (ev.action != MotionEvent.ACTION_MOVE) return false
        if (status == Status.STREAMING) return true
        val slot = appSlot(ev.device ?: return false)
        val switched: Boolean
        synchronized(lock) {
            val significant = slot.app!!.motion(ev)
            switched = if (significant) markActive(slot) else false
        }
        if (switched) updateActiveInfo()
        changed()
        return true
    }

    private fun isGamepad(d: InputDevice?): Boolean {
        if (d == null) return false
        val s = d.sources
        return s and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            s and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
    }

    private fun appSlot(d: InputDevice): Slot = synchronized(lock) {
        appSlots.getOrPut(d.id) {
            Slot(keyOf(d.vendorId, d.productId, d.name), d.name, d.vendorId, d.productId).also {
                it.app = AppPad(d, it.state)
            }
        }
    }

    // ------------------------------------------------------------------ active controller

    /** Returns true if the active controller changed. Call with [lock] held. */
    private fun markActive(slot: Slot): Boolean {
        val want = Settings.device
        if (want != "auto" && slot.key != want) return false
        if (active === slot) return false
        active = slot
        return true
    }

    private fun reselect() {
        val want = Settings.device
        var switched = false
        synchronized(lock) {
            if (want != "auto") {
                val s = streamSlots.firstOrNull { it?.key == want } ?: appSlots.values.firstOrNull { it.key == want }
                if (s != null && s !== active) {
                    active = s
                    switched = true
                }
            }
        }
        if (switched) {
            updateActiveInfo()
            changed()
        }
    }

    private fun updateActiveInfo() {
        val a = synchronized(lock) { active }
        activeName = a?.name
        val d = a?.let { Roles.designFor(it.vendor, it.product, it.name) }
        activeDesign = d
        if (d != null && Settings.lastAutoDesign != d) Settings.lastAutoDesign = d
    }

    private fun publishDevices(list: List<DeviceInfo>) {
        devices = list
    }

    // ------------------------------------------------------------------ readers

    /** Copy the active controller's state. Returns false if there is none. */
    fun snapshot(into: PadState): Boolean = synchronized(lock) {
        val a = active
        if (a == null) {
            into.clear()
            false
        } else {
            into.copyFrom(a.state)
            true
        }
    }

    fun addListener(l: Runnable) {
        listeners += l
    }

    fun removeListener(l: Runnable) {
        listeners -= l
    }

    private fun changed() {
        version.incrementAndGet()
        for (l in listeners) l.run()
    }
}
