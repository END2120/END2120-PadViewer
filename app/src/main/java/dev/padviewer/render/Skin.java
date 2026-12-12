package dev.padviewer.render;

/**
 * A controller design. Geometry lives in a 1000-unit-wide space and is built once;
 * {@link #draw} only fills cached paths, so it is cheap enough for every frame at 120 Hz.
 */
public abstract class Skin {
    public abstract String id();

    public float width() {
        return 1000f;
    }

    public float height() {
        return 680f;
    }

    private final VPath plate = new VPath();
    private boolean plateBuilt;

    public final void draw(Gfx g, PadState s, SkinStyle st) {
        if (st.plate) {
            if (!plateBuilt) {
                plate.roundRect(0, 0, width(), height(), 60);
                plateBuilt = true;
            }
            g.fill(plate, 0xB80E0F13);
        }
        drawSkin(g, s, st);
    }

    protected abstract void drawSkin(Gfx g, PadState s, SkinStyle st);

    // ------------------------------------------------------------------ colour helpers

    static final String[] PCT = new String[101];

    static {
        for (int i = 0; i <= 100; i++) PCT[i] = i + "%";
    }

    public static int alpha(int c, float a) {
        int na = Math.round(((c >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
        return (na << 24) | (c & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
                | (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
    }

    /** Black or white, whichever reads better on top of {@code c}. */
    public static int onColor(int c) {
        float r = ((c >> 16) & 0xFF) / 255f, g = ((c >> 8) & 0xFF) / 255f, b = (c & 0xFF) / 255f;
        float lum = 0.2126f * r + 0.7152f * g + 0.0722f * b;
        return lum > 0.55f ? 0xFF15171C : 0xFFFFFFFF;
    }

    // ------------------------------------------------------------------ shared parts

    protected static void glow(Gfx g, float cx, float cy, float r, int color) {
        g.circle(cx, cy, r + 16, alpha(color, 0.10f));
        g.circle(cx, cy, r + 9, alpha(color, 0.18f));
        g.circle(cx, cy, r + 4, alpha(color, 0.30f));
    }

    /** Trigger gauge filling from the bottom. */
    protected static void trigger(Gfx g, VPath shape, float l, float t, float r, float b, float value,
                                  boolean digital, String label, SkinStyle st, int base, int edge, int labelColor) {
        float v = Math.max(0f, Math.min(1f, value));
        if (digital && v < 0.02f) v = 1f;
        g.fill(shape, base);
        if (v > 0f) {
            g.save();
            g.clipRect(l - 2, b - (b - t) * v, r + 2, b + 2);
            g.fill(shape, st.analog);
            g.restore();
        }
        g.stroke(shape, digital ? st.pressed : edge, digital ? 6f : 3f);
        float cx = (l + r) / 2f;
        float labelY = t + 30;
        boolean labelCovered = v > 0f && b - (b - t) * v < labelY + 10;
        g.text(label, cx, labelY, 28, labelCovered ? onColor(st.analog) : labelColor, true);
        if (st.triggerValues) {
            float valueY = b - 24;
            boolean valueCovered = v > 0f && b - (b - t) * v < valueY + 10;
            g.text(PCT[Math.round(v * 100)], cx, valueY, 24, valueCovered ? onColor(st.analog) : labelColor, false);
        }
    }

    /** Bumper or other flat button with a centred label. */
    protected static void flatButton(Gfx g, VPath shape, boolean pressed, int base, int edge, String label,
                                     float lx, float ly, float size, int labelColor, SkinStyle st) {
        g.fill(shape, pressed ? st.pressed : base);
        g.stroke(shape, pressed ? alpha(0xFFFFFFFF, 0.5f) : edge, 3f);
        if (label != null) g.text(label, lx, ly, size, pressed ? onColor(st.pressed) : labelColor, true);
    }

    public static final class StickLook {
        public int well = 0xFF14161B, wellRing = 0xFF2C3038, cap = 0xFF2A2D34, capInner = 0xFF1E2026,
                capEdge = 0xFF3A3E47, accentRing = 0;
    }

    /** Analog stick: a well with a cap that moves with the stick. */
    protected static void stick(Gfx g, float cx, float cy, float wellR, float capR, float x, float y,
                                boolean click, SkinStyle st, StickLook look) {
        float mag = (float) Math.hypot(x, y);
        if (mag > 1f) {
            x /= mag;
            y /= mag;
            mag = 1f;
        }
        float dz = st.deadzone;
        if (mag <= dz) {
            x = y = 0f;
            mag = 0f;
        } else if (dz > 0f) {
            float k = (mag - dz) / (1f - dz) / mag;
            x *= k;
            y *= k;
            mag = (mag - dz) / (1f - dz);
        }
        g.circle(cx, cy, wellR, look.well);
        g.ring(cx, cy, wellR - 2, look.wellRing, 4f);
        if (look.accentRing != 0) g.ring(cx, cy, wellR + 5, look.accentRing, 6f);
        // Faint guide of the full travel, so small tilts are easy to read.
        float travel = wellR - capR * 0.55f;
        g.ring(cx, cy, travel, alpha(st.analog, 0.10f + 0.25f * mag), 2f);
        float px = cx + x * travel, py = cy + y * travel;
        if (mag > 0.02f) {
            g.line(cx, cy, px, py, alpha(st.analog, 0.35f + 0.5f * mag), 6f);
            g.circle(px, py, capR + 10, alpha(st.analog, 0.18f + 0.22f * mag));
        }
        if (click) glow(g, px, py, capR, st.pressed);
        g.circle(px, py, capR, click ? st.pressed : look.cap);
        g.circle(px, py, capR * 0.74f, click ? mix(st.pressed, 0xFF000000, 0.15f) : look.capInner);
        g.ring(px, py, capR * 0.74f, click ? alpha(0xFFFFFFFF, 0.35f) : look.capEdge, 2.5f);
        g.ring(px, py, capR - 2, mag > 0.02f ? alpha(st.analog, 0.45f + 0.55f * mag) : look.capEdge,
                mag > 0.02f ? 5f : 3f);
    }

    // ------------------------------------------------------------------ glyphs

    public static final int GLYPH_TRIANGLE = 1, GLYPH_CIRCLE = 2, GLYPH_CROSS = 3, GLYPH_SQUARE = 4;
    private static final VPath TRI = new VPath(), SQ = new VPath(), CIR = new VPath(), CROSS = new VPath();

    static {
        float s = (float) Math.sqrt(3) / 2f;
        TRI.poly(0f, -0.62f, 0.62f * s * 1.08f, 0.31f, -0.62f * s * 1.08f, 0.31f);
        SQ.rect(-0.42f, -0.42f, 0.42f, 0.42f);
        CIR.circle(0, 0, 0.47f);
        CROSS.moveTo(-0.42f, -0.42f).lineTo(0.42f, 0.42f).moveTo(0.42f, -0.42f).lineTo(-0.42f, 0.42f);
    }

    protected static void glyph(Gfx g, int glyph, float cx, float cy, float size, int color, float width) {
        VPath p = glyph == GLYPH_TRIANGLE ? TRI : glyph == GLYPH_SQUARE ? SQ : glyph == GLYPH_CIRCLE ? CIR : CROSS;
        g.save();
        g.translate(cx, cy);
        g.scale(size, size);
        g.stroke(p, color, width / size);
        g.restore();
    }

    /** Round face button with either a PlayStation glyph or a letter. */
    protected static void faceButton(Gfx g, float cx, float cy, float r, boolean pressed, int base, int edge,
                                     int glyph, String letter, int symbolColor, SkinStyle st) {
        if (pressed) glow(g, cx, cy, r, st.pressed);
        g.circle(cx, cy, r, pressed ? st.pressed : base);
        g.ring(cx, cy, r - 1.5f, pressed ? alpha(0xFFFFFFFF, 0.55f) : edge, 3f);
        int c = pressed ? onColor(st.pressed) : symbolColor;
        if (glyph != 0) glyph(g, glyph, cx, cy, r * 1.25f, c, r * 0.16f);
        else g.text(letter, cx, cy, r * 1.15f, c, true);
    }

    /** D-pad: four arm shapes, each lit separately. */
    protected static void dpad(Gfx g, VPath plate, VPath[] arms, VPath[] arrows, PadState s, int plateColor,
                               int armColor, int edge, int arrowColor, SkinStyle st) {
        if (plate != null) g.fill(plate, plateColor);
        boolean[] on = {s.btn[PadState.UP], s.btn[PadState.DOWN], s.btn[PadState.LEFT], s.btn[PadState.RIGHT]};
        for (int i = 0; i < 4; i++) {
            g.fill(arms[i], on[i] ? st.pressed : armColor);
            g.stroke(arms[i], on[i] ? alpha(0xFFFFFFFF, 0.5f) : edge, 3f);
            if (arrows != null) g.fill(arrows[i], on[i] ? onColor(st.pressed) : arrowColor);
        }
    }

    /** Small arrow triangle pointing out from (cx, cy) in direction dir (0 up, 1 down, 2 left, 3 right). */
    protected static VPath arrow(float cx, float cy, int dir, float size) {
        float h = size * 0.5f, w = size * 0.62f;
        switch (dir) {
            case 0: return new VPath().poly(cx, cy - h, cx + w, cy + h * 0.6f, cx - w, cy + h * 0.6f);
            case 1: return new VPath().poly(cx, cy + h, cx - w, cy - h * 0.6f, cx + w, cy - h * 0.6f);
            case 2: return new VPath().poly(cx - h, cy, cx + h * 0.6f, cy - w, cx + h * 0.6f, cy + w);
            default: return new VPath().poly(cx + h, cy, cx - h * 0.6f, cy + w, cx - h * 0.6f, cy - w);
        }
    }

    /** Cross-shaped D-pad (Xbox style): plate + four arms. */
    protected static VPath[] crossArms(float cx, float cy, float arm, float half, float gapToCenter) {
        float r = 10f;
        VPath up = new VPath().roundRect(cx - half, cy - arm, cx + half, cy - gapToCenter, r, r, 2, 2);
        VPath down = new VPath().roundRect(cx - half, cy + gapToCenter, cx + half, cy + arm, 2, 2, r, r);
        VPath left = new VPath().roundRect(cx - arm, cy - half, cx - gapToCenter, cy + half, r, 2, 2, r);
        VPath right = new VPath().roundRect(cx + gapToCenter, cy - half, cx + arm, cy + half, 2, r, r, 2);
        return new VPath[]{up, down, left, right};
    }
}
