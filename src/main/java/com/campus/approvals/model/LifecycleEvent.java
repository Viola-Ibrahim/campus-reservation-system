package main.java.com.campus.approvals.model;

import java.time.LocalDateTime;

/** Immutable audit entry recording one booking lifecycle transition. */
public final class LifecycleEvent {

    private final LocalDateTime timestamp;
    private final LifecycleStatus fromStatus;
    private final LifecycleStatus toStatus;
    private final String actorId;
    private final String action;
    private final String note;

    public LifecycleEvent(LocalDateTime timestamp, LifecycleStatus fromStatus, LifecycleStatus toStatus,
                          String actorId, String action, String note) {
        this.timestamp = timestamp;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actorId = actorId == null ? "SYSTEM" : actorId;
        this.action = action == null ? "" : action;
        this.note = note == null ? "" : note.trim();
    }

    public LocalDateTime getTimestamp() { return timestamp; }
    public LifecycleStatus getFromStatus() { return fromStatus; }
    public LifecycleStatus getToStatus() { return toStatus; }
    public String getActorId() { return actorId; }
    public String getAction() { return action; }
    public String getNote() { return note; }

    @Override
    public String toString() {
        return "[" + timestamp + "] " + fromStatus + " -> " + toStatus
                + " (" + action + " by " + actorId + (note.isEmpty() ? "" : ": " + note) + ")";
    }
}
