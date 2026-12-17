package main.java.com.campus.reservations.model;

import java.util.Arrays;
import java.util.Locale;

/**
 * Booking lifecycle states. Member 4 owns the transitions; Member 3 only needs to know
 * which states still hold the resource ({@link #occupiesSlot()}).
 */
public enum ReservationStatus {
    PENDING(true),
    CONFIRMED(true),
    CHECKED_IN(true),
    CANCELLED(false),
    NO_SHOW(false);

    private final boolean occupiesSlot;

    ReservationStatus(boolean occupiesSlot) { this.occupiesSlot = occupiesSlot; }

    /** True when a reservation in this state blocks other bookings of the same resource/time. */
    public boolean occupiesSlot() { return occupiesSlot; }

    /** Lenient parser: "No-show", "no show", "confirmed " all work. */
    public static ReservationStatus parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("status must not be blank; valid values: "
                    + Arrays.toString(values()));
        }
        String normalized = text.trim().toUpperCase(Locale.ROOT).replaceAll("[-\\s]+", "_");
        for (ReservationStatus s : values()) {
            if (s.name().equals(normalized)) return s;
        }
        throw new IllegalArgumentException("unknown status '" + text + "'; valid values: "
                + Arrays.toString(values()));
    }
}
