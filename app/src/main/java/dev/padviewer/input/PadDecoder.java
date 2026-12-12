package dev.padviewer.input;

import dev.padviewer.render.PadState;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Applies raw evdev events from one controller to a {@link PadState}, using the
 * controller's Android key layout so the result matches what games receive.
 */
public final class PadDecoder {
    private static final int KEY_MAX = 0x300;
    private static final int ABS_MAX = 0x40;

    private static final class Rule {
        int mode;
        int role = Roles.NONE, highRole = Roles.NONE;
        boolean centered, highCentered;
        int min, max, split;
    }

    public final EvDevice device;
    public final KeyLayout layout;
    public final PadState state;
    private final int[] keyRole = new int[KEY_MAX];
    private final boolean[] keyDown = new boolean[KEY_MAX];
    private final int[] roleCount = new int[PadState.COUNT];
    private final Rule[] rules = new Rule[ABS_MAX];
    private final float[] axis = new float[Roles.AXIS_ROLES];
    private final boolean[] hasRole = new boolean[Roles.AXIS_ROLES];
    private boolean ownsTouchClick;
    /** Human-readable mapping summary, for the diagnostics screen. */
    public final String summary;

    public PadDecoder(EvDevice device, KeyLayout layout, PadState state) {
        this.device = device;
        this.layout = layout;
        this.state = state;
        java.util.Arrays.fill(keyRole, -1);
        StringBuilder sb = new StringBuilder();

        for (int code : device.keys) {
            if (code >= KEY_MAX) continue;
            int role;
            if (code == EvDevice.BTN_LEFT) {
                role = PadState.TOUCH_CLICK; // touchpad click on older PlayStation drivers
            } else {
                String name = layout.keys.get(code);
                role = Roles.key(name);
                if (role < 0 && name == null) role = Roles.rawKeyFallback(code);
            }
            keyRole[code] = role;
            if (role == PadState.TOUCH_CLICK) ownsTouchClick = true;
        }

        // Which Android axes does this controller end up with?
        Set<String> names = new HashSet<>();
        for (int code : device.abs.keySet()) {
            KeyLayout.Axis a = layout.axes.get(code);
            if (a == null) continue;
            names.add(a.axis);
            if (a.mode == KeyLayout.SPLIT && a.highAxis != null) names.add(a.highAxis);
        }
        Map<String, Integer> roles = Roles.choose(names);

        for (Map.Entry<Integer, EvDevice.Abs> e : device.abs.entrySet()) {
            int code = e.getKey();
            if (code >= ABS_MAX) continue;
            KeyLayout.Axis a = layout.axes.get(code);
            if (a == null) continue;
            EvDevice.Abs info = e.getValue();
            if (info.max <= info.min) continue;
            Rule r = new Rule();
            r.mode = a.mode;
            r.min = info.min;
            r.max = info.max;
            r.split = a.split;
            Integer role = roles.get(a.axis);
            r.role = role == null ? Roles.NONE : role;
            r.centered = Roles.centered(a.axis);
            if (a.mode == KeyLayout.SPLIT && a.highAxis != null) {
                Integer hr = roles.get(a.highAxis);
                r.highRole = hr == null ? Roles.NONE : hr;
                r.highCentered = Roles.centered(a.highAxis);
            }
            if (r.role == Roles.NONE && r.highRole == Roles.NONE) continue;
            rules[code] = r;
            if (r.role != Roles.NONE) hasRole[r.role] = true;
            if (r.highRole != Roles.NONE) hasRole[r.highRole] = true;
            sb.append(String.format("ABS %02x → %s", code, a)).append('\n');
        }
        summary = sb.toString().trim();

        // Start from the state getevent reported.
        for (Map.Entry<Integer, EvDevice.Abs> e : device.abs.entrySet()) {
            applyAbs(e.getKey(), e.getValue().value);
        }
        for (int code : device.pressed) applyKey(code, 1);
        publish();
    }

    public boolean hasAnalogTriggers() {
        return hasRole[Roles.LT] || hasRole[Roles.RT];
    }

    /**
     * Apply a batch of [type, code, value] triples. Returns true if the batch contained
     * deliberate input (a press, a clear stick tilt, a trigger pull), used to pick the
     * active controller.
     */
    public boolean apply(int[] data, int off, int len) {
        boolean significant = false;
        for (int i = off; i + 2 < off + len; i += 3) {
            int type = data[i], code = data[i + 1], value = data[i + 2];
            if (type == EvDevice.EV_KEY) {
                if (applyKey(code, value) && value == 1) significant = true;
            } else if (type == EvDevice.EV_ABS) {
                applyAbs(code, value);
            }
        }
        publish();
        if (!significant) {
            significant = Math.hypot(state.lx, state.ly) > 0.4 || Math.hypot(state.rx, state.ry) > 0.4
                    || state.lt > 0.25f || state.rt > 0.25f;
        }
        return significant;
    }

    /** Returns true if the key mapped to something. */
    private boolean applyKey(int code, int value) {
        if (code < 0 || code >= KEY_MAX) return false;
        int role = keyRole[code];
        if (role < 0) return false;
        if (value == 2) return true; // autorepeat
        boolean down = value != 0;
        if (keyDown[code] != down) {
            keyDown[code] = down;
            roleCount[role] += down ? 1 : -1;
            if (roleCount[role] < 0) roleCount[role] = 0;
        }
        return true;
    }

    private void applyAbs(int code, int raw) {
        if (code < 0 || code >= ABS_MAX) return;
        Rule r = rules[code];
        if (r == null) return;
        switch (r.mode) {
            case KeyLayout.SPLIT: {
                float low = 0f, high = 0f;
                if (raw < r.split && r.split > r.min) low = (r.split - raw) / (float) (r.split - r.min);
                else if (raw > r.split && r.max > r.split) high = (raw - r.split) / (float) (r.max - r.split);
                if (r.role != Roles.NONE) axis[r.role] = clamp01(low);
                if (r.highRole != Roles.NONE) axis[r.highRole] = clamp01(high);
                return;
            }
            case KeyLayout.INVERT:
                raw = r.max - raw + r.min;
                // fall through
            default: {
                float v;
                if (r.centered) {
                    v = (2f * (raw - r.min) / (float) (r.max - r.min)) - 1f;
                    v = Math.max(-1f, Math.min(1f, v));
                    // Triggers on a centred axis rest at -1.
                    if (r.role == Roles.LT || r.role == Roles.RT) v = (v + 1f) / 2f;
                } else {
                    v = clamp01((raw - r.min) / (float) (r.max - r.min));
                }
                axis[r.role] = v;
            }
        }
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    private void publish() {
        PadState s = state;
        for (int i = 0; i < PadState.COUNT; i++) {
            // Newer drivers put the touchpad on its own node; then TouchDecoder owns this button.
            if (i == PadState.TOUCH_CLICK && !ownsTouchClick) continue;
            s.btn[i] = roleCount[i] > 0;
        }
        float hx = axis[Roles.HAT_X], hy = axis[Roles.HAT_Y];
        if (hy < -0.5f) s.btn[PadState.UP] = true;
        if (hy > 0.5f) s.btn[PadState.DOWN] = true;
        if (hx < -0.5f) s.btn[PadState.LEFT] = true;
        if (hx > 0.5f) s.btn[PadState.RIGHT] = true;
        s.lx = axis[Roles.LX];
        s.ly = axis[Roles.LY];
        s.rx = axis[Roles.RX];
        s.ry = axis[Roles.RY];
        s.lt = axis[Roles.LT];
        s.rt = axis[Roles.RT];
    }
}
