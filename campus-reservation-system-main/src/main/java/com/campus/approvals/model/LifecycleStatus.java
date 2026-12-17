package main.java.com.campus.approvals.model;

import main.java.com.campus.reservations.model.ReservationStatus;

/**
 * Full lifecycle statuses tracked by Member 4's State pattern.
 * Maps cleanly onto Member 3's {@link ReservationStatus} so slot occupancy stays synchronized
 * (REJECTED frees the slot in Member 3's repository while preserving REJECTED in the lifecycle).
 */
public enum LifecycleStatus {
    PENDING(true, false, ReservationStatus.PENDING),
    CONFIRMED(true, false, ReservationStatus.CONFIRMED),
    CHECKED_IN(true, true, ReservationStatus.CHECKED_IN),
    CANCELLED(false, true, ReservationStatus.CANCELLED),
    NO_SHOW(false, true, ReservationStatus.NO_SHOW),
    REJECTED(false, true, ReservationStatus.CANCELLED);

    private final boolean occupiesSlot;
    private final boolean terminal;
    private final ReservationStatus reservationStatus;

    LifecycleStatus(boolean occupiesSlot, boolean terminal, ReservationStatus reservationStatus) {
        this.occupiesSlot = occupiesSlot;
        this.terminal = terminal;
        this.reservationStatus = reservationStatus;
    }

    public boolean occupiesSlot() { return occupiesSlot; }

    public boolean isTerminal() { return terminal; }

    public ReservationStatus toReservationStatus() { return reservationStatus; }

    public static LifecycleStatus fromReservationStatus(ReservationStatus status) {
        if (status == null) return PENDING;
        switch (status) {
            case PENDING: return PENDING;
            case CONFIRMED: return CONFIRMED;
            case CHECKED_IN: return CHECKED_IN;
            case CANCELLED: return CANCELLED;
            case NO_SHOW: return NO_SHOW;
            default: throw new IllegalArgumentException("Unsupported reservation status: " + status);
        }
    }
}
