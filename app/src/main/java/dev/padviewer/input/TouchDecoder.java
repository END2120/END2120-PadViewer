package dev.padviewer.input;

import dev.padviewer.render.PadState;

/** The touchpad node of a PlayStation controller: click plus up to two fingers. */
public final class TouchDecoder {
    public final EvDevice device;
    private final PadState state;
    private final boolean multiTouch;
    private final float minX, spanX, minY, spanY;
    private int slot;
    private final int[] tracking = {-1, -1};
    private final float[] x = new float[2], y = new float[2];
    private boolean touching, click;

    public TouchDecoder(EvDevice device, PadState state) {
        this.device = device;
        this.state = state;
        multiTouch = device.abs.containsKey(EvDevice.ABS_MT_POSITION_X);
        EvDevice.Abs ax = device.abs.get(multiTouch ? EvDevice.ABS_MT_POSITION_X : EvDevice.ABS_X);
        EvDevice.Abs ay = device.abs.get(multiTouch ? EvDevice.ABS_MT_POSITION_Y : EvDevice.ABS_Y);
        minX = ax != null ? ax.min : 0;
        spanX = ax != null && ax.max > ax.min ? ax.max - ax.min : 1;
        minY = ay != null ? ay.min : 0;
        spanY = ay != null && ay.max > ay.min ? ay.max - ay.min : 1;
    }

    public void apply(int[] data, int off, int len) {
        for (int i = off; i + 2 < off + len; i += 3) {
            int type = data[i], code = data[i + 1], value = data[i + 2];
            if (type == EvDevice.EV_KEY) {
                if (code == EvDevice.BTN_LEFT || code == 0x110) click = value != 0;
                else if (code == EvDevice.BTN_TOUCH) touching = value != 0;
            } else if (type == EvDevice.EV_ABS) {
                if (multiTouch) {
                    if (code == EvDevice.ABS_MT_SLOT) slot = value;
                    else if (slot >= 0 && slot < 2) {
                        if (code == EvDevice.ABS_MT_TRACKING_ID) tracking[slot] = value;
                        else if (code == EvDevice.ABS_MT_POSITION_X) x[slot] = (value - minX) / spanX;
                        else if (code == EvDevice.ABS_MT_POSITION_Y) y[slot] = (value - minY) / spanY;
                    }
                } else {
                    if (code == EvDevice.ABS_X) x[0] = (value - minX) / spanX;
                    else if (code == EvDevice.ABS_Y) y[0] = (value - minY) / spanY;
                }
            }
        }
        publish();
    }

    private void publish() {
        state.btn[PadState.TOUCH_CLICK] = click;
        for (int i = 0; i < 2; i++) {
            boolean on = multiTouch ? tracking[i] >= 0 : (i == 0 && touching);
            state.touch[i] = on;
            state.touchX[i] = Math.max(0f, Math.min(1f, x[i]));
            state.touchY[i] = Math.max(0f, Math.min(1f, y[i]));
        }
    }
}
