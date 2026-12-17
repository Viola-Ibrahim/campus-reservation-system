package main.java.com.campus.reservations.model;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Immutable half-open time interval [start, end).
 * Two slots that merely touch (10:00-11:00 and 11:00-12:00) do NOT overlap.
 */
public final class TimeSlot {

    private final LocalDateTime start;
    private final LocalDateTime end;

    public TimeSlot(LocalDateTime start, LocalDateTime end) {
        this.start = start;
        this.end = end;
    }

    public static TimeSlot of(LocalDateTime start, LocalDateTime end) {
        return new TimeSlot(start, end);
    }

    public LocalDateTime getStart() { return start; }

    public LocalDateTime getEnd() { return end; }

    /** A slot is valid iff both ends exist and start is strictly before end. */
    public boolean isValid() {
        return start != null && end != null && start.isBefore(end);
    }

    /** Half-open overlap. An invalid slot (or null) never overlaps anything. */
    public boolean overlaps(TimeSlot other) {
        if (other == null || !isValid() || !other.isValid()) {
            return false;
        }
        return this.start.isBefore(other.end) && other.start.isBefore(this.end);
    }

    public Duration getDuration() {
        return isValid() ? Duration.between(start, end) : Duration.ZERO;
    }

    /** Duration rounded UP to whole hours (what Member 1's BookingPolicy expects as an int). */
    public int getRequestedHours() {
        long minutes = getDuration().toMinutes();
        return (int) ((minutes + 59) / 60);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TimeSlot)) return false;
        TimeSlot that = (TimeSlot) o;
        return Objects.equals(start, that.start) && Objects.equals(end, that.end);
    }

    @Override
    public int hashCode() { return Objects.hash(start, end); }

    @Override
    public String toString() { return "[" + start + " -> " + end + ")"; }
}
