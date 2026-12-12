package dev.padviewer.input;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The "Event Hub State" part of {@code dumpsys input}: which key layout file each node uses. */
public final class HubInfo {
    public String name = "";
    public String path = "";
    public String classes = "";
    public String keyLayoutFile = "";

    private static final Pattern DEVICE = Pattern.compile("^\\s+(-?\\d+): (.*)$");
    private static final Pattern FIELD = Pattern.compile("^\\s+(Path|KeyLayoutFile|Classes):\\s*(.*)$");

    /** Path -> info. Missing or reformatted dumps simply give an empty map. */
    public static Map<String, HubInfo> parse(String text) {
        Map<String, HubInfo> out = new HashMap<>();
        boolean inHub = false;
        HubInfo cur = null;
        for (String line : text.split("\n")) {
            line = line.replace("\r", "");
            if (line.startsWith("Event Hub State")) {
                inHub = true;
                continue;
            }
            if (!inHub) continue;
            if (!line.isEmpty() && !Character.isWhitespace(line.charAt(0))) break; // next section
            Matcher m = DEVICE.matcher(line);
            if (m.find()) {
                if (cur != null && !cur.path.isEmpty()) out.put(cur.path, cur);
                cur = new HubInfo();
                cur.name = m.group(2).trim();
                continue;
            }
            if (cur == null) continue;
            m = FIELD.matcher(line);
            if (m.find()) {
                String v = m.group(2).trim();
                switch (m.group(1)) {
                    case "Path": cur.path = v; break;
                    case "KeyLayoutFile": cur.keyLayoutFile = v; break;
                    default: cur.classes = v;
                }
            }
        }
        if (cur != null && !cur.path.isEmpty()) out.put(cur.path, cur);
        return out;
    }
}
