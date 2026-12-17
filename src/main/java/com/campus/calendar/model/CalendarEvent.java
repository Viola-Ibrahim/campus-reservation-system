package main.java.com.campus.calendar.model;

import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;

import java.util.Objects;

/**
 * Unified calendar event model used by {@code CalendarSyncService}, {@code DailySchedule},
 * and the {@code CalendarFormatAdapter} implementations (iCal & CSV).
 */
public final class CalendarEvent {

    private final String eventId;
    private final String title;
    private final String resourceId;
    private final String resourceName;
    private final String organizerId;
    private final TimeSlot slot;
    private final String status;
    private final String notes;
    private final boolean importedExternal;

    public CalendarEvent(String eventId, String title, String resourceId, String resourceName,
                         String organizerId, TimeSlot slot, String status, String notes,
                         boolean importedExternal) {
        if (eventId == null || eventId.trim().isEmpty()) {
            throw new IllegalArgumentException("eventId is required");
        }
        if (slot == null || !slot.isValid()) {
            throw new IllegalArgumentException("Valid TimeSlot is required for calendar event");
        }
        this.eventId = eventId.trim();
        this.title = (title == null || title.trim().isEmpty()) ? "Campus Booking" : title.trim();
        this.resourceId = resourceId == null ? "" : resourceId.trim();
        this.resourceName = (resourceName == null || resourceName.trim().isEmpty()) ? this.resourceId : resourceName.trim();
        this.organizerId = organizerId == null ? "" : organizerId.trim();
        this.slot = slot;
        this.status = (status == null || status.trim().isEmpty()) ? "CONFIRMED" : status.trim().toUpperCase();
        this.notes = notes == null ? "" : notes.trim();
        this.importedExternal = importedExternal;
    }

    public static CalendarEvent fromReservation(Reservation reservation, ResourceView resource) {
        Objects.requireNonNull(reservation, "reservation");
        String resName = resource != null ? resource.getName() : reservation.getResourceId();
        String title = reservation.getPurpose().isEmpty()
                ? "Booking: " + resName
                : reservation.getPurpose() + " (" + resName + ")";
        return new CalendarEvent(
                reservation.getId(),
                title,
                reservation.getResourceId(),
                resName,
                reservation.getUserId(),
                reservation.getSlot(),
                reservation.getStatus().name(),
                reservation.getNotes(),
                false);
    }

    public String getEventId() { return eventId; }
    public String getTitle() { return title; }
    public String getResourceId() { return resourceId; }
    public String getResourceName() { return resourceName; }
    public String getOrganizerId() { return organizerId; }
    public TimeSlot getSlot() { return slot; }
    public String getStatus() { return status; }
    public String getNotes() { return notes; }
    public boolean isImportedExternal() { return importedExternal; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CalendarEvent)) return false;
        CalendarEvent that = (CalendarEvent) o;
        return Objects.equals(eventId, that.eventId) && Objects.equals(slot, that.slot);
    }

    @Override
    public int hashCode() { return Objects.hash(eventId, slot); }

    @Override
    public String toString() {
        return String.format("%s | %s-%s | %s | %s [%s]%s",
                eventId,
                slot.getStart().toLocalTime(),
                slot.getEnd().toLocalTime(),
                resourceName,
                title,
                status,
                importedExternal ? " (IMPORTED)" : "");
    }
}
