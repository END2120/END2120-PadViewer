package dev.padviewer.render;

/** DualShock 4, traced from a front photo. */
public final class Ps4Skin extends Skin {
    private static final int BODY = 0xFF26292E, PLATE = 0xFF2C2F35, TOUCH = 0xFF1E2025, BUTTON = 0xFF3A3E45,
            CAP = 0xFF6E737C, WELL = 0xFF1B1D21, STICK = 0xFF3F434A, STICK_TOP = 0xFF353840, LABEL = 0xFFB9BEC7,
            GRILLE = 0xFF141518;
    // triangle, circle, cross, square
    private static final int[] SYM = {0xFF45C8B6, 0xFFF06A72, 0xFF8AB0EA, 0xFFD9A2D9};

    static final float DPAD_X = 203, DPAD_Y = 300, FACE_X = 794, FACE_Y = 300, FACE_D = 68, FACE_R = 31;
    static final float LS_X = 348, RS_X = 652, ST_Y = 428;
    static final float TP_L = 345, TP_T = 152, TP_R = 655, TP_B = 336;

    private final VPath body = VPath.smoothClosed(Traced.PS4_BODY);
    private final VPath l1 = VPath.smoothClosed(Traced.PS4_L1);
    private final VPath r1 = l1.mirrorX(500);
    private final VPath touchpad = new VPath().roundRect(TP_L, TP_T, TP_R, TP_B, 8, 8, 30, 30);
    private final VPath lightbar = new VPath().roundRect(372, 182, 628, 188, 3);
    private final VPath l2 = new VPath().roundRect(158, 4, 276, 110, 38, 38, 12, 12);
    private final VPath r2 = l2.mirrorX(500);
    private final VPath share = new VPath().roundRect(295, 176, 317, 224, 11);
    private final VPath options = share.mirrorX(500);
    private final VPath[] arms = psArms(DPAD_X, DPAD_Y, 76, 26, 24, 6);
    private final VPath[] arrows = arrows(DPAD_X, DPAD_Y, 52, 16);
    private final StickLook look = new StickLook(WELL, STICK, STICK_TOP);

    @Override
    public String id() {
        return "ps4";
    }

    @Override
    public VPath silhouette() {
        return body;
    }

    @Override
    public float[] photoRef() {
        return Traced.PS4_PHOTO;
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, l2, 158, 4, 276, 110, s.lt, s.btn[PadState.L2], "L2", st, BUTTON, LABEL);
        trigger(g, r2, 724, 4, 842, 110, s.rt, s.btn[PadState.R2], "R2", st, BUTTON, LABEL);

        base(g, body, BODY);
        button(g, l1, s.btn[PadState.L1], CAP, st);
        button(g, r1, s.btn[PadState.R1], CAP, st);
        label(g, "L1", 216, 138, 20, s.btn[PadState.L1], 0xFF2A2D33, st);
        label(g, "R1", 784, 138, 20, s.btn[PadState.R1], 0xFF2A2D33, st);
        baseCircle(g, DPAD_X, DPAD_Y, 103, PLATE);
        baseCircle(g, FACE_X, FACE_Y, 103, PLATE);

        boolean click = s.btn[PadState.TOUCH_CLICK];
        if (click) g.fill(touchpad, alpha(st.pressed, photo ? 0.7f : 1f));
        else base(g, touchpad, TOUCH);
        if (!photo) g.fill(lightbar, st.analog);
        touches(g, s, st, TP_L + 16, TP_T + 16, TP_R - 16, TP_B - 16);

        button(g, share, s.btn[PadState.SELECT], BUTTON, st);
        button(g, options, s.btn[PadState.START], BUTTON, st);
        dpad(g, arms, arrows, s, BUTTON, 0xFF8C929C, st);

        faceButton(g, FACE_X, FACE_Y - FACE_D, FACE_R, s.btn[PadState.Y], BUTTON, GLYPH_TRIANGLE, null, SYM[0], st);
        faceButton(g, FACE_X + FACE_D, FACE_Y, FACE_R, s.btn[PadState.B], BUTTON, GLYPH_CIRCLE, null, SYM[1], st);
        faceButton(g, FACE_X, FACE_Y + FACE_D, FACE_R, s.btn[PadState.A], BUTTON, GLYPH_CROSS, null, SYM[2], st);
        faceButton(g, FACE_X - FACE_D, FACE_Y, FACE_R, s.btn[PadState.X], BUTTON, GLYPH_SQUARE, null, SYM[3], st);

        if (!photo) {
            for (int i = 0; i < 5; i++) g.circle(470 + i * 15, 358, 4.5f, GRILLE);
            for (int i = 0; i < 4; i++) g.circle(477.5f + i * 15, 372, 4.5f, GRILLE);
        }
        stick(g, LS_X, ST_Y, 80, LS_X, ST_Y, 56, 34, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, RS_X, ST_Y, 80, RS_X, ST_Y, 56, 34, s.rx, s.ry, s.btn[PadState.R3], st, look);
        roundButton(g, 500, 432, 22, s.btn[PadState.HOME], 0xFF15171A, st);
    }
}
