package main.java.com.campus.calendar.adapter;

import main.java.com.campus.calendar.adaptee.CsvScheduleCodec;
import main.java.com.campus.calendar.model.CalendarEvent;
import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * ADAPTER pattern — Concrete Object Adapter for CSV (.csv).
 * Implements {@link CalendarFormatAdapter} (Target) by wrapping {@link CsvScheduleCodec} (Adaptee)
 * and mapping between {@link CalendarEvent} records and CSV table rows.
 */
public class CsvCalendarAdapter implements CalendarFormatAdapter {

    private static final String[] HEADERS = {
            "EventId", "Title", "ResourceId", "ResourceName", "OrganizerId", "Start", "End", "Status", "Notes"
    };

    private final CsvScheduleCodec adaptee;

    public CsvCalendarAdapter() {
        this(new CsvScheduleCodec());
    }

    public CsvCalendarAdapter(CsvScheduleCodec adaptee) {
        this.adaptee = Objects.requireNonNull(adaptee, "adaptee");
    }

    @Override public String getFormatKey() { return "CSV"; }
    @Override public String getDisplayName() { return "CSV Spreadsheet (.csv)"; }
    @Override public String getFileExtension() { return ".csv"; }

    @Override
    public String exportEvents(List<CalendarEvent> events) {
        List<String[]> rows = new ArrayList<>();
        if (events != null) {
            for (CalendarEvent e : events) {
                rows.add(new String[]{
                        e.getEventId(),
                        e.getTitle(),
                        e.getResourceId(),
                        e.getResourceName(),
                        e.getOrganizerId(),
                        e.getSlot().getStart().toString(),
                        e.getSlot().getEnd().toString(),
                        e.getStatus(),
                        e.getNotes()
                });
            }
        }
        return adaptee.encodeTable(HEADERS, rows);
    }

    @Override
    public List<CalendarEvent> importEvents(String rawContent) {
        List<String[]> table = adaptee.decodeTable(rawContent);
        List<CalendarEvent> imported = new ArrayList<>();
        int rowNum = 0;
        for (String[] cols : table) {
            rowNum++;
            // Skip header line
            if (rowNum == 1 && cols.length > 0 && cols[0].equalsIgnoreCase("EventId")) {
                continue;
            }
            if (cols.length < 7) {
                throw new IllegalArgumentException(
                        "CSV row " + rowNum + " expected at least 7 columns, found " + cols.length);
            }
            LocalDateTime start = parseIso(cols[5], rowNum);
            LocalDateTime end = parseIso(cols[6], rowNum);
            TimeSlot slot = new TimeSlot(start, end);
            if (!slot.isValid()) {
                throw new IllegalArgumentException("CSV row " + rowNum + " has invalid slot: " + slot);
            }
            String id = cols[0].isEmpty() ? "CSV-IMP-" + rowNum : cols[0];
            String title = cols[1];
            String resourceId = cols[2];
            String resourceName = cols[3].isEmpty() ? resourceId : cols[3];
            String organizer = cols[4];
            String status = cols.length > 7 ? cols[7] : "CONFIRMED";
            String notes = cols.length > 8 ? cols[8] : "";

            imported.add(new CalendarEvent(id, title, resourceId, resourceName, organizer, slot, status, notes, true));
        }
        return imported;
    }

    private static LocalDateTime parseIso(String text, int rowNum) {
        try {
            return LocalDateTime.parse(text.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("CSV row " + rowNum + " has invalid ISO timestamp: '" + text + "'");
        }
    }
}
