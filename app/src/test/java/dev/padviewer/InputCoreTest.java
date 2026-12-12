package dev.padviewer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import dev.padviewer.input.EvDevice;
import dev.padviewer.input.HubInfo;
import dev.padviewer.input.KeyLayout;
import dev.padviewer.input.PadDecoder;
import dev.padviewer.input.Roles;
import dev.padviewer.input.TouchDecoder;
import dev.padviewer.render.PadState;

import java.util.List;
import java.util.Map;

import org.junit.Test;

/** Parsing and mapping against captured getevent / dumpsys / .kl text. */
public class InputCoreTest {

    static final String GETEVENT =
            "add device 1: /dev/input/event14\n" +
            "  bus:      0005\n" +
            "  vendor    054c\n" +
            "  product   0ce6\n" +
            "  version   8100\n" +
            "  name:     \"DualSense Wireless Controller\"\n" +
            "  location: \"a0:b1:c2:d3:e4:f5\"\n" +
            "  id:       \"11:22:33:44:55:66\"\n" +
            "  version:  1.0.1\n" +
            "  events:\n" +
            "    KEY (0001): 0130  0131  0133  0134* 0136  0137  0138  0139 \n" +
            "                013a  013b  013c  013d  013e \n" +
            "    ABS (0003): 0000  : value 128, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                0001  : value 128, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                0002  : value 0, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                0003  : value 128, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                0004  : value 128, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                0005  : value 0, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                0010  : value 0, min -1, max 1, fuzz 0, flat 0, resolution 0\n" +
            "                0011  : value 0, min -1, max 1, fuzz 0, flat 0, resolution 0\n" +
            "    FF  (0015): 0050  0051  0058  0059  005a  0060 \n" +
            "  input props:\n" +
            "    <none>\n" +
            "add device 2: /dev/input/event15\n" +
            "  bus:      0005\n" +
            "  vendor    054c\n" +
            "  product   0ce6\n" +
            "  version   8100\n" +
            "  name:     \"DualSense Wireless Controller Touchpad\"\n" +
            "  events:\n" +
            "    KEY (0001): 0110  0145  014a  014d \n" +
            "    ABS (0003): 0000  : value 0, min 0, max 1919, fuzz 0, flat 0, resolution 0\n" +
            "                0001  : value 0, min 0, max 1079, fuzz 0, flat 0, resolution 0\n" +
            "                002f  : value 0, min 0, max 1, fuzz 0, flat 0, resolution 0\n" +
            "                0035  : value 0, min 0, max 1919, fuzz 0, flat 0, resolution 0\n" +
            "                0036  : value 0, min 0, max 1079, fuzz 0, flat 0, resolution 0\n" +
            "                0039  : value 0, min 0, max 65535, fuzz 0, flat 0, resolution 0\n" +
            "  input props:\n" +
            "    INPUT_PROP_POINTER\n" +
            "    INPUT_PROP_BUTTONPAD\n" +
            "add device 3: /dev/input/event2\n" +
            "  bus:      0000\n" +
            "  vendor    0000\n" +
            "  product   0000\n" +
            "  version   0000\n" +
            "  name:     \"sec_touchscreen\"\n" +
            "  events:\n" +
            "    KEY (0001): 0145  014a \n" +
            "    ABS (0003): 002f  : value 0, min 0, max 9, fuzz 0, flat 0, resolution 0\n" +
            "                0035  : value 0, min 0, max 4095, fuzz 0, flat 0, resolution 0\n" +
            "  input props:\n" +
            "    INPUT_PROP_DIRECT\n" +
            "add device 4: /dev/input/event16\n" +
            "  bus:      0003\n" +
            "  vendor    37d7\n" +
            "  product   2401\n" +
            "  version   0001\n" +
            "  name:     \"Flydigi Vader 5 Pro (Flydroid)\"\n" +
            "  events:\n" +
            "    KEY (0001): 0130  0131  0132  0133  0134  0135  0136  0137 \n" +
            "                013a  013b  013c  013d  013e  02c0  02c1  02c2 \n" +
            "                02c3  02c4  02c5  02c6 \n" +
            "    ABS (0003): 0000  : value 0, min -32767, max 32767, fuzz 0, flat 0, resolution 0\n" +
            "                0001  : value 0, min -32767, max 32767, fuzz 0, flat 0, resolution 0\n" +
            "                0003  : value 0, min -32767, max 32767, fuzz 0, flat 0, resolution 0\n" +
            "                0004  : value 0, min -32767, max 32767, fuzz 0, flat 0, resolution 0\n" +
            "                0009  : value 0, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                000a  : value 0, min 0, max 255, fuzz 0, flat 0, resolution 0\n" +
            "                0010  : value 0, min -1, max 1, fuzz 0, flat 0, resolution 0\n" +
            "                0011  : value 0, min -1, max 1, fuzz 0, flat 0, resolution 0\n" +
            "  input props:\n" +
            "    <none>\n";

    static final String DS_KL =
            "# Sony DualSense\n" +
            "key 0x134    BUTTON_X\n" +
            "key 0x130    BUTTON_A\n" +
            "key 0x131    BUTTON_B\n" +
            "key 0x133    BUTTON_Y\n" +
            "key 0x136    BUTTON_L1\n" +
            "key 0x137    BUTTON_R1\n" +
            "key 0x138    BUTTON_L2\n" +
            "key 0x139    BUTTON_R2\n" +
            "axis 0x02   LTRIGGER\n" +
            "axis 0x05   RTRIGGER\n" +
            "axis 0x00    X\n" +
            "axis 0x01    Y\n" +
            "axis 0x03    Z\n" +
            "axis 0x04    RZ\n" +
            "key 0x13d    BUTTON_THUMBL\n" +
            "key 0x13e    BUTTON_THUMBR\n" +
            "axis 0x10    HAT_X\n" +
            "axis 0x11    HAT_Y\n" +
            "key 0x13a    BUTTON_SELECT\n" +
            "key 0x13b    BUTTON_START\n" +
            "key 0x13c    BUTTON_MODE\n" +
            "led 0x00 CONTROLLER_1\n";

    static final String XBOX360_KL =
            "key 304   BUTTON_A\n" +
            "key 305   BUTTON_B\n" +
            "key 307   BUTTON_X\n" +
            "key 308   BUTTON_Y\n" +
            "key 310   BUTTON_L1\n" +
            "key 311   BUTTON_R1\n" +
            "key 314   BACK\n" +
            "key 315   BUTTON_START\n" +
            "key 316   HOME\n" +
            "key 317   BUTTON_THUMBL\n" +
            "key 318   BUTTON_THUMBR\n" +
            "axis 0x00 X flat 4096\n" +
            "axis 0x01 Y flat 4096\n" +
            "axis 0x03 Z flat 4096\n" +
            "axis 0x04 RZ flat 4096\n" +
            "axis 0x02 LTRIGGER\n" +
            "axis 0x05 RTRIGGER\n" +
            "axis 0x10 HAT_X\n" +
            "axis 0x11 HAT_Y\n";

    static final String DUMPSYS =
            "INPUT MANAGER (dumpsys input)\n" +
            "\n" +
            "Event Hub State:\n" +
            "  BuiltInKeyboardId: -2\n" +
            "  Devices:\n" +
            "    -1: Virtual\n" +
            "      Classes: KEYBOARD | ALPHAKEY | VIRTUAL\n" +
            "      Path: <virtual>\n" +
            "    7: DualSense Wireless Controller\n" +
            "      Classes: KEYBOARD | GAMEPAD | JOYSTICK | EXTERNAL | LIGHT | BATTERY\n" +
            "      Path: /dev/input/event14\n" +
            "      Enabled: true\n" +
            "      Identifier: bus=0x0005, vendor=0x054c, product=0x0ce6, version=0x8100\n" +
            "      KeyLayoutFile: /system/usr/keylayout/Vendor_054c_Product_0ce6.kl\n" +
            "      KeyCharacterMapFile: /system/usr/keychars/Generic.kcm\n" +
            "Input Reader State (Nums of device: 9):\n" +
            "  Device 7: DualSense Wireless Controller\n" +
            "    Path: /dev/input/event99\n";

    static int[] ev(int... triples) {
        return triples;
    }

    @Test
    public void parsesGetevent() {
        List<EvDevice> devs = EvDevice.parse(GETEVENT);
        assertEquals(4, devs.size());
        EvDevice ds = devs.get(0);
        assertEquals("/dev/input/event14", ds.path);
        assertEquals("DualSense Wireless Controller", ds.name);
        assertEquals(0x054c, ds.vendor);
        assertEquals(0x0ce6, ds.product);
        assertEquals(13, ds.keys.size());
        assertTrue(ds.pressed.contains(0x134));
        assertEquals(8, ds.abs.size());
        assertEquals(255, ds.abs.get(2).max);
        assertEquals(-1, ds.abs.get(0x10).min);
        assertTrue(ds.isGamepad());
        assertFalse(ds.isTouchpad());
        assertTrue(devs.get(1).isTouchpad());
        assertFalse(devs.get(1).isGamepad());
        assertFalse(devs.get(2).isGamepad());
        assertFalse(devs.get(2).isTouchpad());
        assertTrue(devs.get(3).isGamepad());
        assertTrue(devs.get(3).keys.contains(0x2c5));
    }

    @Test
    public void parsesDumpsys() {
        Map<String, HubInfo> hub = HubInfo.parse(DUMPSYS);
        HubInfo h = hub.get("/dev/input/event14");
        assertEquals("/system/usr/keylayout/Vendor_054c_Product_0ce6.kl", h.keyLayoutFile);
        assertTrue(h.classes.contains("GAMEPAD"));
        assertFalse(hub.containsKey("/dev/input/event99"));
    }

    @Test
    public void dualSenseMapping() {
        EvDevice ds = EvDevice.parse(GETEVENT).get(0);
        PadState s = new PadState();
        PadDecoder d = new PadDecoder(ds, KeyLayout.parse(DS_KL, "ds"), s);
        // square was held when getevent ran
        assertTrue(s.btn[PadState.X]);
        assertTrue(d.hasAnalogTriggers());
        // cross down, triangle down, square up
        d.apply(ev(1, 0x130, 1, 1, 0x133, 1, 1, 0x134, 0), 0, 9);
        assertTrue(s.btn[PadState.A]);
        assertTrue(s.btn[PadState.Y]);
        assertFalse(s.btn[PadState.X]);
        // left stick full left/up, right stick (raw RX/RY) right, L2 half, hat up-right
        d.apply(ev(3, 0, 0, 3, 1, 0, 3, 3, 255, 3, 4, 128, 3, 2, 128, 3, 0x10, 1, 3, 0x11, -1), 0, 21);
        assertEquals(-1f, s.lx, 0.01f);
        assertEquals(-1f, s.ly, 0.01f);
        assertEquals(1f, s.rx, 0.01f);
        assertEquals(0f, s.ry, 0.01f);
        assertEquals(0.5f, s.lt, 0.01f);
        assertEquals(0f, s.rt, 0.01f);
        assertTrue(s.btn[PadState.UP]);
        assertTrue(s.btn[PadState.RIGHT]);
        assertFalse(s.btn[PadState.DOWN]);
        d.apply(ev(3, 0x10, 0, 3, 0x11, 0), 0, 6);
        assertFalse(s.btn[PadState.UP]);
    }

    @Test
    public void xboxOnGenericLayoutUsesRxRyForRightStick() {
        // A controller with no specific .kl: RX/RY are the right stick and Z/RZ the triggers.
        EvDevice x = new EvDevice();
        x.keys.add(0x130);
        x.keys.add(0x131);
        int[] codes = {0, 1, 2, 3, 4, 5};
        int[][] ranges = {{-32768, 32767}, {-32768, 32767}, {0, 1023}, {-32768, 32767}, {-32768, 32767}, {0, 1023}};
        for (int i = 0; i < codes.length; i++) {
            EvDevice.Abs a = new EvDevice.Abs();
            a.min = ranges[i][0];
            a.max = ranges[i][1];
            a.value = codes[i] == 2 || codes[i] == 5 ? 0 : 0;
            x.abs.put(codes[i], a);
        }
        PadState s = new PadState();
        PadDecoder d = new PadDecoder(x, KeyLayout.generic(), s);
        d.apply(ev(3, 3, 32767, 3, 2, 1023, 3, 5, 0), 0, 9);
        assertEquals(1f, s.rx, 0.01f);
        assertEquals(1f, s.lt, 0.01f);
        assertEquals(0f, s.rt, 0.01f);
    }

    @Test
    public void xbox360Layout() {
        EvDevice x = new EvDevice();
        for (int k : new int[]{304, 305, 307, 308, 310, 311, 314, 315, 316, 317, 318}) x.keys.add(k);
        int[][] abs = {{0, -32768, 32767}, {1, -32768, 32767}, {2, 0, 255}, {3, -32768, 32767},
                {4, -32768, 32767}, {5, 0, 255}, {0x10, -1, 1}, {0x11, -1, 1}};
        for (int[] a : abs) {
            EvDevice.Abs i = new EvDevice.Abs();
            i.min = a[1];
            i.max = a[2];
            x.abs.put(a[0], i);
        }
        PadState s = new PadState();
        PadDecoder d = new PadDecoder(x, KeyLayout.parse(XBOX360_KL, "x360"), s);
        d.apply(ev(1, 314, 1, 1, 316, 1, 3, 5, 255, 3, 4, -32768), 0, 12);
        assertTrue(s.btn[PadState.SELECT]);
        assertTrue(s.btn[PadState.HOME]);
        assertEquals(1f, s.rt, 0.01f);
        assertEquals(-1f, s.ry, 0.01f);
    }

    @Test
    public void flydroidVaderExtras() {
        EvDevice v = EvDevice.parse(GETEVENT).get(3);
        PadState s = new PadState();
        PadDecoder d = new PadDecoder(v, KeyLayout.generic(), s);
        d.apply(ev(1, 0x132, 1, 1, 0x135, 1, 1, 0x2c0, 1, 1, 0x2c3, 1, 1, 0x2c4, 1, 1, 0x2c5, 1), 0, 18);
        assertTrue(s.btn[PadState.C]);
        assertTrue(s.btn[PadState.Z]);
        assertTrue(s.btn[PadState.M1]);
        assertTrue(s.btn[PadState.M4]);
        assertTrue(s.btn[PadState.LM]);
        assertTrue(s.btn[PadState.RM]);
        d.apply(ev(3, 0x0a, 255, 3, 0x09, 51, 3, 3, -32767), 0, 9);
        assertEquals(1f, s.lt, 0.01f);
        assertEquals(0.2f, s.rt, 0.01f);
        assertEquals(-1f, s.rx, 0.01f);
        assertEquals("vader", Roles.designFor(v.vendor, v.product, v.name));
    }

    @Test
    public void touchpad() {
        List<EvDevice> devs = EvDevice.parse(GETEVENT);
        PadState s = new PadState();
        new PadDecoder(devs.get(0), KeyLayout.parse(DS_KL, "ds"), s);
        TouchDecoder t = new TouchDecoder(devs.get(1), s);
        t.apply(ev(3, 0x2f, 0, 3, 0x39, 5, 3, 0x35, 1919, 3, 0x36, 540, 1, 0x110, 1), 0, 15);
        assertTrue(s.touch[0]);
        assertFalse(s.touch[1]);
        assertEquals(1f, s.touchX[0], 0.01f);
        assertEquals(0.5f, s.touchY[0], 0.01f);
        assertTrue(s.btn[PadState.TOUCH_CLICK]);
        t.apply(ev(3, 0x39, -1, 1, 0x110, 0), 0, 6);
        assertFalse(s.touch[0]);
        assertFalse(s.btn[PadState.TOUCH_CLICK]);
    }

    @Test
    public void splitAxis() {
        KeyLayout kl = KeyLayout.parse("axis 0x02 split 0x7f LTRIGGER RTRIGGER\naxis 0x00 X\n", "t");
        EvDevice d = new EvDevice();
        d.keys.add(0x130);
        EvDevice.Abs a = new EvDevice.Abs();
        a.min = 0;
        a.max = 255;
        a.value = 127;
        d.abs.put(2, a);
        PadState s = new PadState();
        PadDecoder dec = new PadDecoder(d, kl, s);
        dec.apply(ev(3, 2, 0), 0, 3);
        assertEquals(1f, s.lt, 0.01f);
        assertEquals(0f, s.rt, 0.01f);
        dec.apply(ev(3, 2, 255), 0, 3);
        assertEquals(0f, s.lt, 0.01f);
        assertEquals(1f, s.rt, 0.01f);
    }

    @Test
    public void designs() {
        assertEquals("ps5", Roles.designFor(0x054c, 0x0ce6, "DualSense Wireless Controller"));
        assertEquals("ps4", Roles.designFor(0x054c, 0x09cc, "Wireless Controller"));
        assertEquals("xbox", Roles.designFor(0x045e, 0x0b13, "Xbox Wireless Controller"));
    }
}
