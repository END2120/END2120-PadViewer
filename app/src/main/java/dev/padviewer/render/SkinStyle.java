package dev.padviewer.render;

/** User-adjustable look, shared by every skin. */
public final class SkinStyle {
    /** Fill for pressed buttons. */
    public int pressed = 0xFF2FC4FF;
    /** Fill for analog triggers and the stick tilt indicator. */
    public int analog = 0xFF2FC4FF;
    /** Show trigger percentage under each trigger gauge. */
    public boolean triggerValues = true;
    /** Draw a translucent plate behind the controller. */
    public boolean plate = false;
    /** Stick dead zone for display, 0..0.5. */
    public float deadzone = 0f;
    /** Draw on top of an imported photo instead of the flat design. */
    public boolean photoMode = false;
    /** The cut-out photo for the current design, already in skin space (backend bitmap), or null. */
    public Object photo;
    /** Colours along the Vader's LED strip, left to right (ARGB), or null when not synced. */
    public int[] led;

    public void copyFrom(SkinStyle o) {
        pressed = o.pressed;
        analog = o.analog;
        triggerValues = o.triggerValues;
        plate = o.plate;
        deadzone = o.deadzone;
        photoMode = o.photoMode;
        photo = o.photo;
        led = o.led;
    }
}
