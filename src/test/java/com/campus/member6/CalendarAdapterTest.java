package test.java.com.campus.member6;

import main.java.com.campus.calendar.adapter.CalendarFormatAdapter;
import main.java.com.campus.calendar.adapter.CsvCalendarAdapter;
import main.java.com.campus.calendar.adapter.ICalCalendarAdapter;
import main.java.com.campus.calendar.model.CalendarEvent;
import main.java.com.campus.calendar.model.DailySchedule;
import main.java.com.campus.calendar.service.CalendarSyncService;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.model.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CalendarAdapterTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    private List<CalendarEvent> sampleEvents() {
        return Arrays.asList(
                new CalendarEvent("EV-1", "Algorithms, Part 1", "R-101", "Study Room A", "s1",
                        new TimeSlot(DAY.atTime(9, 0), DAY.atTime(11, 0)), "CONFIRMED", "Bring laptop; HDMI", false),
                new CalendarEvent("EV-2", "Chem Lab Session", "L-101", "Chemistry Lab 1", "t1",
                        new TimeSlot(DAY.atTime(13, 0), DAY.atTime(15, 0)), "PENDING", "PPE required", false)
        );
    }

    @Test
    @DisplayName("ICalCalendarAdapter round-trips CalendarEvents through RFC 5545 VCALENDAR text")
    void icalAdapterRoundTrip() {
        CalendarFormatAdapter adapter = new ICalCalendarAdapter();
        String ics = adapter.exportEvents(sampleEvents());

        assertTrue(ics.contains("BEGIN:VCALENDAR"));
        assertTrue(ics.contains("BEGIN:VEVENT"));
        assertTrue(ics.contains("UID:EV-1"));
        assertTrue(ics.contains("DTSTART:20261218T090000"));
        assertTrue(ics.contains("END:VCALENDAR"));

        List<CalendarEvent> parsed = adapter.importEvents(ics);
        assertEquals(2, parsed.size());
        assertEquals("EV-1", parsed.get(0).getEventId());
        assertEquals("Algorithms, Part 1", parsed.get(0).getTitle());
        assertEquals("Bring laptop; HDMI", parsed.get(0).getNotes());
        assertEquals("R-101", parsed.get(0).getResourceId());
        assertTrue(parsed.get(0).isImportedExternal());
        assertEquals(DAY.atTime(13, 0), parsed.get(1).getSlot().getStart());
    }

    @Test
    @DisplayName("CsvCalendarAdapter round-trips CalendarEvents with commas and quotes preserved")
    void csvAdapterRoundTrip() {
        CalendarFormatAdapter adapter = new CsvCalendarAdapter();
        String csv = adapter.exportEvents(sampleEvents());

        assertTrue(csv.startsWith("EventId,Title,ResourceId"));
        assertTrue(csv.contains("\"Algorithms, Part 1\""));

        List<CalendarEvent> parsed = adapter.importEvents(csv);
        assertEquals(2, parsed.size());
        assertEquals("Algorithms, Part 1", parsed.get(0).getTitle());
        assertEquals("L-101", parsed.get(1).getResourceId());
        assertEquals(DAY.atTime(15, 0), parsed.get(1).getSlot().getEnd());
        assertTrue(parsed.get(1).isImportedExternal());
    }

    @Test
    @DisplayName("Adapters reject malformed timestamps and invalid time ranges")
    void malformedPayloadsRejected() {
        ICalCalendarAdapter ical = new ICalCalendarAdapter();
        assertThrows(IllegalArgumentException.class, () -> ical.importEvents(
                "BEGIN:VCALENDAR\nBEGIN:VEVENT\nUID:BAD\nDTSTART:NOT_A_DATE\nDTEND:20261218T110000\nEND:VEVENT\nEND:VCALENDAR"));

        CsvCalendarAdapter csv = new CsvCalendarAdapter();
        assertThrows(IllegalArgumentException.class, () -> csv.importEvents(
                "EventId,Title,ResourceId,ResourceName,OrganizerId,Start,End\nBAD,X,R1,Room,u1,2026-12-18T12:00,2026-12-18T10:00"));
    }

    @Test
    @DisplayName("CalendarSyncService merges reservations with imported mock events, sorts chronologically, and exports to disk")
    void syncServiceDailyScheduleAndFileIO() throws Exception {
        CampusSystemFacade facade = CampusSystemFacade.createWithDemoData(CLOCK);
        LocalDate d = facade.getDefaultDemoDate();

        DailySchedule initial = facade.getDailySchedule(d, false);
        assertFalse(initial.isEmpty());
        // Verify chronological ordering
        for (int i = 1; i < initial.getEvents().size(); i++) {
            assertFalse(initial.getEvents().get(i).getSlot().getStart()
                    .isBefore(initial.getEvents().get(i - 1).getSlot().getStart()));
        }

        // Import mock ICS & CSV events
        facade.importMockCalendar("ICS", CalendarSyncService.sampleICalPayload(d));
        facade.importMockCalendar("CSV", CalendarSyncService.sampleCsvPayload(d));
        DailySchedule afterImport = facade.getDailySchedule(d, false);
        assertEquals(initial.size() + 2, afterImport.size());

        // Filter by single resource
        DailySchedule roomA = facade.getDailyScheduleForResource(d, "R-101", true);
        assertTrue(roomA.getEvents().stream().allMatch(e -> e.getResourceId().equals("R-101")));

        // Export and re-import through temporary file
        Path tempIcs = Files.createTempFile("campus-test-", ".ics");
        try {
            facade.exportScheduleToFile("ICS", initial, tempIcs);
            facade.clearImportedCalendarEvents();
            List<CalendarEvent> fromDisk = facade.importCalendarFile("ICS", tempIcs);
            assertEquals(initial.size(), fromDisk.size());
        } finally {
            Files.deleteIfExists(tempIcs);
        }
    }
}
