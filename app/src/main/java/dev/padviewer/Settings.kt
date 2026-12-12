package dev.padviewer

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/** User settings. Each property is Compose-observable and saved immediately. */
object Settings {
    internal lateinit var sp: SharedPreferences
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())
    private var notifyPosted = false

    fun init(context: Context) {
        sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    }

    /** "auto", "ps4", "ps5", "xbox" or "vader". */
    var design by StatePref("design", "auto")
    /** Design used by "auto" when no controller is known yet; updated as controllers are seen. */
    var lastAutoDesign by StatePref("last_auto_design", "xbox")
    /** Overlay size, 1.0 = 300 dp wide. */
    var scale by StatePref("scale", 1.0f)
    var opacity by StatePref("opacity", 0.9f)
    var pressedColor by StatePref("pressed_color", 0xFF2FC4FF.toInt())
    var analogColor by StatePref("analog_color", 0xFF2FC4FF.toInt())
    var analogSameAsPressed by StatePref("analog_same", true)
    var triggerValues by StatePref("trigger_values", true)
    var plate by StatePref("plate", false)
    var deadzone by StatePref("deadzone", 0f)
    /** Requested overlay refresh rate in Hz; 0 = highest the display offers. */
    var refreshHz by StatePref("refresh_hz", 0)
    var showFps by StatePref("show_fps", false)
    /** Locked: touches pass through and the overlay can't be moved. */
    var locked by StatePref("locked", true)
    var posX by StatePref("pos_x", -1)
    var posY by StatePref("pos_y", -1)
    /** "auto" = whichever controller was used last, otherwise a controller key. */
    var device by StatePref("device", "auto")
    /** Draw the live input over an imported photo of the controller. */
    var photoMode by StatePref("photo_mode", false)
    /** Show the Vader 5 Pro's LED strip as Flydroid PAD reports it. */
    var vaderLedSync by StatePref("vader_led_sync", true)

    val effectiveAnalogColor: Int get() = if (analogSameAsPressed) pressedColor else analogColor

    fun addListener(l: () -> Unit) {
        listeners += l
    }

    fun removeListener(l: () -> Unit) {
        listeners -= l
    }

    internal fun changed() {
        // Coalesce bursts (e.g. dragging a slider) into one callback per frame.
        if (notifyPosted) return
        notifyPosted = true
        main.post {
            notifyPosted = false
            listeners.forEach { it() }
        }
    }
}

class StatePref<T>(private val key: String, private val default: T) : ReadWriteProperty<Any?, T> {
    private var state: MutableState<T>? = null

    override fun getValue(thisRef: Any?, property: KProperty<*>): T = ensure().value

    override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        val s = ensure()
        if (s.value == value) return
        s.value = value
        val e = Settings.sp.edit()
        when (value) {
            is Boolean -> e.putBoolean(key, value)
            is Int -> e.putInt(key, value)
            is Float -> e.putFloat(key, value)
            is String -> e.putString(key, value)
        }
        e.apply()
        Settings.changed()
    }

    @Suppress("UNCHECKED_CAST")
    private fun ensure(): MutableState<T> {
        state?.let { return it }
        val sp = Settings.sp
        val v: Any? = when (default) {
            is Boolean -> sp.getBoolean(key, default)
            is Int -> sp.getInt(key, default)
            is Float -> sp.getFloat(key, default)
            is String -> sp.getString(key, default) ?: default
            else -> default
        }
        return mutableStateOf(v as T).also { state = it }
    }
}
