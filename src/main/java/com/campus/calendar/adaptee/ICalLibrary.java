package main.java.com.campus.calendar.adaptee;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ADAPTER pattern — Adaptee 1 (iCalendar / RFC 5545 format library).
 * Exposes a low-level VEVENT key-value map interface that is incompatible with
 * the campus system's {@code CalendarEvent} domain model.
 */
public class ICalLibrary {

    public static final String PRODID = "-//CampusFacilities//ReservationSystem 1.0//EN";

    /** Serializes raw VEVENT property maps into an RFC 5545 VCALENDAR payload. */
    public String serializeVCalendar(List<Map<String, String>> vEvents) {
        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:").append(PRODID).append("\r\n");
        if (vEvents != null) {
            for (Map<String, String> fields : vEvents) {
                sb.append("BEGIN:VEVENT\r\n");
                for (Map.Entry<String, String> entry : fields.entrySet()) {
                    if (entry.getValue() != null && !entry.getValue().isEmpty()) {
                        sb.append(entry.getKey()).append(":")
                                .append(escapeICalText(entry.getValue())).append("\r\n");
                    }
                }
                sb.append("END:VEVENT\r\n");
            }
        }
        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    /** Parses a VCALENDAR text payload into a list of raw VEVENT property maps. */
    public List<Map<String, String>> parseVCalendar(String icsPayload) {
        List<Map<String, String>> events = new ArrayList<>();
        if (icsPayload == null || icsPayload.trim().isEmpty()) {
            return events;
        }
        String[] lines = icsPayload.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        Map<String, String> current = null;
        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.equalsIgnoreCase("BEGIN:VEVENT")) {
                current = new LinkedHashMap<>();
            } else if (line.equalsIgnoreCase("END:VEVENT")) {
                if (current != null) {
                    events.add(current);
                    current = null;
                }
            } else if (current != null) {
                int colon = line.indexOf(':');
                if (colon > 0) {
                    String key = line.substring(0, colon).trim().toUpperCase();
                    // Strip RFC 5545 parameter suffixes such as DTSTART;TZID=...
                    int semi = key.indexOf(';');
                    if (semi > 0) key = key.substring(0, semi);
                    String value = unescapeICalText(line.substring(colon + 1).trim());
                    current.put(key, value);
                }
            }
        }
        return events;
    }

    private static String escapeICalText(String text) {
        return text.replace("\\", "\\\\")
                .replace("\n", "\\n")
                .replace(",", "\\,")
                .replace(";", "\\;");
    }

    private static String unescapeICalText(String text) {
        return text.replace("\\n", "\n")
                .replace("\\,", ",")
                .replace("\\;", ";")
                .replace("\\\\", "\\");
    }
}
