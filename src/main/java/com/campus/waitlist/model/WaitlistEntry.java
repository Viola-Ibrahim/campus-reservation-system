package main.java.com.campus.waitlist.model;

import main.java.com.campus.reservations.model.TimeSlot;
import java.time.LocalDateTime;
import java.util.Objects;

public class WaitlistEntry {
    public enum Status { WAITING, NOTIFIED, BOOKED }

    private final String id;
    private final String userId;
    private final String resourceId;
    private final TimeSlot slot;
    private final LocalDateTime joinedAt;
    private Status status = Status.WAITING;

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
    public synchronized void setStatus(Status status) {
        this.status = Objects.requireNonNull(status, "status");
    }
}
