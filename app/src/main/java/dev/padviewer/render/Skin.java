package dev.padviewer.render;

/**
 * A controller design in a 1000 x 720 space. Two looks:
 *  - flat: solid-colour drawing of the traced controller,
 *  - photo: an imported photo (already cut out and aligned to this space) with only the
 *    live state (pressed buttons, stick tilt, triggers) drawn on top.
 * Geometry is built once; drawing a frame only fills cached paths.
 */
public abstract class Skin {
    public static final float W = 1000f, H = 720f;

    public abstract String id();

    /** Outline of the controller, used to cut imported photos out of their background. */
    public abstract VPath silhouette();

    /**
     * The reference photo this design was traced from: {width, height, scale, offsetX, offsetY}.
     * A photo of that size maps into skin space as x * scale + offsetX.
     */
    public abstract float[] photoRef();

    public float width() {
        return W;
    }

    public float height() {
        return H;
    }

    private final VPath plate = new VPath().roundRect(0, 0, W, H, 60);
    /** True while drawing over a photo: only live state is drawn. */
    protected boolean photo;

    public final void draw(Gfx g, PadState s, SkinStyle st) {
        photo = st.photoMode && st.photo != null;
        if (st.plate) g.fill(plate, 0xCC4A505B);
        if (photo) g.image(st.photo, 0, 0, W, H);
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

    /** Black or white, whichever reads better on top of {@code c}. */
    public static int onColor(int c) {
        float r = ((c >> 16) & 0xFF) / 255f, g = ((c >> 8) & 0xFF) / 255f, b = (c & 0xFF) / 255f;
        float lum = 0.2126f * r + 0.7152f * g + 0.0722f * b;
        return lum > 0.55f ? 0xFF15171C : 0xFFFFFFFF;
    }

    // ------------------------------------------------------------------ parts

    /** Static part of the flat drawing (skipped over a photo). */
    protected void base(Gfx g, VPath p, int color) {
        if (!photo) g.fill(p, color);
    }

    protected void baseCircle(Gfx g, float cx, float cy, float r, int color) {
        if (!photo) g.circle(cx, cy, r, color);
    }

    /** Trigger gauge above the controller, filled from the bottom by how far it is pulled. */
    protected void trigger(Gfx g, VPath shape, float l, float t, float r, float b, float value,
                           boolean digital, String label, SkinStyle st, int base, int labelColor) {
        float v = Math.max(0f, Math.min(1f, value));
        if (digital && v < 0.02f) v = 1f;
        g.fill(shape, base);
        float top = b - (b - t) * v;
        if (v > 0f) {
            g.save();
            g.clipRect(l - 2, top, r + 2, b + 2);
            g.fill(shape, st.analog);
            g.restore();
        }
        float cx = (l + r) / 2f;
        float labelY = t + (b - t) * 0.32f;
        g.text(label, cx, labelY, 28, v > 0f && top < labelY + 10 ? onColor(st.analog) : labelColor, true);
        if (st.triggerValues) {
            float valueY = t + (b - t) * 0.72f;
            g.text(PCT[Math.round(v * 100)], cx, valueY, 23,
                    v > 0f && top < valueY + 10 ? onColor(st.analog) : labelColor, false);
        }
    }

    /** Button of any shape: base colour, or the pressed colour while held. */
    protected void button(Gfx g, VPath shape, boolean pressed, int base, SkinStyle st) {
        if (pressed) g.fill(shape, st.pressed);
        else if (!photo) g.fill(shape, base);
    }

    protected void roundButton(Gfx g, float cx, float cy, float r, boolean pressed, int base, SkinStyle st) {
        if (pressed) g.circle(cx, cy, r, st.pressed);
        else if (!photo) g.circle(cx, cy, r, base);
    }

    /** Text on a button (only while pressed when over a photo, since the photo has its own). */
    protected void label(Gfx g, String text, float x, float y, float size, boolean pressed, int color, SkinStyle st) {
        if (pressed) g.text(text, x, y, size, onColor(st.pressed), true);
        else if (!photo) g.text(text, x, y, size, color, true);
    }

    public static final class StickLook {
        public int well, cap, top;
        public int ring = 0;
        public float ringWidth = 0f;

        public StickLook(int well, int cap, int top) {
            this.well = well;
            this.cap = cap;
            this.top = top;
        }
    }

    /**
     * Analog stick. (wx, wy) is the well, (cx, cy) the cap at rest (they differ when the
     * photo shows the stick in perspective).
     */
    protected void stick(Gfx g, float wx, float wy, float wellR, float cx, float cy, float capR, float travel,
                         float x, float y, boolean click, SkinStyle st, StickLook look) {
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
        float px = cx + x * travel, py = cy + y * travel;
        boolean tilted = mag > 0.03f;
        if (!photo) {
            if (look.ring != 0) g.ring(wx, wy, wellR + look.ringWidth / 2f, look.ring, look.ringWidth);
            g.circle(wx, wy, wellR, look.well);
            if (tilted) g.circle(px, py, capR + 6, st.analog);
            g.circle(px, py, capR, click ? st.pressed : look.cap);
            g.circle(px, py, capR * 0.76f, click ? st.pressed : look.top);
        } else {
            if (click) g.circle(px, py, capR, st.pressed);
            else if (tilted) g.circle(px, py, capR, alpha(st.analog, 0.45f));
            if (tilted) g.ring(px, py, capR, st.analog, 7f);
        }
    }

    // ------------------------------------------------------------------ glyphs

    public static final int GLYPH_TRIANGLE = 1, GLYPH_CIRCLE = 2, GLYPH_CROSS = 3, GLYPH_SQUARE = 4;
    private static final VPath TRI = new VPath(), SQ = new VPath(), CIR = new VPath(), CROSS = new VPath();

    static {
        TRI.poly(0f, -0.56f, 0.52f, 0.34f, -0.52f, 0.34f);
        SQ.rect(-0.40f, -0.40f, 0.40f, 0.40f);
        CIR.circle(0, 0, 0.46f);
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

    /** Round face button with a PlayStation glyph or a letter. */
    protected void faceButton(Gfx g, float cx, float cy, float r, boolean pressed, int base,
                              int glyph, String letter, int symbolColor, SkinStyle st) {
        if (!pressed && photo) return;
        g.circle(cx, cy, r, pressed ? st.pressed : base);
        int c = pressed ? onColor(st.pressed) : symbolColor;
        if (glyph != 0) glyph(g, glyph, cx, cy, r * 1.2f, c, r * 0.13f);
        else g.text(letter, cx, cy, r * 1.15f, c, true);
    }

    /** D-pad: four arms, each lit separately; optional arrow on each. */
    protected void dpad(Gfx g, VPath[] arms, VPath[] arrows, PadState s, int armColor, int arrowColor,
                        SkinStyle st) {
        boolean[] on = {s.btn[PadState.UP], s.btn[PadState.DOWN], s.btn[PadState.LEFT], s.btn[PadState.RIGHT]};
        for (int i = 0; i < 4; i++) {
            if (!on[i] && photo) continue;
            g.fill(arms[i], on[i] ? st.pressed : armColor);
            if (arrows != null) g.fill(arrows[i], on[i] ? onColor(st.pressed) : arrowColor);
        }
    }

    /** Touchpad fingers. */
    protected static void touches(Gfx g, PadState s, SkinStyle st, float l, float t, float r, float b) {
        for (int i = 0; i < 2; i++) {
            if (!s.touch[i]) continue;
            float x = l + s.touchX[i] * (r - l);
            float y = t + s.touchY[i] * (b - t);
            g.circle(x, y, 16, st.analog);
        }
    }

    /** Small arrow triangle centred on (cx, cy) pointing dir (0 up, 1 down, 2 left, 3 right). */
    protected static VPath arrow(float cx, float cy, int dir, float size) {
        float h = size * 0.5f, w = size * 0.6f;
        switch (dir) {
            case 0: return new VPath().poly(cx, cy - h, cx + w, cy + h * 0.6f, cx - w, cy + h * 0.6f);
            case 1: return new VPath().poly(cx, cy + h, cx - w, cy - h * 0.6f, cx + w, cy - h * 0.6f);
            case 2: return new VPath().poly(cx - h, cy, cx + h * 0.6f, cy - w, cx + h * 0.6f, cy + w);
            default: return new VPath().poly(cx + h, cy, cx - h * 0.6f, cy + w, cx - h * 0.6f, cy - w);
        }
    }

    /** Arrows for a D-pad centred at (cx, cy), each at distance d. */
    protected static VPath[] arrows(float cx, float cy, float d, float size) {
        return new VPath[]{arrow(cx, cy - d, 0, size), arrow(cx, cy + d, 1, size), arrow(cx - d, cy, 2, size),
                arrow(cx + d, cy, 3, size)};
    }

    /** Plus-shaped D-pad split into four arms. */
    protected static VPath[] crossArms(float cx, float cy, float reach, float half, float r) {
        VPath up = new VPath().roundRect(cx - half, cy - reach, cx + half, cy, r, r, 0, 0);
        VPath down = new VPath().roundRect(cx - half, cy, cx + half, cy + reach, 0, 0, r, r);
        VPath left = new VPath().roundRect(cx - reach, cy - half, cx, cy + half, r, 0, 0, r);
        VPath right = new VPath().roundRect(cx, cy - half, cx + reach, cy + half, 0, r, r, 0);
        return new VPath[]{up, down, left, right};
    }

    /** PlayStation-style D-pad: four separate arms pointing at the centre. */
    protected static VPath[] psArms(float cx, float cy, float reach, float half, float inner, float tip) {
        VPath[] out = new VPath[4];
        float r = half * 0.45f;
        for (int dir = 0; dir < 4; dir++) {
            float[] xy = {-half, -reach, half, -reach, half, -inner, 0, -tip, -half, -inner};
            float[] p = new float[xy.length];
            for (int i = 0; i < xy.length; i += 2) {
                float x = xy[i], y = xy[i + 1], rx, ry;
                switch (dir) {
                    case 1: rx = -x; ry = -y; break;
                    case 2: rx = y; ry = -x; break;
                    case 3: rx = -y; ry = x; break;
                    default: rx = x; ry = y;
                }
                p[i] = cx + rx;
                p[i + 1] = cy + ry;
            }
            float ux = p[2] - p[0], uy = p[3] - p[1];
            float ul = (float) Math.hypot(ux, uy);
            ux /= ul;
            uy /= ul;
            float ix = p[8] - p[0], iy = p[9] - p[1];
            float il = (float) Math.hypot(ix, iy);
            ix /= il;
            iy /= il;
            VPath v = new VPath();
            v.moveTo(p[0] + ix * r, p[1] + iy * r);
            v.quadTo(p[0], p[1], p[0] + ux * r, p[1] + uy * r);
            v.lineTo(p[2] - ux * r, p[3] - uy * r);
            v.quadTo(p[2], p[3], p[2] + ix * r, p[3] + iy * r);
            v.lineTo(p[4], p[5]);
            v.lineTo(p[6], p[7]);
            v.lineTo(p[8], p[9]);
            out[dir] = v.close();
        }
        return out;
    }
}
