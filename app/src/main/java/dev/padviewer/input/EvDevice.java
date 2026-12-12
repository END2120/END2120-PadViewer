package dev.padviewer.input;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One /dev/input/eventN node, as described by {@code getevent -i}. */
public final class EvDevice {
    public static final int EV_KEY = 1, EV_ABS = 3;
    public static final int BTN_LEFT = 0x110, BTN_TOUCH = 0x14a;
    public static final int ABS_X = 0, ABS_Y = 1, ABS_MT_SLOT = 0x2f, ABS_MT_POSITION_X = 0x35,
            ABS_MT_POSITION_Y = 0x36, ABS_MT_TRACKING_ID = 0x39;

    public static final class Abs {
        public int value, min, max, fuzz, flat;
    }

    public String path = "";
    public String name = "";
    public int bus, vendor, product, version;
    public final Set<Integer> keys = new TreeSet<>();
    public final Set<Integer> pressed = new TreeSet<>();
    public final Map<Integer, Abs> abs = new TreeMap<>();

    public boolean hasKeyIn(int from, int to) {
        for (int k : keys) if (k >= from && k <= to) return true;
        return false;
    }

    /** Has gamepad buttons (BTN_SOUTH..BTN_THUMBR), or joystick buttons plus a stick. */
    public boolean isGamepad() {
        if (abs.containsKey(ABS_MT_POSITION_X)) return false;
        if (hasKeyIn(0x130, 0x13e)) return true;
        return hasKeyIn(0x120, 0x12f) && abs.containsKey(ABS_X) && abs.containsKey(ABS_Y);
    }

    /** A touchpad that belongs to a controller (named "<controller> Touchpad"). */
    public boolean isTouchpad() {
        return name.endsWith("Touchpad") && (keys.contains(BTN_LEFT) || keys.contains(BTN_TOUCH))
                && (abs.containsKey(ABS_MT_POSITION_X) || abs.containsKey(ABS_X));
    }

    private static final Pattern ADD = Pattern.compile("^add device \\d+: (\\S+)");
    private static final Pattern NAME = Pattern.compile("^\\s*name:\\s*\"(.*)\"\\s*$");
    private static final Pattern IDF = Pattern.compile("^\\s*(bus|vendor|product|version)\\s+([0-9a-fA-F]{4})\\s*$");
    private static final Pattern TYPE = Pattern.compile("^\\s+(\\S+)\\s+\\(([0-9a-fA-F]{4})\\):(.*)$");
    private static final Pattern CODE = Pattern.compile("([0-9a-fA-F]{4})([* ]|$)");
    private static final Pattern ABSV = Pattern.compile(
            "([0-9a-fA-F]{4})[* ]?\\s*:\\s*value\\s+(-?\\d+),\\s*min\\s+(-?\\d+),\\s*max\\s+(-?\\d+),\\s*fuzz\\s+(-?\\d+),\\s*flat\\s+(-?\\d+)");

    /** Parses the output of {@code getevent -i} (also works for {@code getevent -p}). */
    public static List<EvDevice> parse(String text) {
        List<EvDevice> out = new ArrayList<>();
        EvDevice cur = null;
        boolean inEvents = false;
        int type = -1;
        for (String line : text.split("\n")) {
            line = line.replace("\r", "");
            Matcher m = ADD.matcher(line);
            if (m.find()) {
                cur = new EvDevice();
                cur.path = m.group(1);
                out.add(cur);
                inEvents = false;
                type = -1;
                continue;
            }
            if (cur == null) continue;
            String trimmed = line.trim();
            if (trimmed.equals("events:")) {
                inEvents = true;
                continue;
            }
            if (trimmed.startsWith("input props:") || trimmed.startsWith("HID descriptor")) {
                inEvents = false;
                continue;
            }
            if (!inEvents) {
                m = NAME.matcher(line);
                if (m.find()) {
                    cur.name = m.group(1);
                    continue;
                }
                m = IDF.matcher(line);
                if (m.find()) {
                    int v = Integer.parseInt(m.group(2), 16);
                    switch (m.group(1)) {
                        case "bus": cur.bus = v; break;
                        case "vendor": cur.vendor = v; break;
                        case "product": cur.product = v; break;
                        default: cur.version = v;
                    }
                }
                continue;
            }
            String body;
            m = TYPE.matcher(line);
            if (m.find()) {
                type = Integer.parseInt(m.group(2), 16);
                body = m.group(3);
            } else if (line.startsWith(" ") && !trimmed.isEmpty()) {
                body = line;
            } else {
                continue;
            }
            if (type == EV_ABS) {
                Matcher a = ABSV.matcher(body);
                while (a.find()) {
                    Abs x = new Abs();
                    x.value = Integer.parseInt(a.group(2));
                    x.min = Integer.parseInt(a.group(3));
                    x.max = Integer.parseInt(a.group(4));
                    x.fuzz = Integer.parseInt(a.group(5));
                    x.flat = Integer.parseInt(a.group(6));
                    cur.abs.put(Integer.parseInt(a.group(1), 16), x);
                }
            } else if (type == EV_KEY) {
                Matcher c = CODE.matcher(body);
                while (c.find()) {
                    int code = Integer.parseInt(c.group(1), 16);
                    cur.keys.add(code);
                    if ("*".equals(c.group(2))) cur.pressed.add(code);
                }
            }
        }
        return out;
    }

    @Override
    public String toString() {
        return String.format("%s \"%s\" %04x:%04x", path, name, vendor, product);
    }
}
