package dev.padviewer.input;

import java.util.HashMap;
import java.util.Map;

/**
 * Android key layout (.kl) file: how raw evdev codes become Android key codes and axes.
 * Reading the same file Android uses means sticks and buttons line up exactly with what
 * games see. Format: https://source.android.com/docs/core/interaction/input/key-layout-files
 */
public final class KeyLayout {
    public static final int NORMAL = 0, INVERT = 1, SPLIT = 2;

    public static final class Axis {
        public int mode = NORMAL;
        /** Android axis name without the AXIS_ prefix, e.g. "X", "LTRIGGER". */
        public String axis;
        /** For SPLIT: the axis for values above {@link #split}. */
        public String highAxis;
        public int split;

        @Override
        public String toString() {
            return mode == SPLIT ? axis + "/" + highAxis + "@" + split : (mode == INVERT ? "-" : "") + axis;
        }
    }

    /** evdev key code -> Android key name without KEYCODE_ (e.g. "BUTTON_A"). */
    public final Map<Integer, String> keys = new HashMap<>();
    /** evdev ABS code -> axis mapping. */
    public final Map<Integer, Axis> axes = new HashMap<>();
    public String source = "";

    public static KeyLayout parse(String text, String source) {
        KeyLayout kl = new KeyLayout();
        kl.source = source;
        if (text == null) return kl;
        for (String raw : text.split("\n")) {
            int hash = raw.indexOf('#');
            String line = (hash >= 0 ? raw.substring(0, hash) : raw).trim();
            if (line.isEmpty()) continue;
            String[] t = line.split("\\s+");
            try {
                if (t[0].equals("key") && t.length >= 3 && !t[1].equals("usage")) {
                    kl.keys.put(num(t[1]), t[2]);
                } else if (t[0].equals("axis") && t.length >= 3) {
                    Axis a = new Axis();
                    int code = num(t[1]);
                    if (t[2].equals("invert") && t.length >= 4) {
                        a.mode = INVERT;
                        a.axis = t[3];
                    } else if (t[2].equals("split") && t.length >= 6) {
                        a.mode = SPLIT;
                        a.split = num(t[3]);
                        a.axis = t[4];
                        a.highAxis = t[5];
                    } else {
                        a.axis = t[2];
                    }
                    a.axis = strip(a.axis);
                    if (a.highAxis != null) a.highAxis = strip(a.highAxis);
                    kl.axes.put(code, a);
                }
            } catch (NumberFormatException ignored) {
                // skip malformed lines, like Android does
            }
        }
        return kl;
    }

    private static String strip(String s) {
        return s.startsWith("AXIS_") ? s.substring(5) : s;
    }

    static int num(String s) {
        return s.startsWith("0x") || s.startsWith("0X") ? Integer.parseInt(s.substring(2), 16) : Integer.parseInt(s);
    }

    /** The parts of Android's Generic.kl that matter for gamepads, for when no file can be read. */
    public static KeyLayout generic() {
        KeyLayout kl = new KeyLayout();
        kl.source = "built-in Generic";
        String[] k = {"BUTTON_A", "BUTTON_B", "BUTTON_C", "BUTTON_X", "BUTTON_Y", "BUTTON_Z", "BUTTON_L1",
                "BUTTON_R1", "BUTTON_L2", "BUTTON_R2", "BUTTON_SELECT", "BUTTON_START", "BUTTON_MODE",
                "BUTTON_THUMBL", "BUTTON_THUMBR"};
        for (int i = 0; i < k.length; i++) kl.keys.put(0x130 + i, k[i]);
        for (int i = 0; i < 16; i++) kl.keys.put(0x120 + i, "BUTTON_" + (i + 1));
        kl.keys.put(0x220, "DPAD_UP");
        kl.keys.put(0x221, "DPAD_DOWN");
        kl.keys.put(0x222, "DPAD_LEFT");
        kl.keys.put(0x223, "DPAD_RIGHT");
        kl.keys.put(158, "BACK");
        kl.keys.put(172, "HOME");
        kl.keys.put(139, "MENU");
        String[] a = {"X", "Y", "Z", "RX", "RY", "RZ", "THROTTLE", "RUDDER", "WHEEL", "GAS", "BRAKE"};
        for (int i = 0; i < a.length; i++) {
            Axis ax = new Axis();
            ax.axis = a[i];
            kl.axes.put(i, ax);
        }
        Axis hx = new Axis();
        hx.axis = "HAT_X";
        kl.axes.put(0x10, hx);
        Axis hy = new Axis();
        hy.axis = "HAT_Y";
        kl.axes.put(0x11, hy);
        return kl;
    }
}
