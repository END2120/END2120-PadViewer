import dev.padviewer.render.Gfx;
import dev.padviewer.render.Grad;
import dev.padviewer.render.VPath;

import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.util.ArrayDeque;

/** java.awt backend, used only to render design previews off-device. */
public final class AwtGfx implements Gfx {
    private final Graphics2D g;
    private final ArrayDeque<Object[]> stack = new ArrayDeque<>();

    public AwtGfx(Graphics2D g) {
        this.g = g;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static Path2D.Float path(VPath p) {
        if (p.nativeCache instanceof Path2D.Float) return (Path2D.Float) p.nativeCache;
        Path2D.Float out = new Path2D.Float(p.evenOdd ? Path2D.WIND_EVEN_ODD : Path2D.WIND_NON_ZERO);
        float[] pts = p.points();
        int k = 0;
        for (int i = 0; i < p.opCount(); i++) {
            switch (p.opAt(i)) {
                case VPath.MOVE: out.moveTo(pts[k], pts[k + 1]); k += 2; break;
                case VPath.LINE: out.lineTo(pts[k], pts[k + 1]); k += 2; break;
                case VPath.QUAD: out.quadTo(pts[k], pts[k + 1], pts[k + 2], pts[k + 3]); k += 4; break;
                case VPath.CUBIC:
                    out.curveTo(pts[k], pts[k + 1], pts[k + 2], pts[k + 3], pts[k + 4], pts[k + 5]);
                    k += 6;
                    break;
                default: out.closePath();
            }
        }
        p.nativeCache = out;
        return out;
    }

    private static Color c(int argb) {
        return new Color(argb, true);
    }

    @Override public void save() {
        stack.push(new Object[]{g.getTransform(), g.getClip()});
    }

    @Override public void restore() {
        Object[] s = stack.pop();
        g.setTransform((AffineTransform) s[0]);
        g.setClip((Shape) s[1]);
    }

    @Override public void translate(float dx, float dy) { g.translate(dx, dy); }

    @Override public void scale(float sx, float sy) { g.scale(sx, sy); }

    @Override public void rotate(float degrees, float px, float py) { g.rotate(Math.toRadians(degrees), px, py); }

    @Override public void clipRect(float l, float t, float r, float b) {
        g.clip(new java.awt.geom.Rectangle2D.Float(l, t, r - l, b - t));
    }

    @Override public void clipPath(VPath p) { g.clip(path(p)); }

    @Override public void fill(VPath p, int argb) {
        g.setPaint(c(argb));
        g.fill(path(p));
    }

    @Override public void fill(VPath p, Grad gr) {
        if (!(gr.nativeCache instanceof Paint)) {
            Color[] cs = new Color[gr.colors.length];
            for (int i = 0; i < cs.length; i++) cs[i] = c(gr.colors[i]);
            gr.nativeCache = gr.radial
                    ? new RadialGradientPaint(gr.x0, gr.y0, gr.r, gr.stops, cs)
                    : new LinearGradientPaint(gr.x0, gr.y0, gr.x1, gr.y1, gr.stops, cs);
        }
        g.setPaint((Paint) gr.nativeCache);
        g.fill(path(p));
    }

    @Override public void stroke(VPath p, int argb, float width) {
        g.setPaint(c(argb));
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path(p));
    }

    @Override public void circle(float cx, float cy, float r, int argb) {
        g.setPaint(c(argb));
        g.fill(new java.awt.geom.Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
    }

    @Override public void ring(float cx, float cy, float r, int argb, float width) {
        g.setPaint(c(argb));
        g.setStroke(new BasicStroke(width));
        g.draw(new java.awt.geom.Ellipse2D.Float(cx - r, cy - r, 2 * r, 2 * r));
    }

    @Override public void line(float x0, float y0, float x1, float y1, int argb, float width) {
        g.setPaint(c(argb));
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Float(x0, y0, x1, y1));
    }

    @Override public void image(Object image, float l, float t, float r, float b) {
        java.awt.image.BufferedImage im = (java.awt.image.BufferedImage) image;
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(im, Math.round(l), Math.round(t), Math.round(r - l), Math.round(b - t), null);
    }

    @Override public void text(String s, float cx, float cy, float size, int argb, boolean bold) {
        Font f = new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
        g.setFont(f);
        g.setPaint(c(argb));
        FontMetrics fm = g.getFontMetrics();
        float w = fm.stringWidth(s);
        float base = cy + (fm.getAscent() - fm.getDescent()) / 2f;
        g.drawString(s, cx - w / 2f, base);
    }
}
