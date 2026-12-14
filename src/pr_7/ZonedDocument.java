package pr_7;

import java.util.EnumMap;
import java.util.Map;

public class ZonedDocument {
    private final String docId;
    private final Map<Zone, StringBuilder> zoneContents;

    public ZonedDocument(String docId) {
        this.docId = docId;
        this.zoneContents = new EnumMap<>(Zone.class);
        for (Zone zone : Zone.values()) {
            zoneContents.put(zone, new StringBuilder());
        }
    }

    public String getDocId() { return docId; }

    public void appendText(Zone zone, String text) {
        if (zone != null && text != null && !text.isBlank()) {
            zoneContents.get(zone).append(text).append(" ");
        }
    }

    public String getZoneText(Zone zone) {
        return zoneContents.get(zone).toString().trim();
    }
}