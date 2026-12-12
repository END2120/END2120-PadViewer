package dev.padviewer.render;

/** DualShock 4 style: slim angled grips, touchpad flush with the top edge, coloured symbols. */
public final class Ps4Skin extends Skin {
    private static final int BODY = 0xFF1F2227, BUTTON = 0xFF2F333A, PANEL = 0xFF2A2D33, WELL = 0xFF14161A,
            CAP = 0xFF33373F, CAP_TOP = 0xFF292C33, LABEL = 0xFFB9BEC7, ARROW = 0xFF7D838D;
    // triangle, circle, cross, square
    private static final int[] SYM = {0xFF3FCBA6, 0xFFFF6B7A, 0xFF8DB4F2, 0xFFEC98D3};

    private final VPath body = mirrored(new float[][]{
            {500, 168},
            {420, 168, 250, 166, 182, 170},
            {116, 174, 72, 214, 62, 286},
            {52, 362, 60, 452, 84, 532},
            {104, 606, 128, 676, 170, 698},
            {204, 716, 244, 702, 256, 662},
            {268, 622, 292, 584, 334, 566},
            {392, 548, 450, 546, 500, 546},
    });
    private final VPath touchpad = new VPath().roundRect(340, 168, 660, 352, 0, 0, 34, 34);
    private final VPath l2 = new VPath().roundRect(150, 18, 300, 126, 40, 40, 12, 12);
    private final VPath r2 = l2.mirrorX(500);
    private final VPath l1 = new VPath().roundRect(140, 132, 310, 190, 24, 24, 0, 0);
    private final VPath r1 = l1.mirrorX(500);
    private final VPath share = new VPath().roundRect(290, 196, 312, 238, 11);
    private final VPath options = share.mirrorX(500);
    private final VPath[] arms = psArms(206, 338, 78, 25, 30, 8);
    private final VPath[] arrows = arrows(206, 338, 56, 18);
    private final StickLook look = new StickLook(WELL, CAP, CAP_TOP);

    @Override
    public String id() {
        return "ps4";
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, l2, 150, 18, 300, 126, s.lt, s.btn[PadState.L2], "L2", st, BUTTON, LABEL);
        trigger(g, r2, 700, 18, 850, 126, s.rt, s.btn[PadState.R2], "R2", st, BUTTON, LABEL);
        button(g, l1, s.btn[PadState.L1], BUTTON, "L1", 225, 152, 24, LABEL, st);
        button(g, r1, s.btn[PadState.R1], BUTTON, "R1", 775, 152, 24, LABEL, st);

        g.fill(body, BODY);
        g.fill(touchpad, s.btn[PadState.TOUCH_CLICK] ? st.pressed : PANEL);
        touches(g, s, st, 340, 168, 660, 352);
        button(g, share, s.btn[PadState.SELECT], BUTTON, null, 0, 0, 0, 0, st);
        button(g, options, s.btn[PadState.START], BUTTON, null, 0, 0, 0, 0, st);

        dpad(g, arms, arrows, s, BUTTON, ARROW, st);
        float fx = 794, fy = 338, d = 54, r = 27;
        faceButton(g, fx, fy - d, r, s.btn[PadState.Y], BUTTON, GLYPH_TRIANGLE, null, SYM[0], st);
        faceButton(g, fx + d, fy, r, s.btn[PadState.B], BUTTON, GLYPH_CIRCLE, null, SYM[1], st);
        faceButton(g, fx, fy + d, r, s.btn[PadState.A], BUTTON, GLYPH_CROSS, null, SYM[2], st);
        faceButton(g, fx - d, fy, r, s.btn[PadState.X], BUTTON, GLYPH_SQUARE, null, SYM[3], st);

        stick(g, 370, 470, 60, 44, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, 630, 470, 60, 44, s.rx, s.ry, s.btn[PadState.R3], st, look);
        g.circle(500, 484, 21, s.btn[PadState.HOME] ? st.pressed : BUTTON);
    }

    static void touches(Gfx g, PadState s, SkinStyle st, float l, float t, float r, float b) {
        for (int i = 0; i < 2; i++) {
            if (!s.touch[i]) continue;
            float x = l + 18 + s.touchX[i] * (r - l - 36);
            float y = t + 18 + s.touchY[i] * (b - t - 36);
            g.circle(x, y, 14, st.analog);
        }
    }
}
