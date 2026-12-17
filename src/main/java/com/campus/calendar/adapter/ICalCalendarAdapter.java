package main.java.com.campus.calendar.adapter;

import main.java.com.campus.calendar.adaptee.ICalLibrary;
import main.java.com.campus.calendar.model.CalendarEvent;
import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * ADAPTER pattern — Concrete Object Adapter for iCalendar (.ics).
 * Implements {@link CalendarFormatAdapter} (Target) by wrapping {@link ICalLibrary} (Adaptee)
 * and translating between campus {@link CalendarEvent} objects and RFC 5545 VEVENT records.
 */
public class ICalCalendarAdapter implements CalendarFormatAdapter {

    private static final DateTimeFormatter ICAL_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");

    private final ICalLibrary adaptee;

    public ICalCalendarAdapter() {
        this(new ICalLibrary());
    }

    public ICalCalendarAdapter(ICalLibrary adaptee) {
        this.adaptee = Objects.requireNonNull(adaptee, "adaptee");
    }

    @Override public String getFormatKey() { return "ICS"; }
    @Override public String getDisplayName() { return "iCalendar (.ics)"; }
    @Override public String getFileExtension() { return ".ics"; }

    @Override
    public String exportEvents(List<CalendarEvent> events) {
        List<Map<String, String>> vEvents = new ArrayList<>();
        if (events != null) {
            for (CalendarEvent e : events) {
                Map<String, String> fields = new LinkedHashMap<>();
                fields.put("UID", e.getEventId());
                fields.put("SUMMARY", e.getTitle());
                fields.put("LOCATION", e.getResourceName());
                fields.put("X-CAMPUS-RESOURCE-ID", e.getResourceId());
                fields.put("ORGANIZER", e.getOrganizerId());
                fields.put("DTSTART", e.getSlot().getStart().format(ICAL_TIMESTAMP));
                fields.put("DTEND", e.getSlot().getEnd().format(ICAL_TIMESTAMP));
                fields.put("STATUS", e.getStatus());
                if (!e.getNotes().isEmpty()) {
                    fields.put("DESCRIPTION", e.getNotes());
                }
                vEvents.add(fields);
            }
        }
        return adaptee.serializeVCalendar(vEvents);
    }

    @Override
    public List<CalendarEvent> importEvents(String rawContent) {
        List<Map<String, String>> vEvents = adaptee.parseVCalendar(rawContent);
        List<CalendarEvent> imported = new ArrayList<>();
        int index = 1;
        for (Map<String, String> fields : vEvents) {
            String startRaw = fields.get("DTSTART");
            String endRaw = fields.get("DTEND");
            if (startRaw == null || endRaw == null) {
                throw new IllegalArgumentException("iCal VEVENT #" + index + " is missing DTSTART or DTEND");
            }
            LocalDateTime start = parseTimestamp(startRaw);
            LocalDateTime end = parseTimestamp(endRaw);
            TimeSlot slot = new TimeSlot(start, end);
            if (!slot.isValid()) {
                throw new IllegalArgumentException("iCal VEVENT #" + index + " has invalid time range: " + slot);
            }
            String uid = fields.getOrDefault("UID", "ICS-IMP-" + index);
            String summary = fields.getOrDefault("SUMMARY", "Imported Event");
            String location = fields.getOrDefault("LOCATION", "External Venue");
            String resId = fields.getOrDefault("X-CAMPUS-RESOURCE-ID", location);
            String organizer = fields.getOrDefault("ORGANIZER", "external");
            String status = fields.getOrDefault("STATUS", "CONFIRMED");
            String desc = fields.getOrDefault("DESCRIPTION", "");

            imported.add(new CalendarEvent(uid, summary, resId, location, organizer, slot, status, desc, true));
            index++;
        }
        return imported;
    }

    private static LocalDateTime parseTimestamp(String raw) {
        String cleaned = raw.trim();
        if (cleaned.endsWith("Z")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1);
        }
        try {
            return LocalDateTime.parse(cleaned, ICAL_TIMESTAMP);
        } catch (DateTimeParseException first) {
            try {
                return LocalDateTime.parse(cleaned);
            } catch (DateTimeParseException second) {
                throw new IllegalArgumentException("Invalid iCal timestamp: '" + raw + "'");
            }
        }
    }
}
