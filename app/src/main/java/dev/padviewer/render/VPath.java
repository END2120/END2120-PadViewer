package dev.padviewer.render;

/**
 * Platform-neutral vector path. Built once (usually in a skin's constructor) and
 * converted to the backend's native path on first draw; the native object is kept
 * in {@link #nativeCache} so drawing a frame never allocates.
 */
public final class VPath {
    public static final byte MOVE = 0, LINE = 1, QUAD = 2, CUBIC = 3, CLOSE = 4;
    private static final float K = 0.5522848f; // cubic approximation of a quarter circle

    byte[] ops = new byte[16];
    int nOps;
    float[] pts = new float[64];
    int nPts;
    public boolean evenOdd;
    /** Backend-owned cache (android.graphics.Path, java.awt.geom.Path2D, ...). */
    public Object nativeCache;

    private float curX, curY, startX, startY;

    private void op(byte o) {
        if (nOps == ops.length) ops = java.util.Arrays.copyOf(ops, nOps * 2);
        ops[nOps++] = o;
        nativeCache = null;
    }

    private void pt(float x, float y) {
        if (nPts + 2 > pts.length) pts = java.util.Arrays.copyOf(pts, pts.length * 2);
        pts[nPts++] = x;
        pts[nPts++] = y;
    }

    public int opCount() { return nOps; }

    /** {left, top, right, bottom} of all points (control points included). */
    public float[] bounds() {
        float l = Float.MAX_VALUE, t = Float.MAX_VALUE, r = -Float.MAX_VALUE, b = -Float.MAX_VALUE;
        for (int i = 0; i + 1 < nPts; i += 2) {
            l = Math.min(l, pts[i]);
            r = Math.max(r, pts[i]);
            t = Math.min(t, pts[i + 1]);
            b = Math.max(b, pts[i + 1]);
        }
        return new float[]{l, t, r, b};
    }
    public byte opAt(int i) { return ops[i]; }
    public float[] points() { return pts; }

    public VPath moveTo(float x, float y) {
        op(MOVE); pt(x, y);
        curX = startX = x; curY = startY = y;
        return this;
    }

    public VPath lineTo(float x, float y) {
        op(LINE); pt(x, y);
        curX = x; curY = y;
        return this;
    }

    public VPath quadTo(float x1, float y1, float x, float y) {
        op(QUAD); pt(x1, y1); pt(x, y);
        curX = x; curY = y;
        return this;
    }

    public VPath cubicTo(float x1, float y1, float x2, float y2, float x, float y) {
        op(CUBIC); pt(x1, y1); pt(x2, y2); pt(x, y);
        curX = x; curY = y;
        return this;
    }

    public VPath close() {
        op(CLOSE);
        curX = startX; curY = startY;
        return this;
    }

    public VPath evenOdd() {
        evenOdd = true;
        return this;
    }

    /** Elliptical arc; angles in degrees, 0 = +x, clockwise on screen (y down). */
    public VPath arc(float cx, float cy, float rx, float ry, float startDeg, float sweepDeg, boolean connect) {
        int segs = Math.max(1, (int) Math.ceil(Math.abs(sweepDeg) / 90f));
        float step = (float) Math.toRadians(sweepDeg / segs);
        float a = (float) Math.toRadians(startDeg);
        float x0 = cx + rx * (float) Math.cos(a), y0 = cy + ry * (float) Math.sin(a);
        if (connect && nOps > 0) lineTo(x0, y0); else moveTo(x0, y0);
        float h = (float) (4.0 / 3.0 * Math.tan(step / 4));
        for (int i = 0; i < segs; i++) {
            float a1 = a + step;
            float c0 = (float) Math.cos(a), s0 = (float) Math.sin(a);
            float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            cubicTo(cx + rx * (c0 - h * s0), cy + ry * (s0 + h * c0),
                    cx + rx * (c1 + h * s1), cy + ry * (s1 - h * c1),
                    cx + rx * c1, cy + ry * s1);
            a = a1;
        }
        return this;
    }

    public VPath ellipse(float cx, float cy, float rx, float ry) {
        float kx = rx * K, ky = ry * K;
        moveTo(cx + rx, cy);
        cubicTo(cx + rx, cy + ky, cx + kx, cy + ry, cx, cy + ry);
        cubicTo(cx - kx, cy + ry, cx - rx, cy + ky, cx - rx, cy);
        cubicTo(cx - rx, cy - ky, cx - kx, cy - ry, cx, cy - ry);
        cubicTo(cx + kx, cy - ry, cx + rx, cy - ky, cx + rx, cy);
        return close();
    }

    public VPath circle(float cx, float cy, float r) {
        return ellipse(cx, cy, r, r);
    }

    public VPath rect(float l, float t, float r, float b) {
        return moveTo(l, t).lineTo(r, t).lineTo(r, b).lineTo(l, b).close();
    }

    public VPath roundRect(float l, float t, float r, float b, float rad) {
        return roundRect(l, t, r, b, rad, rad, rad, rad);
    }

    /** Rounded rectangle with individual corner radii: top-left, top-right, bottom-right, bottom-left. */
    public VPath roundRect(float l, float t, float r, float b, float tl, float tr, float br, float bl) {
        float w = r - l, h = b - t, m = Math.min(w, h) / 2f;
        tl = Math.min(tl, m); tr = Math.min(tr, m); br = Math.min(br, m); bl = Math.min(bl, m);
        moveTo(l + tl, t);
        lineTo(r - tr, t);
        if (tr > 0) cubicTo(r - tr + tr * K, t, r, t + tr - tr * K, r, t + tr);
        lineTo(r, b - br);
        if (br > 0) cubicTo(r, b - br + br * K, r - br + br * K, b, r - br, b);
        lineTo(l + bl, b);
        if (bl > 0) cubicTo(l + bl - bl * K, b, l, b - bl + bl * K, l, b - bl);
        lineTo(l, t + tl);
        if (tl > 0) cubicTo(l, t + tl - tl * K, l + tl - tl * K, t, l + tl, t);
        return close();
    }

    /** Closed polygon from x,y pairs. */
    public VPath poly(float... xy) {
        moveTo(xy[0], xy[1]);
        for (int i = 2; i + 1 < xy.length; i += 2) lineTo(xy[i], xy[i + 1]);
        return close();
    }

    /** Copy mirrored horizontally around x = axis. */
    public VPath mirrorX(float axis) {
        VPath p = new VPath();
        p.evenOdd = evenOdd;
        int pi = 0;
        for (int i = 0; i < nOps; i++) {
            byte o = ops[i];
            int n = o == MOVE || o == LINE ? 1 : o == QUAD ? 2 : o == CUBIC ? 3 : 0;
            p.op(o);
            for (int k = 0; k < n; k++) {
                p.pt(2 * axis - pts[pi], pts[pi + 1]);
                pi += 2;
            }
        }
        return p;
    }

    /** Copy moved by dx, dy. */
    public VPath offset(float dx, float dy) {
        VPath p = new VPath();
        p.evenOdd = evenOdd;
        p.ops = java.util.Arrays.copyOf(ops, Math.max(nOps, 1));
        p.nOps = nOps;
        p.pts = java.util.Arrays.copyOf(pts, Math.max(nPts, 2));
        p.nPts = nPts;
        for (int i = 0; i < nPts; i += 2) {
            p.pts[i] += dx;
            p.pts[i + 1] += dy;
        }
        return p;
    }

    /** Smooth closed curve through x,y pairs (Catmull-Rom converted to cubic Beziers). */
    public static VPath smoothClosed(float[] xy) {
        VPath p = new VPath();
        int n = xy.length / 2;
        p.moveTo(xy[0], xy[1]);
        for (int i = 0; i < n; i++) {
            int i0 = (i - 1 + n) % n, i2 = (i + 1) % n, i3 = (i + 2) % n;
            p.catmull(xy, i0, i, i2, i3);
        }
        return p.close();
    }

    /** Smooth open curve through x,y pairs. */
    public static VPath smoothOpen(float[] xy) {
        VPath p = new VPath();
        int n = xy.length / 2;
        p.moveTo(xy[0], xy[1]);
        for (int i = 0; i < n - 1; i++) {
            p.catmull(xy, Math.max(0, i - 1), i, i + 1, Math.min(n - 1, i + 2));
        }
        return p;
    }

    private void catmull(float[] xy, int i0, int i1, int i2, int i3) {
        float x0 = xy[2 * i0], y0 = xy[2 * i0 + 1], x1 = xy[2 * i1], y1 = xy[2 * i1 + 1];
        float x2 = xy[2 * i2], y2 = xy[2 * i2 + 1], x3 = xy[2 * i3], y3 = xy[2 * i3 + 1];
        cubicTo(x1 + (x2 - x0) / 6f, y1 + (y2 - y0) / 6f, x2 - (x3 - x1) / 6f, y2 - (y3 - y1) / 6f, x2, y2);
    }

    /** x,y pairs mirrored at x = axis (order reversed so the curve keeps its direction). */
    public static float[] mirror(float[] xy, float axis) {
        int n = xy.length / 2;
        float[] out = new float[xy.length];
        for (int i = 0; i < n; i++) {
            out[2 * i] = 2 * axis - xy[2 * (n - 1 - i)];
            out[2 * i + 1] = xy[2 * (n - 1 - i) + 1];
        }
        return out;
    }

    /** Open curve: left half (ending on the axis) followed by its mirror image. */
    public static float[] withMirror(float[] leftHalf, float axis) {
        float[] m = mirror(leftHalf, axis);
        float[] out = new float[leftHalf.length + m.length - 2];
        System.arraycopy(leftHalf, 0, out, 0, leftHalf.length);
        System.arraycopy(m, 2, out, leftHalf.length, m.length - 2);
        return out;
    }
}
