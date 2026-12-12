package dev.padviewer.render;

/** Snapshot of one controller, already in "what the player is doing" terms. */
public final class PadState {
    // Buttons. Face buttons are positional: A = bottom (PS cross), B = right (circle),
    // X = left (square), Y = top (triangle).
    public static final int A = 0, B = 1, X = 2, Y = 3;
    public static final int L1 = 4, R1 = 5, L2 = 6, R2 = 7, L3 = 8, R3 = 9;
    public static final int SELECT = 10, START = 11, HOME = 12, CAPTURE = 13;
    public static final int TOUCH_CLICK = 14, MUTE = 15;
    public static final int UP = 16, DOWN = 17, LEFT = 18, RIGHT = 19;
    public static final int C = 20, Z = 21, M1 = 22, M2 = 23, M3 = 24, M4 = 25, LM = 26, RM = 27;
    public static final int COUNT = 28;

    public final boolean[] btn = new boolean[COUNT];
    /** Sticks, -1..1, y positive = down. */
    public float lx, ly, rx, ry;
    /** Triggers, 0..1. */
    public float lt, rt;
    /** Touchpad fingers (PlayStation), positions 0..1. */
    public final boolean[] touch = new boolean[2];
    public final float[] touchX = new float[2];
    public final float[] touchY = new float[2];

    public boolean get(int b) {
        return btn[b];
    }

    public void clear() {
        java.util.Arrays.fill(btn, false);
        lx = ly = rx = ry = lt = rt = 0f;
        touch[0] = touch[1] = false;
    }

    public void copyFrom(PadState o) {
        System.arraycopy(o.btn, 0, btn, 0, COUNT);
        lx = o.lx;
        ly = o.ly;
        rx = o.rx;
        ry = o.ry;
        lt = o.lt;
        rt = o.rt;
        for (int i = 0; i < 2; i++) {
            touch[i] = o.touch[i];
            touchX[i] = o.touchX[i];
            touchY[i] = o.touchY[i];
        }
    }

    public boolean sameAs(PadState o) {
        if (lx != o.lx || ly != o.ly || rx != o.rx || ry != o.ry || lt != o.lt || rt != o.rt) return false;
        for (int i = 0; i < COUNT; i++) if (btn[i] != o.btn[i]) return false;
        for (int i = 0; i < 2; i++) {
            if (touch[i] != o.touch[i]) return false;
            if (touch[i] && (touchX[i] != o.touchX[i] || touchY[i] != o.touchY[i])) return false;
        }
        return true;
    }
}
