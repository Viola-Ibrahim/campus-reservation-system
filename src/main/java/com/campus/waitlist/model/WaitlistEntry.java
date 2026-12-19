package main.java.com.campus.waitlist.model;

import main.java.com.campus.reservations.model.TimeSlot;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * One user's place in the FIFO queue for a specific resource and time slot.
 * Life cycle: WAITING -> NOTIFIED -> BOOKED, or WAITING/NOTIFIED -> CANCELLED / EXPIRED.
 */
public class WaitlistEntry {
    public enum Status {
        WAITING, NOTIFIED, BOOKED, EXPIRED, CANCELLED;

        /** An entry that still holds (or may still get) an offer. */
        public boolean isActive() { return this == WAITING || this == NOTIFIED; }
    }

    private final String id;
    private final String userId;
    private final String resourceId;
    private final TimeSlot slot;
    private final LocalDateTime joinedAt;
    private Status status = Status.WAITING;
    private LocalDateTime notifiedAt;

    public WaitlistEntry(String id, String userId, String resourceId,
                         TimeSlot slot, LocalDateTime joinedAt) {
        if (blank(id) || blank(userId) || blank(resourceId)) {
            throw new IllegalArgumentException("Waitlist details are required");
        }
        if (slot == null || !slot.isValid()) {
            throw new IllegalArgumentException("A valid time slot is required");
        }
        this.id = id;
        this.userId = userId;
        this.resourceId = resourceId;
        this.slot = slot;
        this.joinedAt = Objects.requireNonNull(joinedAt, "joinedAt");
    }

    private boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public String getResourceId() { return resourceId; }
    public TimeSlot getSlot() { return slot; }
    public LocalDateTime getJoinedAt() { return joinedAt; }
    public synchronized Status getStatus() { return status; }
    /** When the offer was sent (null until the entry is NOTIFIED). */
    public synchronized LocalDateTime getNotifiedAt() { return notifiedAt; }

    /**
     * Changes the status. BOOKED, EXPIRED and CANCELLED are final: a finished entry can never
     * silently go back into the queue.
     */
    public synchronized void setStatus(Status status) {
        Objects.requireNonNull(status, "status");
        if (this.status != status && !this.status.isActive()) {
            throw new IllegalStateException("Waitlist entry " + id + " is already " + this.status);
        }
        this.status = status;
    }

    /** Marks the entry NOTIFIED and remembers when, so an unused offer can expire later. */
    public synchronized void markNotified(LocalDateTime at) {
        setStatus(Status.NOTIFIED);
        this.notifiedAt = Objects.requireNonNull(at, "at");
    }
}
