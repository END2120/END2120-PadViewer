package dev.padviewer.render;

/**
 * The few drawing calls the skins need. Implemented on android.graphics.Canvas for
 * the app, and on java.awt.Graphics2D for rendering previews off-device.
 */
public interface Gfx {
    void save();

    void restore();

    void translate(float dx, float dy);

    void scale(float sx, float sy);

    /** Rotate around (px, py), degrees clockwise. */
    void rotate(float degrees, float px, float py);

    void clipRect(float l, float t, float r, float b);

    void clipPath(VPath p);

    void fill(VPath p, int argb);

    void fill(VPath p, Grad g);

    void stroke(VPath p, int argb, float width);

    void circle(float cx, float cy, float r, int argb);

    void ring(float cx, float cy, float r, int argb, float width);

    void line(float x0, float y0, float x1, float y1, int argb, float width);

    /** Draw a bitmap (backend-specific object) stretched into the rectangle. */
    void image(Object image, float l, float t, float r, float b);

    /** Text centred on (cx, cy). */
    void text(String s, float cx, float cy, float size, int argb, boolean bold);
}
