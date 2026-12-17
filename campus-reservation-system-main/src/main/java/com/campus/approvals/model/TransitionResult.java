package main.java.com.campus.approvals.model;

import main.java.com.campus.reservations.model.Reservation;

/** Outcome of a booking lifecycle state transition request. */
public final class TransitionResult {

    private final boolean success;
    private final String message;
    private final LifecycleStatus previousStatus;
    private final LifecycleStatus currentStatus;
    private final Reservation reservation;

    private TransitionResult(boolean success, String message,
                             LifecycleStatus previousStatus, LifecycleStatus currentStatus,
                             Reservation reservation) {
        this.success = success;
        this.message = message;
        this.previousStatus = previousStatus;
        this.currentStatus = currentStatus;
        this.reservation = reservation;
    }

    public static TransitionResult success(String message, LifecycleStatus previousStatus,
                                           LifecycleStatus currentStatus, Reservation reservation) {
        return new TransitionResult(true, message, previousStatus, currentStatus,
                reservation == null ? null : reservation.copy());
    }

    public static TransitionResult failure(String message, LifecycleStatus currentStatus) {
        return new TransitionResult(false, message, currentStatus, currentStatus, null);
    }

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    public LifecycleStatus getPreviousStatus() { return previousStatus; }
    public LifecycleStatus getCurrentStatus() { return currentStatus; }
    public Reservation getReservation() { return reservation; }

    @Override
    public String toString() {
        return (success ? "OK [" + previousStatus + " -> " + currentStatus + "]: " : "REJECTED [" + currentStatus + "]: ")
                + message;
    }
}
