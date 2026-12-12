package dev.padviewer.render;

/** Linear or radial gradient, in the skin's coordinate space. */
public final class Grad {
    public final boolean radial;
    public final float x0, y0, x1, y1, r;
    public final int[] colors;
    public final float[] stops;
    /** Backend-owned cache (android.graphics.Shader, java.awt.Paint, ...). */
    public Object nativeCache;

    private Grad(boolean radial, float x0, float y0, float x1, float y1, float r, int[] colors, float[] stops) {
        this.radial = radial;
        this.x0 = x0;
        this.y0 = y0;
        this.x1 = x1;
        this.y1 = y1;
        this.r = r;
        this.colors = colors;
        this.stops = stops;
    }

    public static Grad linear(float x0, float y0, float x1, float y1, int[] colors, float[] stops) {
        return new Grad(false, x0, y0, x1, y1, 0, colors, stops);
    }

    public static Grad linear(float x0, float y0, float x1, float y1, int c0, int c1) {
        return linear(x0, y0, x1, y1, new int[]{c0, c1}, new float[]{0f, 1f});
    }

    public static Grad radial(float cx, float cy, float r, int[] colors, float[] stops) {
        return new Grad(true, cx, cy, cx, cy, r, colors, stops);
    }

    public static Grad radial(float cx, float cy, float r, int c0, int c1) {
        return radial(cx, cy, r, new int[]{c0, c1}, new float[]{0f, 1f});
    }
}
