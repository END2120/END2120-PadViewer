package dev.padviewer.input

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import dev.padviewer.render.PadState

/** Controller state from this app's own window (Android-normalised events). */
class AppPad(device: InputDevice, private val state: PadState) {
    private val axisIds: IntArray
    private val axisRoles: IntArray
    private val centered: BooleanArray
    private val keyDown = HashSet<Int>()
    private val roleCount = IntArray(PadState.COUNT)
    private val axis = FloatArray(Roles.AXIS_ROLES)

    init {
        val names = HashMap<String, Int>()
        for (r in device.motionRanges) {
            if (r.source and InputDevice.SOURCE_JOYSTICK != InputDevice.SOURCE_JOYSTICK) continue
            names[MotionEvent.axisToString(r.axis).removePrefix("AXIS_")] = r.axis
        }
        val roles = Roles.choose(names.keys)
        val ids = ArrayList<Int>()
        val rs = ArrayList<Int>()
        val cs = ArrayList<Boolean>()
        for ((name, role) in roles) {
            ids += names[name] ?: continue
            rs += role
            cs += Roles.centered(name)
        }
        axisIds = ids.toIntArray()
        axisRoles = rs.toIntArray()
        centered = cs.toBooleanArray()
    }

    /** Returns true if the key is a controller button we draw. */
    fun key(keyCode: Int, down: Boolean): Boolean {
        val role = Roles.key(KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_"))
        if (role < 0) return false
        val was = keyCode in keyDown
        if (down && !was) {
            keyDown += keyCode
            roleCount[role]++
        } else if (!down && was) {
            keyDown -= keyCode
            roleCount[role] = maxOf(0, roleCount[role] - 1)
        }
        publish()
        return true
    }

    /** Returns true for deliberate input (clear tilt or pull). */
    fun motion(ev: MotionEvent): Boolean {
        for (i in axisIds.indices) {
            var v = ev.getAxisValue(axisIds[i])
            val role = axisRoles[i]
            if (centered[i] && (role == Roles.LT || role == Roles.RT)) v = (v + 1f) / 2f
            axis[role] = v
        }
        publish()
        return Math.hypot(state.lx.toDouble(), state.ly.toDouble()) > 0.4 ||
            Math.hypot(state.rx.toDouble(), state.ry.toDouble()) > 0.4 || state.lt > 0.25f || state.rt > 0.25f
    }

    private fun publish() {
        for (i in 0 until PadState.COUNT) state.btn[i] = roleCount[i] > 0
        val hx = axis[Roles.HAT_X]
        val hy = axis[Roles.HAT_Y]
        if (hy < -0.5f) state.btn[PadState.UP] = true
        if (hy > 0.5f) state.btn[PadState.DOWN] = true
        if (hx < -0.5f) state.btn[PadState.LEFT] = true
        if (hx > 0.5f) state.btn[PadState.RIGHT] = true
        state.lx = axis[Roles.LX]
        state.ly = axis[Roles.LY]
        state.rx = axis[Roles.RX]
        state.ry = axis[Roles.RY]
        state.lt = axis[Roles.LT].coerceIn(0f, 1f)
        state.rt = axis[Roles.RT].coerceIn(0f, 1f)
    }
}
