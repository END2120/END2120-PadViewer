package dev.padviewer.render;

/** Xbox Wireless Controller style: compact rounded body, offset sticks, coloured letters. */
public final class XboxSkin extends Skin {
    private static final int BODY = 0xFF22242A, BUTTON = 0xFF33363E, DARK = 0xFF17181C, WELL = 0xFF131418,
            CAP = 0xFF363941, CAP_TOP = 0xFF2B2D34, LABEL = 0xFFB4B8C1, ICON = 0xFF9FA3AC;
    // A, B, X, Y
    private static final int[] LETTER = {0xFF5DC45F, 0xFFF25A55, 0xFF4492F2, 0xFFF5C842};

    private final VPath body = mirrored(new float[][]{
            {500, 180},
            {440, 180, 340, 156, 244, 166},
            {150, 176, 86, 236, 64, 330},
            {42, 424, 40, 540, 70, 616},
            {96, 684, 164, 706, 218, 684},
            {262, 666, 280, 626, 300, 596},
            {324, 560, 356, 540, 404, 536},
            {444, 534, 472, 534, 500, 534},
    });
    private final VPath lt = new VPath().roundRect(168, 12, 316, 118, 42, 42, 12, 12);
    private final VPath rt = lt.mirrorX(500);
    private final VPath lb;
    private final VPath rb;
    private final VPath[] arms = crossArms(386, 470, 62, 22, 8);
    private final VPath[] arrows = arrows(386, 470, 42, 15);
    private final VPath share = new VPath().roundRect(482, 392, 518, 414, 11);
    private final VPath viewIcon = new VPath().roundRect(422, 322, 438, 336, 2).roundRect(428, 328, 444, 342, 2);
    private final VPath menuIcon = new VPath().moveTo(561, 325).lineTo(579, 325).moveTo(561, 332).lineTo(579, 332)
            .moveTo(561, 339).lineTo(579, 339);
    private final StickLook look = new StickLook(WELL, CAP, CAP_TOP);

    public XboxSkin() {
        lb = new VPath();
        lb.moveTo(128, 226);
        lb.cubicTo(160, 160, 240, 126, 330, 124);
        lb.cubicTo(352, 124, 366, 134, 368, 150);
        lb.lineTo(370, 180);
        lb.cubicTo(300, 172, 210, 192, 150, 248);
        lb.close();
        rb = lb.mirrorX(500);
    }

    @Override
    public String id() {
        return "xbox";
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, lt, 168, 12, 316, 118, s.lt, s.btn[PadState.L2], "LT", st, BUTTON, LABEL);
        trigger(g, rt, 684, 12, 832, 118, s.rt, s.btn[PadState.R2], "RT", st, BUTTON, LABEL);
        button(g, lb, s.btn[PadState.L1], BUTTON, "LB", 262, 148, 24, LABEL, st);
        button(g, rb, s.btn[PadState.R1], BUTTON, "RB", 738, 148, 24, LABEL, st);

        g.fill(body, BODY);

        boolean home = s.btn[PadState.HOME];
        g.circle(500, 236, 30, home ? st.pressed : DARK);
        g.ring(500, 236, 15, home ? onColor(st.pressed) : ICON, 5);

        boolean view = s.btn[PadState.SELECT], menu = s.btn[PadState.START];
        g.circle(433, 332, 18, view ? st.pressed : DARK);
        g.stroke(viewIcon, view ? onColor(st.pressed) : ICON, 2.5f);
        g.circle(570, 332, 18, menu ? st.pressed : DARK);
        g.stroke(menuIcon, menu ? onColor(st.pressed) : ICON, 2.5f);
        g.fill(share, s.btn[PadState.CAPTURE] ? st.pressed : DARK);

        g.circle(386, 470, 66, DARK);
        dpad(g, arms, arrows, s, BUTTON, ICON, st);

        float fx = 724, fy = 332, d = 56, r = 28;
        faceButton(g, fx, fy + d, r, s.btn[PadState.A], DARK, 0, "A", LETTER[0], st);
        faceButton(g, fx + d, fy, r, s.btn[PadState.B], DARK, 0, "B", LETTER[1], st);
        faceButton(g, fx - d, fy, r, s.btn[PadState.X], DARK, 0, "X", LETTER[2], st);
        faceButton(g, fx, fy - d, r, s.btn[PadState.Y], DARK, 0, "Y", LETTER[3], st);

        stick(g, 276, 332, 60, 44, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, 614, 470, 60, 44, s.rx, s.ry, s.btn[PadState.R3], st, look);
    }
}
