package dev.padviewer.render;

/** DualSense style: rounder, chunkier grips, white shell with a black centre. */
public final class Ps5Skin extends Skin {
    private static final int SHELL = 0xFFEDEEF1, CENTER = 0xFF1B1C20, BUTTON = 0xFF26282D, TOUCH = 0xFF24262B,
            WELL = 0xFF0F1013, CAP = 0xFF2C2E34, CAP_TOP = 0xFF222429, SYMBOL = 0xFFBFC2C9,
            SHOULDER = 0xFFDCDEE2, LABEL = 0xFF5B5F68, ARROW = 0xFF8A8E97;

    private static final float[][] HALF = {
            {500, 164},
            {420, 164, 280, 164, 210, 166},
            {130, 168, 78, 220, 64, 304},
            {50, 392, 46, 500, 66, 590},
            {84, 668, 136, 712, 200, 712},
            {250, 712, 272, 682, 290, 646},
            {308, 608, 330, 578, 372, 568},
            {420, 558, 460, 558, 500, 558},
    };
    private final VPath body = mirrored(HALF);
    private final VPath center;
    private final VPath touchpad = new VPath().roundRect(336, 164, 664, 352, 0, 0, 40, 40);
    private final VPath lightL = new VPath().roundRect(322, 186, 330, 330, 4);
    private final VPath lightR = lightL.mirrorX(500);
    private final VPath l2 = new VPath().roundRect(160, 14, 310, 124, 42, 42, 12, 12);
    private final VPath r2 = l2.mirrorX(500);
    private final VPath l1 = new VPath().roundRect(150, 128, 318, 190, 26, 26, 0, 0);
    private final VPath r1 = l1.mirrorX(500);
    private final VPath create = new VPath().roundRect(294, 196, 314, 236, 10);
    private final VPath options = create.mirrorX(500);
    private final VPath mute = new VPath().roundRect(474, 524, 526, 540, 8);
    private final VPath[] arms = psArms(204, 336, 78, 25, 30, 8);
    private final VPath[] arrows = arrows(204, 336, 56, 18);
    private final StickLook look = new StickLook(WELL, CAP, CAP_TOP);

    public Ps5Skin() {
        // Black centre: down the touchpad sides, flaring round the sticks, then along the
        // body's own lower edge (same curves as HALF, so the edges line up exactly).
        float[] grip = HALF[5], inner = HALF[6], bottom = HALF[7];
        VPath c = new VPath();
        c.moveTo(316, 164);
        c.cubicTo(318, 250, 312, 320, 296, 368);
        c.cubicTo(276, 420, 262, 470, 268, 520);
        c.cubicTo(272, 560, 280, 600, 290, 646);
        c.cubicTo(inner[0], inner[1], inner[2], inner[3], inner[4], inner[5]);
        c.cubicTo(bottom[0], bottom[1], bottom[2], bottom[3], bottom[4], bottom[5]);
        c.cubicTo(1000 - bottom[2], bottom[3], 1000 - bottom[0], bottom[1], 1000 - inner[4], inner[5]);
        c.cubicTo(1000 - inner[2], inner[3], 1000 - inner[0], inner[1], 1000 - grip[4], grip[5]);
        c.cubicTo(720, 600, 728, 560, 732, 520);
        c.cubicTo(738, 470, 724, 420, 704, 368);
        c.cubicTo(688, 320, 682, 250, 684, 164);
        center = c.close();
    }

    @Override
    public String id() {
        return "ps5";
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, l2, 160, 14, 310, 124, s.lt, s.btn[PadState.L2], "L2", st, SHOULDER, LABEL);
        trigger(g, r2, 690, 14, 840, 124, s.rt, s.btn[PadState.R2], "R2", st, SHOULDER, LABEL);
        button(g, l1, s.btn[PadState.L1], SHOULDER, "L1", 234, 150, 24, LABEL, st);
        button(g, r1, s.btn[PadState.R1], SHOULDER, "R1", 766, 150, 24, LABEL, st);

        g.fill(body, SHELL);
        g.fill(center, CENTER);
        g.fill(touchpad, s.btn[PadState.TOUCH_CLICK] ? st.pressed : TOUCH);
        Ps4Skin.touches(g, s, st, 336, 164, 664, 352);
        g.fill(lightL, st.analog);
        g.fill(lightR, st.analog);
        button(g, create, s.btn[PadState.SELECT], BUTTON, null, 0, 0, 0, 0, st);
        button(g, options, s.btn[PadState.START], BUTTON, null, 0, 0, 0, 0, st);

        dpad(g, arms, arrows, s, BUTTON, ARROW, st);
        float fx = 796, fy = 336, d = 54, r = 27;
        faceButton(g, fx, fy - d, r, s.btn[PadState.Y], BUTTON, GLYPH_TRIANGLE, null, SYMBOL, st);
        faceButton(g, fx + d, fy, r, s.btn[PadState.B], BUTTON, GLYPH_CIRCLE, null, SYMBOL, st);
        faceButton(g, fx, fy + d, r, s.btn[PadState.A], BUTTON, GLYPH_CROSS, null, SYMBOL, st);
        faceButton(g, fx - d, fy, r, s.btn[PadState.X], BUTTON, GLYPH_SQUARE, null, SYMBOL, st);

        stick(g, 370, 466, 62, 45, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, 630, 466, 62, 45, s.rx, s.ry, s.btn[PadState.R3], st, look);
        g.circle(500, 480, 20, s.btn[PadState.HOME] ? st.pressed : BUTTON);
        g.fill(mute, s.btn[PadState.MUTE] ? st.pressed : BUTTON);
    }
}
