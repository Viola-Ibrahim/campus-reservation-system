package main.java.com.campus.reservations.model;

import java.util.Objects;

/**
 * A booking of one resource for one {@link TimeSlot}.
 * Instances are created only through {@link ReservationBuilder} (package-private constructor).
 * Identity = id. Mutation is limited to three controlled operations used by the commands
 * (and by Member 4 for status transitions).
 */
public final class Reservation {

    private final String id;
    private final String userId;
    private final String resourceId;
    private TimeSlot slot;
    private String purpose;
    private String notes;
    private int attendeesCount;
    private ReservationStatus status;

    Reservation(ReservationBuilder b) {
        this.id = b.id;
        this.userId = b.userId;
        this.resourceId = b.resourceId;
        this.slot = b.slot;
        this.purpose = b.purpose;
        this.notes = b.notes;
        this.attendeesCount = b.attendeesCount;
        this.status = b.status;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getResourceId() { return resourceId; }
    public synchronized TimeSlot getSlot() { return slot; }
    public synchronized String getPurpose() { return purpose; }
    public synchronized String getNotes() { return notes; }
    public synchronized int getAttendeesCount() { return attendeesCount; }
    public synchronized ReservationStatus getStatus() { return status; }

    /** True while this reservation still blocks its slot (pending/confirmed/checked-in). */
    public boolean isActive() { return getStatus().occupiesSlot(); }

    public synchronized void reschedule(TimeSlot newSlot) {
        if (newSlot == null || !newSlot.isValid()) {
            throw new IllegalArgumentException("Cannot reschedule to an invalid time slot: " + newSlot);
        }
        this.slot = newSlot;
    }

    public synchronized void updateDetails(String purpose, String notes, int attendeesCount) {
        if (attendeesCount < 0) {
            throw new IllegalArgumentException("attendeesCount must not be negative");
        }
        this.purpose = purpose == null ? "" : purpose.trim();
        this.notes = notes == null ? "" : notes.trim();
        this.attendeesCount = attendeesCount;
    }

    public synchronized void changeStatus(ReservationStatus newStatus) {
        this.status = Objects.requireNonNull(newStatus, "status");
    }

    /** Independent snapshot (used for undo and to hand safe copies to the GUI). */
    public synchronized Reservation copy() {
        return toBuilder().build();
    }

    /** Builder pre-filled with this reservation's current values. */
    public synchronized ReservationBuilder toBuilder() {
        return new ReservationBuilder(id, userId, resourceId, slot)
                .purpose(purpose).notes(notes)
                .attendeesCount(attendeesCount).status(status);
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Reservation && id.equals(((Reservation) o).id));
    }

    @Override
    public int hashCode() { return id.hashCode(); }

    @Override
    public synchronized String toString() {
        return "Reservation{" + id + ", user=" + userId + ", resource=" + resourceId
                + ", " + slot + ", " + status + ", attendees=" + attendeesCount + "}";
    }
}
