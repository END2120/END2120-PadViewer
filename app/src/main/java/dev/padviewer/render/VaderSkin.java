package dev.padviewer.render;

/** Flydigi Vader 5 Pro, traced from a front photo: V panel, gold rings and trim, C/Z, back buttons. */
public final class VaderSkin extends Skin {
    private static final int BODY = 0xFF232326, PANEL = 0xFF55565B, BUMPER = 0xFF2B2B2F, DARK = 0xFF1A1A1C,
            WELL = 0xFF151517, STICK = 0xFF2C2C30, STICK_TOP = 0xFF252528, GOLD = 0xFFC69F58, LABEL = 0xFFD9D9DC,
            ICON = 0xFF9A9AA0, TRIGGER = 0xFF323236;

    static final float FACE_X = 717, FACE_Y = 255, FACE_D = 54, FACE_R = 27;
    // D-pad: measured on the photo (cross centre and arm edges)
    static final float DPAD_X = 386, DPAD_Y = 368;

    private final VPath body = VPath.smoothClosed(Traced.VADER_BODY);
    private final VPath panel = VPath.smoothClosed(Traced.VADER_PANEL);
    private final float[] trimPts = VPath.withMirror(Traced.VADER_TRIM_LEFT, 500);
    private final VPath trim = VPath.smoothOpen(trimPts);
    private final VPath[] trimSegs = new VPath[trimPts.length / 2 - 1];
    private static final float TRIM_W = 11f;
    private final VPath lb = VPath.smoothClosed(Traced.VADER_LB);
    private final VPath rb = lb.mirrorX(500);
    private final VPath lt = new VPath().roundRect(226, 4, 344, 110, 38, 38, 12, 12);
    private final VPath rt = lt.mirrorX(500);
    private final VPath lm = new VPath().roundRect(156, 92, 212, 116, 12);
    private final VPath rm = lm.mirrorX(500);
    private final VPath dpadBase = new VPath().roundRect(310, 295, 462, 443, 48);
    // four identical arms meeting diagonally in the middle, so every direction lights the same way
    private final VPath[] arms = psArms(DPAD_X, DPAD_Y, 74, 24, 24, 0);
    private final VPath pill = new VPath().roundRect(-24, -10, 24, 10, 10);
    private final VPath[] back = new VPath[4];
    private static final float[] BACK_X = {404, 452, 548, 596};
    private static final String[] BACK_LABEL = {"M3", "M1", "M2", "M4"};
    private static final int[] BACK_BTN = {PadState.M3, PadState.M1, PadState.M2, PadState.M4};
    private final StickLook look = new StickLook(WELL, STICK, STICK_TOP);

    public VaderSkin() {
        look.ring = GOLD;
        look.ringWidth = 16f;
        for (int i = 0; i < 4; i++) back[i] = new VPath().roundRect(BACK_X[i] - 21, 556, BACK_X[i] + 21, 584, 12);
        for (int i = 0; i < trimSegs.length; i++) {
            trimSegs[i] = new VPath().moveTo(trimPts[2 * i], trimPts[2 * i + 1])
                    .lineTo(trimPts[2 * i + 2], trimPts[2 * i + 3]);
        }
    }

    @Override
    public String id() {
        return "vader";
    }

    @Override
    public VPath silhouette() {
        return body;
    }

    @Override
    public float[] photoRef() {
        return Traced.VADER_PHOTO;
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        trigger(g, lt, 226, 4, 344, 110, s.lt, s.btn[PadState.L2], "LT", st, TRIGGER, LABEL);
        trigger(g, rt, 656, 4, 774, 110, s.rt, s.btn[PadState.R2], "RT", st, TRIGGER, LABEL);
        // LM/RM and the back buttons aren't visible from the front: always drawn, also over a photo
        g.fill(lm, s.btn[PadState.LM] ? st.pressed : TRIGGER);
        g.fill(rm, s.btn[PadState.RM] ? st.pressed : TRIGGER);
        g.text("LM", 184, 104, 16, s.btn[PadState.LM] ? onColor(st.pressed) : LABEL, true);
        g.text("RM", 816, 104, 16, s.btn[PadState.RM] ? onColor(st.pressed) : LABEL, true);

        base(g, body, BODY);
        button(g, lb, s.btn[PadState.L1], BUMPER, st);
        button(g, rb, s.btn[PadState.R1], BUMPER, st);
        label(g, "LB", 300, 142, 20, s.btn[PadState.L1], LABEL, st);
        label(g, "RB", 700, 142, 20, s.btn[PadState.R1], LABEL, st);
        base(g, panel, PANEL);
        ledStrip(g, st);

        // Home (where the logo sits; drawn as a plain ring)
        boolean home = s.btn[PadState.HOME];
        if (home) g.circle(500, 175, 30, st.pressed);
        else if (!photo) g.ring(500, 175, 22, 0xFFD5D5D8, 4f);

        // View / Menu: pills tilted along the V
        pillButton(g, 431, 238, 33f, s.btn[PadState.SELECT], st);
        pillButton(g, 569, 238, -33f, s.btn[PadState.START], st);

        base(g, dpadBase, DARK);
        dpad(g, arms, null, s, 0xFF2D2D31, 0, st);

        faceButton(g, FACE_X, FACE_Y + FACE_D, FACE_R, s.btn[PadState.A], DARK, 0, "A", ICON, st);
        faceButton(g, FACE_X + FACE_D, FACE_Y, FACE_R, s.btn[PadState.B], DARK, 0, "B", ICON, st);
        faceButton(g, FACE_X - FACE_D, FACE_Y, FACE_R, s.btn[PadState.X], DARK, 0, "X", ICON, st);
        faceButton(g, FACE_X, FACE_Y - FACE_D, FACE_R, s.btn[PadState.Y], DARK, 0, "Y", ICON, st);
        faceButton(g, 757, 389, 25, s.btn[PadState.C], DARK, 0, "C", ICON, st);
        faceButton(g, 814, 350, 25, s.btn[PadState.Z], DARK, 0, "Z", ICON, st);

        // Sticks centred on their gold rings (centres fitted to the rings in the photo).
        stick(g, 279, 253.5f, 57, 279, 253.5f, 34, 26, s.lx, s.ly, s.btn[PadState.L3], st, look);
        stick(g, 612, 372.5f, 57, 612, 372.5f, 34, 26, s.rx, s.ry, s.btn[PadState.R3], st, look);

        for (int i = 0; i < 4; i++) {
            boolean on = s.btn[BACK_BTN[i]];
            g.fill(back[i], on ? st.pressed : DARK);
            g.text(BACK_LABEL[i], BACK_X[i], 570, 17, on ? onColor(st.pressed) : ICON, true);
        }
    }

    /** The LED strip along the lower edge: synced colours if available, otherwise the photo's gold. */
    private void ledStrip(Gfx g, SkinStyle st) {
        int[] led = st.led;
        if (led == null || led.length == 0) {
            if (!photo) g.stroke(trim, GOLD, TRIM_W);
            return;
        }
        int n = trimSegs.length;
        for (int i = 0; i < n; i++) {
            float u = (i + 0.5f) / n * (led.length - 1);
            int a = (int) u;
            int b = Math.min(led.length - 1, a + 1);
            g.stroke(trimSegs[i], lerp(led[a], led[b], u - a), TRIM_W);
        }
    }

    private static int lerp(int c0, int c1, float t) {
        int r = Math.round(((c0 >> 16) & 0xFF) + (((c1 >> 16) & 0xFF) - ((c0 >> 16) & 0xFF)) * t);
        int gg = Math.round(((c0 >> 8) & 0xFF) + (((c1 >> 8) & 0xFF) - ((c0 >> 8) & 0xFF)) * t);
        int b = Math.round((c0 & 0xFF) + ((c1 & 0xFF) - (c0 & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (gg << 8) | b;
    }

    private void pillButton(Gfx g, float cx, float cy, float deg, boolean on, SkinStyle st) {
        if (!on && photo) return;
        g.save();
        g.translate(cx, cy);
        g.rotate(deg, 0, 0);
        g.fill(pill, on ? st.pressed : DARK);
        g.restore();
    }
}
