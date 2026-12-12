package dev.padviewer.render;

/** Xbox Wireless Controller, traced from a front photo. */
public final class XboxSkin extends Skin {
    private static final int BODY = 0xFF2C2D30, BUMPER = 0xFF232427, DARK = 0xFF1C1D1F, WELL = 0xFF19191B,
            STICK = 0xFF2A2B2E, STICK_TOP = 0xFF222325, GUIDE = 0xFFE4E5E7, ICON = 0xFFA4A7AD, LABEL = 0xFFB4B8C1,
            TRIGGER = 0xFF35373C;
    // A, B, X, Y
    private static final int[] LETTER = {0xFF63C64F, 0xFFE8483F, 0xFF2F8CE8, 0xFFF0CC3A};

    static final float FACE_X = 716, FACE_Y = 290, FACE_D = 56, FACE_R = 27;
    static final float DPAD_X = 388, DPAD_Y = 426;

    private final VPath body = VPath.smoothClosed(Traced.XBOX_BODY);
    private final VPath lb = VPath.smoothClosed(Traced.XBOX_LB);
    private final VPath rb = lb.mirrorX(500);
    private final VPath lt = new VPath().roundRect(216, 4, 334, 110, 38, 38, 12, 12);
    private final VPath rt = lt.mirrorX(500);
    // four identical arms meeting diagonally in the middle, so every direction lights the same way
    private final VPath[] arms = psArms(DPAD_X, DPAD_Y, 52, 18, 18, 0);
    private final VPath share = new VPath().roundRect(478, 323, 522, 345, 11);
    private final VPath viewIcon = new VPath().roundRect(427, 278, 441, 290, 2).roundRect(432, 283, 446, 295, 2);
    private final VPath menuIcon = new VPath().moveTo(555, 280).lineTo(571, 280).moveTo(555, 286).lineTo(571, 286)
            .moveTo(555, 292).lineTo(571, 292);
    private final VPath shareIcon = new VPath().moveTo(493, 339).lineTo(507, 339).moveTo(500, 336).lineTo(500, 327)
            .moveTo(496, 331).lineTo(500, 327).lineTo(504, 331);
    private final StickLook look = new StickLook(WELL, STICK, STICK_TOP);

    @Override
    public String id() {
        return "xbox";
    }

    @Override
    public VPath silhouette() {
        return body;
    }

    @Override
    public float[] photoRef() {
        return Traced.XBOX_PHOTO;
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, lt, 216, 4, 334, 110, s.lt, s.btn[PadState.L2], "LT", st, TRIGGER, LABEL);
        trigger(g, rt, 666, 4, 784, 110, s.rt, s.btn[PadState.R2], "RT", st, TRIGGER, LABEL);

        base(g, body, BODY);
        button(g, lb, s.btn[PadState.L1], BUMPER, st);
        button(g, rb, s.btn[PadState.R1], BUMPER, st);
        label(g, "LB", 290, 144, 20, s.btn[PadState.L1], LABEL, st);
        label(g, "RB", 710, 144, 20, s.btn[PadState.R1], LABEL, st);

        // Guide button (plain disc, no logo)
        roundButton(g, 499, 201, 31, s.btn[PadState.HOME], GUIDE, st);

        boolean view = s.btn[PadState.SELECT], menu = s.btn[PadState.START], cap = s.btn[PadState.CAPTURE];
        roundButton(g, 437, 286, 18, view, DARK, st);
        roundButton(g, 563, 286, 18, menu, DARK, st);
        button(g, share, cap, DARK, st);
        if (!photo || view) g.stroke(viewIcon, view ? onColor(st.pressed) : ICON, 2.2f);
        if (!photo || menu) g.stroke(menuIcon, menu ? onColor(st.pressed) : ICON, 2.2f);
        if (!photo || cap) g.stroke(shareIcon, cap ? onColor(st.pressed) : ICON, 2.2f);

        baseCircle(g, DPAD_X, DPAD_Y, 68, DARK);
        dpad(g, arms, null, s, 0xFF2A2B2E, 0, st);

        faceButton(g, FACE_X, FACE_Y + FACE_D, FACE_R, s.btn[PadState.A], DARK, 0, "A", LETTER[0], st);
        faceButton(g, FACE_X + FACE_D, FACE_Y, FACE_R, s.btn[PadState.B], DARK, 0, "B", LETTER[1], st);
        faceButton(g, FACE_X - FACE_D, FACE_Y, FACE_R, s.btn[PadState.X], DARK, 0, "X", LETTER[2], st);
        faceButton(g, FACE_X, FACE_Y - FACE_D, FACE_R, s.btn[PadState.Y], DARK, 0, "Y", LETTER[3], st);

        stick(g, 282, 287, 50, 282, 287, 34, 26, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, 614, 413, 50, 614, 413, 34, 26, s.rx, s.ry, s.btn[PadState.R3], st, look);
    }
}
