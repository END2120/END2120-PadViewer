package dev.padviewer.render;

/**
 * Symmetric-stick layout in two looks: "ps4" (dark, coloured symbols) and
 * "ps5" (two-tone white shell with a dark centre). No logos are drawn.
 */
public final class PlayStationSkin extends Skin {
    private final boolean ps5;

    // Layout
    private static final float DPAD_X = 222, DPAD_Y = 300;
    private static final float FACE_X = 778, FACE_Y = 300, FACE_D = 62, FACE_R = 31;
    private static final float LS_X = 372, RS_X = 628, ST_Y = 462, WELL_R = 64, CAP_R = 46;
    private static final float TP_L = 338, TP_T = 166, TP_R = 662, TP_B = 344;
    private static final float HOME_X = 500, HOME_Y = 470;

    private final VPath body;
    private final VPath shadow;
    private final VPath panel;
    private final VPath touchpad = new VPath().roundRect(TP_L, TP_T, TP_R, TP_B, 6, 6, 26, 26);
    private final VPath l2 = new VPath().roundRect(182, 4, 318, 106, 32, 32, 10, 10);
    private final VPath r2 = l2.mirrorX(500);
    private final VPath l1 = new VPath().roundRect(172, 110, 322, 196, 24, 24, 8, 8);
    private final VPath r1 = l1.mirrorX(500);
    private final VPath share = new VPath().roundRect(286, 186, 310, 232, 12);
    private final VPath options = share.mirrorX(500);
    private final VPath mute = new VPath().roundRect(476, 512, 524, 528, 8);
    private final VPath[] arms = new VPath[4];
    private final VPath[] arrows = new VPath[4];
    private final VPath lightL = new VPath().roundRect(TP_L - 16, TP_T + 30, TP_L - 8, TP_B - 20, 4);
    private final VPath lightR = lightL.mirrorX(500);
    private final Grad bodyGrad;
    private final Grad panelGrad;
    private final Grad tpGrad;
    private final StickLook stickLook = new StickLook();

    // Colours
    private final int bodyEdge, faceBase, faceEdge, labelOnBody, triggerBase, triggerEdge, bumperBase,
            dpadBase, dpadArrow, smallBase;
    private final int[] symbolColors;

    public PlayStationSkin(boolean ps5) {
        this.ps5 = ps5;
        body = buildBody(ps5);
        shadow = body.offset(0, 12);
        panel = ps5 ? buildPanel() : null;
        for (int i = 0; i < 4; i++) {
            arms[i] = psArm(DPAD_X, DPAD_Y, i);
        }
        arrows[0] = arrow(DPAD_X, DPAD_Y - 58, 0, 20);
        arrows[1] = arrow(DPAD_X, DPAD_Y + 58, 1, 20);
        arrows[2] = arrow(DPAD_X - 58, DPAD_Y, 2, 20);
        arrows[3] = arrow(DPAD_X + 58, DPAD_Y, 3, 20);

        if (ps5) {
            bodyGrad = Grad.linear(0, 160, 0, 660, new int[]{0xFFF7F7F9, 0xFFE3E4E8, 0xFFCFD0D6},
                    new float[]{0f, 0.55f, 1f});
            panelGrad = Grad.linear(0, 166, 0, 520, 0xFF23252B, 0xFF121317);
            tpGrad = Grad.linear(0, TP_T, 0, TP_B, 0xFF2A2C32, 0xFF1A1B20);
            bodyEdge = 0xFFB9BBC2;
            faceBase = 0xFF1C1D22;
            faceEdge = 0xFF3A3C43;
            labelOnBody = 0xFF4A4D55;
            triggerBase = 0xFFEDEEF1;
            triggerEdge = 0xFFB9BBC2;
            bumperBase = 0xFFE6E7EB;
            dpadBase = 0xFF1C1D22;
            dpadArrow = 0xFF8C8F98;
            smallBase = 0xFF2A2C32;
            symbolColors = new int[]{0xFFC9CCD3, 0xFFC9CCD3, 0xFFC9CCD3, 0xFFC9CCD3};
            stickLook.well = 0xFF0E0F12;
            stickLook.wellRing = 0xFF2A2C32;
            stickLook.cap = 0xFF24262C;
            stickLook.capInner = 0xFF18191D;
            stickLook.capEdge = 0xFF3B3E46;
        } else {
            bodyGrad = Grad.linear(0, 160, 0, 660, new int[]{0xFF2B2F36, 0xFF1D2025, 0xFF15171B},
                    new float[]{0f, 0.5f, 1f});
            panelGrad = null;
            tpGrad = Grad.linear(0, TP_T, 0, TP_B, 0xFF30343B, 0xFF22252B);
            bodyEdge = 0xFF0B0C0E;
            faceBase = 0xFF15171B;
            faceEdge = 0xFF353941;
            labelOnBody = 0xFFAEB3BD;
            triggerBase = 0xFF262A30;
            triggerEdge = 0xFF3A3F47;
            bumperBase = 0xFF2A2E35;
            dpadBase = 0xFF16181C;
            dpadArrow = 0xFF8A909B;
            smallBase = 0xFF16181C;
            // triangle, circle, cross, square
            symbolColors = new int[]{0xFF3CC9A0, 0xFFFF6B78, 0xFF86B3F0, 0xFFE993CF};
            stickLook.well = 0xFF101114;
            stickLook.wellRing = 0xFF30343B;
            stickLook.cap = 0xFF272A30;
            stickLook.capInner = 0xFF1A1C20;
            stickLook.capEdge = 0xFF3C4048;
        }
    }

    @Override
    public String id() {
        return ps5 ? "ps5" : "ps4";
    }

    private static VPath buildBody(boolean ps5) {
        VPath p = new VPath();
        if (!ps5) {
            p.moveTo(170, 166);
            p.cubicTo(300, 150, 700, 150, 830, 166);
            p.cubicTo(892, 174, 916, 228, 926, 300);
            p.cubicTo(946, 420, 968, 560, 908, 622);
            p.cubicTo(862, 664, 790, 652, 760, 610);
            p.cubicTo(725, 560, 700, 505, 660, 490);
            p.cubicTo(580, 470, 420, 470, 340, 490);
            p.cubicTo(300, 505, 275, 560, 240, 610);
            p.cubicTo(210, 652, 138, 664, 92, 622);
            p.cubicTo(32, 560, 54, 420, 74, 300);
            p.cubicTo(84, 228, 108, 174, 170, 166);
        } else {
            p.moveTo(176, 164);
            p.cubicTo(310, 146, 690, 146, 824, 164);
            p.cubicTo(898, 172, 930, 232, 942, 310);
            p.cubicTo(962, 430, 984, 572, 920, 632);
            p.cubicTo(872, 676, 792, 664, 760, 618);
            p.cubicTo(726, 568, 704, 516, 664, 500);
            p.cubicTo(584, 478, 416, 478, 336, 500);
            p.cubicTo(296, 516, 274, 568, 240, 618);
            p.cubicTo(208, 664, 128, 676, 80, 632);
            p.cubicTo(16, 572, 38, 430, 58, 310);
            p.cubicTo(70, 232, 102, 172, 176, 164);
        }
        return p.close();
    }

    /** DualSense-style dark centre section. */
    private static VPath buildPanel() {
        VPath p = new VPath();
        p.moveTo(334, 160);
        p.lineTo(666, 160);
        p.cubicTo(676, 250, 676, 320, 690, 360);
        p.cubicTo(708, 395, 742, 405, 748, 450);
        p.cubicTo(752, 482, 720, 502, 664, 500);
        p.cubicTo(584, 478, 416, 478, 336, 500);
        p.cubicTo(280, 502, 248, 482, 252, 450);
        p.cubicTo(258, 405, 292, 395, 310, 360);
        p.cubicTo(324, 320, 324, 250, 334, 160);
        return p.close();
    }

    /** One PlayStation-style D-pad arm, pointing at the centre. dir: 0 up, 1 down, 2 left, 3 right. */
    private static VPath psArm(float cx, float cy, int dir) {
        // Up arm in local coordinates (relative to centre), then rotated.
        float[] xy = {-25, -82, 25, -82, 25, -34, 0, -12, -25, -34};
        VPath p = new VPath();
        float rr = 10;
        // Build with rounded outer corners.
        float[] pts = new float[xy.length];
        for (int i = 0; i < xy.length; i += 2) {
            float x = xy[i], y = xy[i + 1];
            float rx, ry;
            switch (dir) {
                case 1: rx = -x; ry = -y; break;
                case 2: rx = y; ry = -x; break;
                case 3: rx = -y; ry = x; break;
                default: rx = x; ry = y;
            }
            pts[i] = cx + rx;
            pts[i + 1] = cy + ry;
        }
        // corner 0 and 1 (outer) are rounded
        float ax = pts[0], ay = pts[1], bx = pts[2], by = pts[3];
        float ux = (bx - ax), uy = (by - ay);
        float len = (float) Math.hypot(ux, uy);
        ux /= len;
        uy /= len;
        // inward direction (towards the centre) from the outer edge
        float ix = pts[8] - pts[0], iy = pts[9] - pts[1];
        float il = (float) Math.hypot(ix, iy);
        ix /= il;
        iy /= il;
        p.moveTo(ax + ix * rr, ay + iy * rr);
        p.quadTo(ax, ay, ax + ux * rr, ay + uy * rr);
        p.lineTo(bx - ux * rr, by - uy * rr);
        p.quadTo(bx, by, bx + ix * rr, by + iy * rr);
        p.lineTo(pts[4], pts[5]);
        p.lineTo(pts[6], pts[7]);
        p.lineTo(pts[8], pts[9]);
        return p.close();
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        // Triggers and bumpers sit behind the body.
        trigger(g, l2, 182, 4, 318, 106, s.lt, s.btn[PadState.L2], "L2", st, triggerBase, triggerEdge,
                ps5 ? 0xFF555963 : 0xFFB8BDC6);
        trigger(g, r2, 682, 4, 818, 106, s.rt, s.btn[PadState.R2], "R2", st, triggerBase, triggerEdge,
                ps5 ? 0xFF555963 : 0xFFB8BDC6);
        flatButton(g, l1, s.btn[PadState.L1], bumperBase, triggerEdge, "L1", 247, 134, 24,
                ps5 ? 0xFF555963 : 0xFFB8BDC6, st);
        flatButton(g, r1, s.btn[PadState.R1], bumperBase, triggerEdge, "R1", 753, 134, 24,
                ps5 ? 0xFF555963 : 0xFFB8BDC6, st);

        g.fill(shadow, 0x47000000);
        g.fill(body, bodyGrad);
        g.stroke(body, bodyEdge, 3f);
        if (ps5) {
            g.fill(panel, panelGrad);
            g.fill(lightL, alpha(st.analog, 0.75f));
            g.fill(lightR, alpha(st.analog, 0.75f));
        }

        // Touchpad
        boolean tpClick = s.btn[PadState.TOUCH_CLICK];
        g.fill(touchpad, tpGrad);
        if (tpClick) g.fill(touchpad, alpha(st.pressed, 0.75f));
        g.stroke(touchpad, tpClick ? st.pressed : (ps5 ? 0xFF3A3C43 : 0xFF3E434C), tpClick ? 5f : 3f);
        for (int i = 0; i < 2; i++) {
            if (!s.touch[i]) continue;
            float x = TP_L + 14 + s.touchX[i] * (TP_R - TP_L - 28);
            float y = TP_T + 14 + s.touchY[i] * (TP_B - TP_T - 28);
            g.circle(x, y, 22, alpha(st.analog, 0.35f));
            g.circle(x, y, 13, st.analog);
        }

        // Share / Create and Options
        flatButton(g, share, s.btn[PadState.SELECT], smallBase, ps5 ? 0xFF8E9199 : 0xFF3A3E46, null, 0, 0, 0, 0,
                st);
        flatButton(g, options, s.btn[PadState.START], smallBase, ps5 ? 0xFF8E9199 : 0xFF3A3E46, null, 0, 0, 0, 0,
                st);

        // D-pad
        dpad(g, null, arms, arrows, s, 0, dpadBase, ps5 ? 0xFF33353C : 0xFF34383F, dpadArrow, st);

        // Face buttons: top triangle (Y), right circle (B), bottom cross (A), left square (X)
        faceButton(g, FACE_X, FACE_Y - FACE_D, FACE_R, s.btn[PadState.Y], faceBase, faceEdge, GLYPH_TRIANGLE, null,
                symbolColors[0], st);
        faceButton(g, FACE_X + FACE_D, FACE_Y, FACE_R, s.btn[PadState.B], faceBase, faceEdge, GLYPH_CIRCLE, null,
                symbolColors[1], st);
        faceButton(g, FACE_X, FACE_Y + FACE_D, FACE_R, s.btn[PadState.A], faceBase, faceEdge, GLYPH_CROSS, null,
                symbolColors[2], st);
        faceButton(g, FACE_X - FACE_D, FACE_Y, FACE_R, s.btn[PadState.X], faceBase, faceEdge, GLYPH_SQUARE, null,
                symbolColors[3], st);

        // Sticks
        stick(g, LS_X, ST_Y, WELL_R, CAP_R, s.lx, s.ly, s.btn[PadState.L3], st, stickLook);
        stick(g, RS_X, ST_Y, WELL_R, CAP_R, s.rx, s.ry, s.btn[PadState.R3], st, stickLook);

        // Home (no logo, just a round button)
        boolean home = s.btn[PadState.HOME];
        if (home) glow(g, HOME_X, HOME_Y, 20, st.pressed);
        g.circle(HOME_X, HOME_Y, 20, home ? st.pressed : (ps5 ? 0xFF2A2C32 : 0xFF15171B));
        g.ring(HOME_X, HOME_Y, 19, home ? alpha(0xFFFFFFFF, 0.5f) : (ps5 ? 0xFF4A4D55 : 0xFF3A3E46), 2.5f);

        if (ps5) {
            boolean m = s.btn[PadState.MUTE];
            g.fill(mute, m ? st.pressed : 0xFF2A2C32);
            g.stroke(mute, m ? alpha(0xFFFFFFFF, 0.5f) : 0xFF4A4D55, 2f);
        } else {
            // speaker grille
            for (int i = -2; i <= 2; i++) g.circle(500 + i * 13, 520, 3.2f, 0xFF0D0E10);
        }
    }
}
