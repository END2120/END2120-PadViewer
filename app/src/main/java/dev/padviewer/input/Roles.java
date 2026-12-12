package dev.padviewer.input;

import dev.padviewer.render.PadState;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Turns Android key/axis names into what they mean on the controller drawing. */
public final class Roles {
    public static final int NONE = -1, LX = 0, LY = 1, RX = 2, RY = 3, LT = 4, RT = 5, HAT_X = 6, HAT_Y = 7;
    public static final int AXIS_ROLES = 8;

    private Roles() {
    }

    private static final Map<String, Integer> KEYS = new HashMap<>();

    static {
        KEYS.put("BUTTON_A", PadState.A);
        KEYS.put("BUTTON_B", PadState.B);
        KEYS.put("BUTTON_X", PadState.X);
        KEYS.put("BUTTON_Y", PadState.Y);
        KEYS.put("BUTTON_L1", PadState.L1);
        KEYS.put("BUTTON_R1", PadState.R1);
        KEYS.put("BUTTON_L2", PadState.L2);
        KEYS.put("BUTTON_R2", PadState.R2);
        KEYS.put("BUTTON_THUMBL", PadState.L3);
        KEYS.put("BUTTON_THUMBR", PadState.R3);
        KEYS.put("BUTTON_SELECT", PadState.SELECT);
        KEYS.put("BACK", PadState.SELECT);
        KEYS.put("BUTTON_START", PadState.START);
        KEYS.put("MENU", PadState.START);
        KEYS.put("BUTTON_MODE", PadState.HOME);
        KEYS.put("HOME", PadState.HOME);
        KEYS.put("MEDIA_RECORD", PadState.CAPTURE);
        KEYS.put("DPAD_UP", PadState.UP);
        KEYS.put("DPAD_DOWN", PadState.DOWN);
        KEYS.put("DPAD_LEFT", PadState.LEFT);
        KEYS.put("DPAD_RIGHT", PadState.RIGHT);
        KEYS.put("BUTTON_C", PadState.C);
        KEYS.put("BUTTON_Z", PadState.Z);
        KEYS.put("BUTTON_1", PadState.M1);
        KEYS.put("BUTTON_2", PadState.M2);
        KEYS.put("BUTTON_3", PadState.M3);
        KEYS.put("BUTTON_4", PadState.M4);
        KEYS.put("BUTTON_5", PadState.LM);
        KEYS.put("BUTTON_6", PadState.RM);
        KEYS.put("MUTE", PadState.MUTE);
    }

    /** Android key name (no KEYCODE_ prefix) -> PadState button, or -1. */
    public static int key(String name) {
        Integer r = name == null ? null : KEYS.get(name);
        return r == null ? -1 : r;
    }

    /**
     * Raw evdev codes that Android leaves unmapped (or maps to something unhelpful) but
     * which extended controllers use: C/Z, and the "trigger happy" range used for back
     * buttons and extra bumpers (e.g. Flydroid PAD's Vader mode).
     */
    public static int rawKeyFallback(int code) {
        switch (code) {
            case 0x132: return PadState.C;
            case 0x135: return PadState.Z;
            case 0x2c0: return PadState.M1;
            case 0x2c1: return PadState.M2;
            case 0x2c2: return PadState.M3;
            case 0x2c3: return PadState.M4;
            case 0x2c4: return PadState.LM;
            case 0x2c5: return PadState.RM;
            case 0x220: return PadState.UP;
            case 0x221: return PadState.DOWN;
            case 0x222: return PadState.LEFT;
            case 0x223: return PadState.RIGHT;
            default: return -1;
        }
    }

    /** Axes Android scales to -1..1 (the rest are 0..1). */
    public static boolean centered(String axis) {
        switch (axis) {
            case "X": case "Y": case "Z": case "RX": case "RY": case "RZ": case "HAT_X": case "HAT_Y":
            case "RUDDER": case "WHEEL": case "ORIENTATION":
                return true;
            default:
                return false;
        }
    }

    /**
     * Which Android axis plays which part. Mirrors the convention games use:
     * right stick on Z/RZ when the controller also has real trigger axes, otherwise on RX/RY
     * (in which case Z/RZ are usually the triggers).
     */
    public static Map<String, Integer> choose(Set<String> axes) {
        Map<String, Integer> r = new HashMap<>();
        if (axes.contains("X")) r.put("X", LX);
        if (axes.contains("Y")) r.put("Y", LY);
        boolean hasTriggerAxes = axes.contains("LTRIGGER") || axes.contains("RTRIGGER")
                || axes.contains("BRAKE") || axes.contains("GAS");
        boolean zPair = axes.contains("Z") && axes.contains("RZ");
        boolean rPair = axes.contains("RX") && axes.contains("RY");
        boolean rightOnZ = zPair && (hasTriggerAxes || !rPair);
        if (rightOnZ) {
            r.put("Z", RX);
            r.put("RZ", RY);
        } else if (rPair) {
            r.put("RX", RX);
            r.put("RY", RY);
        }
        if (axes.contains("LTRIGGER")) r.put("LTRIGGER", LT);
        else if (axes.contains("BRAKE")) r.put("BRAKE", LT);
        else if (!rightOnZ && axes.contains("Z")) r.put("Z", LT);
        if (axes.contains("RTRIGGER")) r.put("RTRIGGER", RT);
        else if (axes.contains("GAS")) r.put("GAS", RT);
        else if (!rightOnZ && axes.contains("RZ")) r.put("RZ", RT);
        if (axes.contains("HAT_X")) r.put("HAT_X", HAT_X);
        if (axes.contains("HAT_Y")) r.put("HAT_Y", HAT_Y);
        return r;
    }

    /** Pick a design id for a controller, or null if unknown. */
    public static String designFor(int vendor, int product, String name) {
        String n = name == null ? "" : name.toLowerCase();
        if (vendor == 0x37d7 || n.contains("flydigi") || n.contains("vader")) return "vader";
        if (vendor == 0x054c) return (product == 0x0ce6 || product == 0x0df2 || n.contains("dualsense")) ? "ps5" : "ps4";
        if (n.contains("dualsense")) return "ps5";
        if (n.contains("dualshock")) return "ps4";
        if (vendor == 0x045e || n.contains("xbox")) return "xbox";
        return null;
    }
}
