package dev.padviewer.render;

/**
 * Offset-stick layout in two looks: "xbox" (carbon black, coloured letters) and
 * "vader" (black and gold, with C/Z face buttons, LM/RM and M1-M4 back buttons).
 * No logos are drawn.
 */
public final class XboxLayoutSkin extends Skin {
    private final boolean vader;

    private static final float LS_X = 272, LS_Y = 300, RS_X = 618, RS_Y = 452, WELL_R = 62, CAP_R = 45;
    private static final float DPAD_X = 382, DPAD_Y = 452;
    private static final float FACE_X = 728, FACE_Y = 300, FACE_D = 60, FACE_R = 31;
    private static final float HOME_X = 500, HOME_Y = 222;

    private final VPath body;
    private final VPath shadow;
    private final VPath lt = new VPath().roundRect(186, 4, 322, 104, 32, 32, 10, 10);
    private final VPath rt = lt.mirrorX(500);
    private final VPath lb;
    private final VPath rb;
    private final VPath dpadPlate;
    private final VPath[] arms;
    private final VPath[] arrows = new VPath[4];
    private final VPath view = new VPath().circle(434, 300, 17);
    private final VPath menu = new VPath().circle(566, 300, 17);
    private final VPath share = new VPath().roundRect(482, 352, 518, 372, 10);
    private final VPath viewIcon = new VPath();
    private final VPath menuIcon = new VPath();
    // Vader extras
    private final VPath lm = new VPath().roundRect(340, 76, 394, 102, 13);
    private final VPath rm = lm.mirrorX(500);
    private final VPath[] back = new VPath[4];
    private final float[] backX = {404, 452, 548, 596};
    private final String[] backLabel = {"M3", "M1", "M2", "M4"};
    private final int[] backBtn = {PadState.M3, PadState.M1, PadState.M2, PadState.M4};

    private final Grad bodyGrad;
    private final StickLook stickLook = new StickLook();
    private final int bodyEdge, faceBase, faceEdge, bumperBase, edge, label, dpadBase, smallBase, accent;
    private final int[] letterColors;

    public XboxLayoutSkin(boolean vader) {
        this.vader = vader;
        body = buildBody(vader);
        shadow = body.offset(0, 12);
        lb = new VPath();
        lb.moveTo(150, 210);
        lb.cubicTo(176, 152, 250, 114, 330, 110);
        lb.cubicTo(350, 109, 362, 116, 364, 128);
        lb.lineTo(366, 168);
        lb.cubicTo(300, 168, 230, 184, 184, 226);
        lb.cubicTo(170, 238, 146, 232, 150, 214);
        lb.close();
        rb = lb.mirrorX(500);

        dpadPlate = new VPath().circle(DPAD_X, DPAD_Y, 64);
        arms = crossArms(DPAD_X, DPAD_Y, 58, 20, 14);
        arrows[0] = arrow(DPAD_X, DPAD_Y - 38, 0, 14);
        arrows[1] = arrow(DPAD_X, DPAD_Y + 38, 1, 14);
        arrows[2] = arrow(DPAD_X - 38, DPAD_Y, 2, 14);
        arrows[3] = arrow(DPAD_X + 38, DPAD_Y, 3, 14);

        // View: two overlapping rectangles. Menu: three lines.
        viewIcon.roundRect(424, 289, 440, 303, 2);
        viewIcon.roundRect(429, 296, 445, 310, 2);
        menuIcon.moveTo(557, 293).lineTo(575, 293).moveTo(557, 300).lineTo(575, 300).moveTo(557, 307).lineTo(575, 307);

        for (int i = 0; i < 4; i++) {
            back[i] = new VPath().roundRect(backX[i] - 21, 560, backX[i] + 21, 592, 12);
        }

        if (vader) {
            bodyGrad = Grad.linear(0, 150, 0, 660, new int[]{0xFF26262A, 0xFF18181B, 0xFF101012},
                    new float[]{0f, 0.5f, 1f});
            bodyEdge = 0xFF060607;
            faceBase = 0xFF141416;
            faceEdge = 0xFF8C7442;
            bumperBase = 0xFF232327;
            edge = 0xFF3A3A40;
            label = 0xFFD9C08A;
            dpadBase = 0xFF1B1B1E;
            smallBase = 0xFF1B1B1E;
            accent = 0xFFC9A45C;
            letterColors = new int[]{0xFFE8E2D4, 0xFFE8E2D4, 0xFFE8E2D4, 0xFFE8E2D4};
            stickLook.well = 0xFF0C0C0E;
            stickLook.wellRing = 0xFF2E2E33;
            stickLook.cap = 0xFF222226;
            stickLook.capInner = 0xFF161618;
            stickLook.capEdge = 0xFF3C3C42;
            stickLook.accentRing = 0xFFB8934F;
        } else {
            bodyGrad = Grad.linear(0, 150, 0, 660, new int[]{0xFF2C2E33, 0xFF1F2125, 0xFF16171A},
                    new float[]{0f, 0.5f, 1f});
            bodyEdge = 0xFF09090B;
            faceBase = 0xFF16171A;
            faceEdge = 0xFF34363C;
            bumperBase = 0xFF2A2C31;
            edge = 0xFF3B3D44;
            label = 0xFFAEB2BB;
            dpadBase = 0xFF1E2024;
            smallBase = 0xFF1A1B1F;
            accent = 0;
            // A, B, X, Y
            letterColors = new int[]{0xFF57C25A, 0xFFF0534F, 0xFF3D8EF0, 0xFFF4C63C};
            stickLook.well = 0xFF101114;
            stickLook.wellRing = 0xFF303238;
            stickLook.cap = 0xFF292B30;
            stickLook.capInner = 0xFF1C1D21;
            stickLook.capEdge = 0xFF3D4047;
        }
    }

    @Override
    public String id() {
        return vader ? "vader" : "xbox";
    }

    private static VPath buildBody(boolean vader) {
        VPath p = new VPath();
        if (!vader) {
            p.moveTo(206, 180);
            p.cubicTo(320, 146, 420, 168, 500, 168);
            p.cubicTo(580, 168, 680, 146, 794, 180);
            p.cubicTo(872, 202, 916, 262, 938, 342);
            p.cubicTo(964, 452, 976, 566, 926, 620);
            p.cubicTo(880, 668, 800, 654, 764, 604);
            p.cubicTo(728, 552, 700, 516, 640, 512);
            p.cubicTo(560, 506, 440, 506, 360, 512);
            p.cubicTo(300, 516, 272, 552, 236, 604);
            p.cubicTo(200, 654, 120, 668, 74, 620);
            p.cubicTo(24, 566, 36, 452, 62, 342);
            p.cubicTo(84, 262, 128, 202, 206, 180);
        } else {
            p.moveTo(200, 176);
            p.cubicTo(300, 150, 400, 160, 452, 170);
            p.lineTo(548, 170);
            p.cubicTo(600, 160, 700, 150, 800, 176);
            p.cubicTo(880, 198, 922, 258, 944, 340);
            p.cubicTo(970, 450, 984, 570, 930, 628);
            p.cubicTo(884, 676, 802, 662, 766, 610);
            p.cubicTo(730, 556, 700, 520, 640, 514);
            p.cubicTo(560, 506, 440, 506, 360, 514);
            p.cubicTo(300, 520, 270, 556, 234, 610);
            p.cubicTo(198, 662, 116, 676, 70, 628);
            p.cubicTo(16, 570, 30, 450, 56, 340);
            p.cubicTo(78, 258, 120, 198, 200, 176);
        }
        return p.close();
    }

    @Override
    protected void drawSkin(Gfx g, PadState s, SkinStyle st) {
        String lName = "LT", rName = "RT";
        trigger(g, lt, 186, 4, 322, 104, s.lt, s.btn[PadState.L2], lName, st, bumperBase, edge, label);
        trigger(g, rt, 678, 4, 814, 104, s.rt, s.btn[PadState.R2], rName, st, bumperBase, edge, label);
        if (vader) {
            flatButton(g, lm, s.btn[PadState.LM], bumperBase, edge, "LM", 367, 89, 18, label, st);
            flatButton(g, rm, s.btn[PadState.RM], bumperBase, edge, "RM", 633, 89, 18, label, st);
        }
        flatButton(g, lb, s.btn[PadState.L1], bumperBase, edge, "LB", 268, 140, 24, label, st);
        flatButton(g, rb, s.btn[PadState.R1], bumperBase, edge, "RB", 732, 140, 24, label, st);

        g.fill(shadow, 0x47000000);
        g.fill(body, bodyGrad);
        g.stroke(body, bodyEdge, 3f);
        if (vader) {
            // gold trim line along the top edge
            g.line(452, 182, 548, 182, alpha(accent, 0.8f), 3f);
        }

        // Home button (plain circle, no logo)
        boolean home = s.btn[PadState.HOME];
        if (home) glow(g, HOME_X, HOME_Y, 28, st.pressed);
        g.circle(HOME_X, HOME_Y, 28, home ? st.pressed : (vader ? 0xFF141416 : 0xFF17181B));
        g.ring(HOME_X, HOME_Y, 27, home ? alpha(0xFFFFFFFF, 0.5f) : (vader ? accent : 0xFF45484F), 3f);
        g.ring(HOME_X, HOME_Y, 15, home ? onColor(st.pressed) : (vader ? alpha(accent, 0.7f) : 0xFF5A5E66), 4f);

        // View / Menu / Share
        smallRound(g, view, viewIcon, s.btn[PadState.SELECT], st);
        smallRound(g, menu, menuIcon, s.btn[PadState.START], st);
        if (!vader) {
            boolean cap = s.btn[PadState.CAPTURE];
            g.fill(share, cap ? st.pressed : smallBase);
            g.stroke(share, cap ? alpha(0xFFFFFFFF, 0.5f) : 0xFF45484F, 2.5f);
        }

        // D-pad
        g.fill(dpadPlate, vader ? 0xFF0E0E10 : 0xFF141518);
        g.ring(DPAD_X, DPAD_Y, 63, vader ? alpha(accent, 0.55f) : 0xFF2C2E34, 3f);
        dpad(g, null, arms, arrows, s, 0, dpadBase, edge, vader ? 0xFF9C8A66 : 0xFF7C8089, st);
        g.circle(DPAD_X, DPAD_Y, 12, vader ? 0xFF141416 : 0xFF16171A);

        // Face buttons: A bottom, B right, X left, Y top
        faceButton(g, FACE_X, FACE_Y + FACE_D, FACE_R, s.btn[PadState.A], faceBase, faceEdge, 0, "A",
                letterColors[0], st);
        faceButton(g, FACE_X + FACE_D, FACE_Y, FACE_R, s.btn[PadState.B], faceBase, faceEdge, 0, "B",
                letterColors[1], st);
        faceButton(g, FACE_X - FACE_D, FACE_Y, FACE_R, s.btn[PadState.X], faceBase, faceEdge, 0, "X",
                letterColors[2], st);
        faceButton(g, FACE_X, FACE_Y - FACE_D, FACE_R, s.btn[PadState.Y], faceBase, faceEdge, 0, "Y",
                letterColors[3], st);

        if (vader) {
            // C and Z, to the lower right of the face buttons
            faceButton(g, 736, 424, 22, s.btn[PadState.C], faceBase, faceEdge, 0, "C", label, st);
            faceButton(g, 798, 392, 22, s.btn[PadState.Z], faceBase, faceEdge, 0, "Z", label, st);
        }

        // Sticks
        stick(g, LS_X, LS_Y, WELL_R, CAP_R, s.lx, s.ly, s.btn[PadState.L3], st, stickLook);
        stick(g, RS_X, RS_Y, WELL_R, CAP_R, s.rx, s.ry, s.btn[PadState.R3], st, stickLook);

        if (vader) {
            // Back buttons, shown in the gap between the grips
            for (int i = 0; i < 4; i++) {
                boolean on = s.btn[backBtn[i]];
                g.fill(back[i], on ? st.pressed : 0xFF19191C);
                g.stroke(back[i], on ? alpha(0xFFFFFFFF, 0.5f) : alpha(accent, 0.6f), 2.5f);
                g.text(backLabel[i], backX[i], 576, 18, on ? onColor(st.pressed) : label, true);
            }
        }
    }

    private void smallRound(Gfx g, VPath shape, VPath icon, boolean on, SkinStyle st) {
        g.fill(shape, on ? st.pressed : smallBase);
        g.stroke(shape, on ? alpha(0xFFFFFFFF, 0.5f) : (vader ? alpha(accent, 0.55f) : 0xFF45484F), 2.5f);
        g.stroke(icon, on ? onColor(st.pressed) : (vader ? 0xFFBFAE88 : 0xFF9EA2AA), 2.2f);
    }
}
