package main.java.com.campus.calendar.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Chronologically sorted daily schedule for a given campus date (and optional resource/user filter). */
public final class DailySchedule {

    private final LocalDate date;
    private final String scopeLabel;
    private final List<CalendarEvent> events;

    public DailySchedule(LocalDate date, String scopeLabel, List<CalendarEvent> events) {
        this.date = Objects.requireNonNull(date, "date");
        this.scopeLabel = (scopeLabel == null || scopeLabel.trim().isEmpty()) ? "All Campus Resources" : scopeLabel.trim();
        List<CalendarEvent> sorted = new ArrayList<>(events == null ? Collections.emptyList() : events);
        sorted.sort(Comparator.comparing((CalendarEvent e) -> e.getSlot().getStart())
                .thenComparing(CalendarEvent::getResourceName)
                .thenComparing(CalendarEvent::getEventId));
        this.events = Collections.unmodifiableList(sorted);
    }

    public LocalDate getDate() { return date; }
    public String getScopeLabel() { return scopeLabel; }
    public List<CalendarEvent> getEvents() { return events; }
    public boolean isEmpty() { return events.isEmpty(); }
    public int size() { return events.size(); }

    public String formatText() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Daily Schedule: ").append(date).append(" (").append(scopeLabel).append(") ===\n");
        if (events.isEmpty()) {
            sb.append("  No scheduled events for this date.\n");
            return sb.toString();
        }
        for (CalendarEvent e : events) {
            sb.append("  ").append(e).append("\n");
        }
        return sb.toString();
    }
}
