package dev.padviewer.render;

/** DualSense, traced from a front photo: white shell, black centre, light strips. */
public final class Ps5Skin extends Skin {
    private static final int SHELL = 0xFFEEEFF2, CENTER = 0xFF1C1D21, BUMPER = 0xFF202125, ARM = 0xFFE2E4E8,
            ARM_EDGE = 0xFFB8BBC2, SYMBOL = 0xFF8D9199, WELL = 0xFF121316, STICK = 0xFF2B2D32,
            STICK_TOP = 0xFF24262A, SMALL = 0xFFD5D7DC, LABEL = 0xFF5B5F68, TRIGGER = 0xFFDCDEE2;

    static final float DPAD_X = 221, DPAD_Y = 296, FACE_X = 779, FACE_Y = 295, FACE_D = 66, FACE_R = 29;
    static final float LS_X = 357, RS_X = 643, ST_Y = 418;

    private final VPath body = VPath.smoothClosed(Traced.PS5_BODY);
    private final VPath center = VPath.smoothClosed(Traced.PS5_CENTER);
    private final VPath stripL = VPath.smoothOpen(Traced.PS5_STRIP_LEFT);
    private final VPath stripR = VPath.smoothOpen(VPath.mirror(Traced.PS5_STRIP_LEFT, 500));
    private final VPath l1 = VPath.smoothClosed(Traced.PS5_L1);
    private final VPath r1 = l1.mirrorX(500);
    private final VPath touchpad;
    private final VPath l2 = new VPath().roundRect(164, 4, 280, 110, 38, 38, 12, 12);
    private final VPath r2 = l2.mirrorX(500);
    private final VPath create = new VPath().roundRect(281, 174, 299, 210, 9);
    private final VPath options = create.mirrorX(500);
    private final VPath mute = new VPath().roundRect(478, 459, 522, 471, 6);
    private final VPath[] arms = psArms(DPAD_X, DPAD_Y, 70, 22, 22, 6);
    private final VPath[] arrows = arrows(DPAD_X, DPAD_Y, 48, 12);
    private final StickLook look = new StickLook(WELL, STICK, STICK_TOP);

    public Ps5Skin() {
        // Touchpad: between the light strips, from the top edge down to the black centre.
        float[] sl = Traced.PS5_STRIP_LEFT;
        int n = sl.length / 2;
        VPath t = new VPath();
        t.moveTo(sl[0], sl[1] - 18);
        for (int i = 0; i < n; i++) t.lineTo(sl[2 * i] + 5, sl[2 * i + 1]);
        float bx = sl[2 * n - 2] + 5, by = sl[2 * n - 1];
        t.cubicTo(bx + 20, by + 18, 420, 322, 500, 322);
        t.cubicTo(580, 322, 1000 - bx - 20, by + 18, 1000 - bx, by);
        for (int i = n - 1; i >= 0; i--) t.lineTo(1000 - sl[2 * i] - 5, sl[2 * i + 1]);
        t.lineTo(1000 - sl[0], sl[1] - 18);
        touchpad = t.close();
    }

    @Override
    public String id() {
        return "ps5";
    }

    @Override
    public VPath silhouette() {
        return body;
    }

    @Override
    public float[] photoRef() {
        return Traced.PS5_PHOTO;
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, l2, 164, 4, 280, 110, s.lt, s.btn[PadState.L2], "L2", st, TRIGGER, LABEL);
        trigger(g, r2, 720, 4, 836, 110, s.rt, s.btn[PadState.R2], "R2", st, TRIGGER, LABEL);

        base(g, body, SHELL);
        button(g, l1, s.btn[PadState.L1], BUMPER, st);
        button(g, r1, s.btn[PadState.R1], BUMPER, st);
        base(g, center, CENTER);

        if (s.btn[PadState.TOUCH_CLICK]) g.fill(touchpad, alpha(st.pressed, photo ? 0.7f : 1f));
        touches(g, s, st, 360, 160, 640, 305);
        if (!photo) {
            g.stroke(stripL, st.analog, 9f);
            g.stroke(stripR, st.analog, 9f);
        }

        button(g, create, s.btn[PadState.SELECT], SMALL, st);
        button(g, options, s.btn[PadState.START], SMALL, st);

        boolean[] on = {s.btn[PadState.UP], s.btn[PadState.DOWN], s.btn[PadState.LEFT], s.btn[PadState.RIGHT]};
        if (!photo) for (VPath a : arms) g.stroke(a, ARM_EDGE, 3f);
        dpad(g, arms, arrows, s, ARM, SYMBOL, st);

        if (!photo) {
            g.ring(FACE_X, FACE_Y - FACE_D, FACE_R, ARM_EDGE, 3f);
            g.ring(FACE_X + FACE_D, FACE_Y, FACE_R, ARM_EDGE, 3f);
            g.ring(FACE_X, FACE_Y + FACE_D, FACE_R, ARM_EDGE, 3f);
            g.ring(FACE_X - FACE_D, FACE_Y, FACE_R, ARM_EDGE, 3f);
        }
        faceButton(g, FACE_X, FACE_Y - FACE_D, FACE_R, s.btn[PadState.Y], ARM, GLYPH_TRIANGLE, null, SYMBOL, st);
        faceButton(g, FACE_X + FACE_D, FACE_Y, FACE_R, s.btn[PadState.B], ARM, GLYPH_CIRCLE, null, SYMBOL, st);
        faceButton(g, FACE_X, FACE_Y + FACE_D, FACE_R, s.btn[PadState.A], ARM, GLYPH_CROSS, null, SYMBOL, st);
        faceButton(g, FACE_X - FACE_D, FACE_Y, FACE_R, s.btn[PadState.X], ARM, GLYPH_SQUARE, null, SYMBOL, st);

        stick(g, LS_X, ST_Y, 57, LS_X, ST_Y, 50, 30, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, RS_X, ST_Y, 57, RS_X, ST_Y, 50, 30, s.rx, s.ry, s.btn[PadState.R3], st, look);
        roundButton(g, 500, 410, 19, s.btn[PadState.HOME], STICK, st);
        button(g, mute, s.btn[PadState.MUTE], STICK, st);
    }
}
