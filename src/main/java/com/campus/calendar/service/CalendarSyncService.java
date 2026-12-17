package main.java.com.campus.calendar.service;

import main.java.com.campus.calendar.adapter.CalendarFormatAdapter;
import main.java.com.campus.calendar.adapter.CsvCalendarAdapter;
import main.java.com.campus.calendar.adapter.ICalCalendarAdapter;
import main.java.com.campus.calendar.model.CalendarEvent;
import main.java.com.campus.calendar.model.DailySchedule;
import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.repository.ReservationRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Client of the ADAPTER pattern ({@link CalendarFormatAdapter}).
 * Builds daily schedules from Member 3's reservations + imported mock calendar events,
 * and imports/exports schedules across pluggable calendar formats (iCal `.ics`, CSV `.csv`).
 */
public class CalendarSyncService {

    private final ReservationRepository reservationRepository;
    private final ResourceProvider resourceProvider;
    private final Map<String, CalendarFormatAdapter> adapters = new LinkedHashMap<>();
    private final List<CalendarEvent> importedEvents = new ArrayList<>();

    public CalendarSyncService(ReservationRepository reservationRepository, ResourceProvider resourceProvider) {
        this.reservationRepository = Objects.requireNonNull(reservationRepository, "reservationRepository");
        this.resourceProvider = Objects.requireNonNull(resourceProvider, "resourceProvider");
        registerAdapter(new ICalCalendarAdapter());
        registerAdapter(new CsvCalendarAdapter());
    }

    public synchronized void registerAdapter(CalendarFormatAdapter adapter) {
        Objects.requireNonNull(adapter, "adapter");
        adapters.put(adapter.getFormatKey().toUpperCase(Locale.ROOT), adapter);
    }

    public synchronized CalendarFormatAdapter getAdapter(String formatKey) {
        if (formatKey == null) throw new IllegalArgumentException("Format key is required");
        CalendarFormatAdapter adapter = adapters.get(formatKey.trim().toUpperCase(Locale.ROOT));
        if (adapter == null) {
            throw new IllegalArgumentException("Unsupported calendar format: " + formatKey
                    + " (available: " + adapters.keySet() + ")");
        }
        return adapter;
    }

    public synchronized List<CalendarFormatAdapter> getAvailableAdapters() {
        return Collections.unmodifiableList(new ArrayList<>(adapters.values()));
    }

    // ==================== Daily Schedules ====================

    /** Builds the full campus daily schedule for {@code date} (reservations + imported external events). */
    public synchronized DailySchedule getDailySchedule(LocalDate date, boolean includeInactive) {
        Objects.requireNonNull(date, "date");
        List<CalendarEvent> dayEvents = new ArrayList<>();
        for (Reservation r : reservationRepository.findAll()) {
            if (!includeInactive && !r.isActive()) continue;
            if (occursOnDate(r.getSlot().getStart().toLocalDate(), r.getSlot().getEnd().toLocalDate(), date)) {
                ResourceView res = resourceProvider.findById(r.getResourceId()).orElse(null);
                dayEvents.add(CalendarEvent.fromReservation(r, res));
            }
        }
        for (CalendarEvent ext : importedEvents) {
            if (occursOnDate(ext.getSlot().getStart().toLocalDate(), ext.getSlot().getEnd().toLocalDate(), date)) {
                dayEvents.add(ext);
            }
        }
        return new DailySchedule(date, "All Campus Resources", dayEvents);
    }

    /** Daily schedule filtered for a single resource (Room / Lab / Equipment). */
    public synchronized DailySchedule getDailyScheduleForResource(LocalDate date, String resourceId,
                                                                  boolean includeInactive) {
        Objects.requireNonNull(date, "date");
        String label = resourceProvider.findById(resourceId)
                .map(r -> r.getName() + " (" + r.getId() + ")")
                .orElse(resourceId);
        List<CalendarEvent> filtered = new ArrayList<>();
        for (CalendarEvent e : getDailySchedule(date, includeInactive).getEvents()) {
            if (e.getResourceId().equalsIgnoreCase(resourceId)
                    || e.getResourceName().equalsIgnoreCase(label)) {
                filtered.add(e);
            }
        }
        return new DailySchedule(date, label, filtered);
    }

    /** Daily schedule filtered for a single user (their bookings + imported events organized by them). */
    public synchronized DailySchedule getDailyScheduleForUser(LocalDate date, String userId,
                                                              boolean includeInactive) {
        Objects.requireNonNull(date, "date");
        List<CalendarEvent> filtered = new ArrayList<>();
        for (CalendarEvent e : getDailySchedule(date, includeInactive).getEvents()) {
            if (e.getOrganizerId().equalsIgnoreCase(userId)) {
                filtered.add(e);
            }
        }
        return new DailySchedule(date, "User: " + userId, filtered);
    }

    // ==================== Export via Adapter ====================

    public synchronized String exportDailySchedule(String formatKey, LocalDate date, boolean includeInactive) {
        DailySchedule schedule = getDailySchedule(date, includeInactive);
        return getAdapter(formatKey).exportEvents(schedule.getEvents());
    }

    public synchronized String exportAllReservations(String formatKey, boolean includeInactive) {
        List<CalendarEvent> all = new ArrayList<>();
        for (Reservation r : reservationRepository.findAll()) {
            if (!includeInactive && !r.isActive()) continue;
            ResourceView res = resourceProvider.findById(r.getResourceId()).orElse(null);
            all.add(CalendarEvent.fromReservation(r, res));
        }
        all.addAll(importedEvents);
        return getAdapter(formatKey).exportEvents(all);
    }

    public synchronized void exportToFile(String formatKey, List<CalendarEvent> events, Path filePath) throws IOException {
        String content = getAdapter(formatKey).exportEvents(events);
        Files.write(filePath, content.getBytes(StandardCharsets.UTF_8));
    }

    // ==================== Import via Adapter ====================

    public synchronized List<CalendarEvent> importMockEvents(String formatKey, String rawContent) {
        List<CalendarEvent> parsed = getAdapter(formatKey).importEvents(rawContent);
        for (CalendarEvent e : parsed) {
            if (!importedEvents.contains(e)) {
                importedEvents.add(e);
            }
        }
        return Collections.unmodifiableList(parsed);
    }

    public synchronized List<CalendarEvent> importFromFile(String formatKey, Path filePath) throws IOException {
        String raw = new String(Files.readAllBytes(filePath), StandardCharsets.UTF_8);
        return importMockEvents(formatKey, raw);
    }

    public synchronized List<CalendarEvent> getImportedEvents() {
        return Collections.unmodifiableList(new ArrayList<>(importedEvents));
    }

    public synchronized void clearImportedEvents() {
        importedEvents.clear();
    }

    /** Ready-to-use mock iCalendar sample for GUI demos and testing. */
    public static String sampleICalPayload(LocalDate date) {
        String d = String.format("%04d%02d%02d", date.getYear(), date.getMonthValue(), date.getDayOfMonth());
        return "BEGIN:VCALENDAR\r\n"
                + "VERSION:2.0\r\n"
                + "PRODID:-//UniversityCalendar//ExternalMock//EN\r\n"
                + "BEGIN:VEVENT\r\n"
                + "UID:EXT-ICS-01\r\n"
                + "SUMMARY:Guest AI Lecture\r\n"
                + "LOCATION:Faculty Seminar Hall\r\n"
                + "X-CAMPUS-RESOURCE-ID:M-201\r\n"
                + "ORGANIZER:f1\r\n"
                + "DTSTART:" + d + "T150000\r\n"
                + "DTEND:" + d + "T163000\r\n"
                + "STATUS:CONFIRMED\r\n"
                + "DESCRIPTION:Imported from university Google Calendar\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR\r\n";
    }

    /** Ready-to-use mock CSV sample for GUI demos and testing. */
    public static String sampleCsvPayload(LocalDate date) {
        String d = date.toString();
        return "EventId,Title,ResourceId,ResourceName,OrganizerId,Start,End,Status,Notes\n"
                + "EXT-CSV-01,Robotics Club Orientation,R-102,Study Room B,t1,"
                + d + "T16:00," + d + "T17:30,CONFIRMED,Imported from student affairs CSV\n";
    }

    private static boolean occursOnDate(LocalDate startDate, LocalDate endDate, LocalDate target) {
        return !target.isBefore(startDate) && !target.isAfter(endDate);
    }
}
