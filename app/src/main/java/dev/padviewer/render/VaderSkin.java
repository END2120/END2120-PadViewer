package dev.padviewer.render;

/**
 * Flydigi Vader 5 Pro style: Xbox-type layout with a flatter top and longer grips,
 * black with gold stick rings, C/Z face buttons, LM/RM and the M1-M4 back buttons.
 */
public final class VaderSkin extends Skin {
    private static final int BODY = 0xFF1B1B1E, PANEL = 0xFF252529, BUTTON = 0xFF2E2E33, DARK = 0xFF121214,
            WELL = 0xFF0E0E10, CAP = 0xFF2F2F35, CAP_TOP = 0xFF26262B, GOLD = 0xFFC8A15A, LABEL = 0xFFE3D3B0,
            ICON = 0xFFB9A57E;

    private final VPath body = mirrored(new float[][]{
            {500, 166},
            {420, 166, 300, 164, 206, 166},
            {148, 168, 104, 190, 82, 238},
            {62, 290, 50, 380, 54, 462},
            {58, 556, 80, 640, 120, 688},
            {146, 714, 208, 718, 236, 688},
            {260, 660, 280, 616, 304, 590},
            {330, 562, 368, 554, 410, 554},
            {450, 554, 480, 554, 500, 554},
    });
    // Tapered centre panel ("V") around the home button
    private final VPath panel = new VPath().moveTo(404, 190).lineTo(596, 190).lineTo(560, 300)
            .quadTo(552, 318, 532, 318).lineTo(468, 318).quadTo(448, 318, 440, 300).close();
    private final VPath lt = new VPath().roundRect(166, 12, 312, 116, 40, 40, 12, 12);
    private final VPath rt = lt.mirrorX(500);
    private final VPath lb = new VPath().roundRect(130, 122, 330, 184, 30, 30, 0, 0);
    private final VPath rb = lb.mirrorX(500);
    private final VPath lm = new VPath().roundRect(340, 136, 398, 162, 13);
    private final VPath rm = lm.mirrorX(500);
    private final VPath[] arms = crossArms(384, 476, 62, 22, 8);
    private final VPath[] arrows = arrows(384, 476, 42, 15);
    private final VPath view = new VPath().roundRect(414, 320, 450, 342, 11);
    private final VPath menu = view.mirrorX(500);
    private final VPath[] back = new VPath[4];
    private static final float[] BACK_X = {404, 452, 548, 596};
    private static final String[] BACK_LABEL = {"M3", "M1", "M2", "M4"};
    private static final int[] BACK_BTN = {PadState.M3, PadState.M1, PadState.M2, PadState.M4};
    private final StickLook look = new StickLook(WELL, CAP, CAP_TOP);

    public VaderSkin() {
        look.ring = GOLD;
        for (int i = 0; i < 4; i++) back[i] = new VPath().roundRect(BACK_X[i] - 21, 600, BACK_X[i] + 21, 630, 12);
    }

    @Override
    public String id() {
        return "vader";
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, lt, 166, 12, 312, 116, s.lt, s.btn[PadState.L2], "LT", st, BUTTON, LABEL);
        trigger(g, rt, 688, 12, 834, 116, s.rt, s.btn[PadState.R2], "RT", st, BUTTON, LABEL);
        button(g, lb, s.btn[PadState.L1], BUTTON, "LB", 230, 146, 24, LABEL, st);
        button(g, rb, s.btn[PadState.R1], BUTTON, "RB", 770, 146, 24, LABEL, st);
        button(g, lm, s.btn[PadState.LM], BUTTON, "LM", 369, 149, 17, LABEL, st);
        button(g, rm, s.btn[PadState.RM], BUTTON, "RM", 631, 149, 17, LABEL, st);

        g.fill(body, BODY);
        g.fill(panel, PANEL);
        boolean home = s.btn[PadState.HOME];
        g.circle(500, 246, 28, home ? st.pressed : DARK);
        g.ring(500, 246, 28, home ? st.pressed : GOLD, 4);
        button(g, view, s.btn[PadState.SELECT], DARK, null, 0, 0, 0, 0, st);
        button(g, menu, s.btn[PadState.START], DARK, null, 0, 0, 0, 0, st);

        g.circle(384, 476, 66, DARK);
        dpad(g, arms, arrows, s, BUTTON, ICON, st);

        float fx = 730, fy = 330, d = 56, r = 28;
        faceButton(g, fx, fy + d, r, s.btn[PadState.A], DARK, 0, "A", LABEL, st);
        faceButton(g, fx + d, fy, r, s.btn[PadState.B], DARK, 0, "B", LABEL, st);
        faceButton(g, fx - d, fy, r, s.btn[PadState.X], DARK, 0, "X", LABEL, st);
        faceButton(g, fx, fy - d, r, s.btn[PadState.Y], DARK, 0, "Y", LABEL, st);
        faceButton(g, 742, 458, 21, s.btn[PadState.C], DARK, 0, "C", ICON, st);
        faceButton(g, 800, 424, 21, s.btn[PadState.Z], DARK, 0, "Z", ICON, st);

        stick(g, 274, 330, 58, 43, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, 616, 476, 58, 43, s.rx, s.ry, s.btn[PadState.R3], st, look);

        for (int i = 0; i < 4; i++) {
            boolean on = s.btn[BACK_BTN[i]];
            g.fill(back[i], on ? st.pressed : DARK);
            g.text(BACK_LABEL[i], BACK_X[i], 615, 17, on ? onColor(st.pressed) : ICON, true);
        }
    }
}
