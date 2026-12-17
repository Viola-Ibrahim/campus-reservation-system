package main.java.com.campus.reservations.model;

/** Outcome of a reservation operation: gives the GUI a clear message on success and rejection. */
public final class OperationResult {

    private final boolean success;
    private final String message;
    private final Reservation reservation;

    private OperationResult(boolean success, String message, Reservation reservation) {
        this.success = success;
        this.message = message;
        this.reservation = reservation;
    }

    /** The reservation is stored as an independent snapshot so callers cannot corrupt repository state. */
    public static OperationResult success(String message, Reservation reservation) {
        return new OperationResult(true, message, reservation == null ? null : reservation.copy());
    }

    public static OperationResult failure(String message) {
        return new OperationResult(false, message, null);
    }

    public boolean isSuccess() { return success; }
    public String getMessage() { return message; }
    /** Snapshot of the affected reservation, or null (failures and removals). */
    public Reservation getReservation() { return reservation; }

    @Override
    public String toString() { return (success ? "OK: " : "REJECTED: ") + message; }
}
