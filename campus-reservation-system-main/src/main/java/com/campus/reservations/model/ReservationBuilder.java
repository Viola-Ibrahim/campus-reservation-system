package main.java.com.campus.reservations.model;

import java.util.ArrayList;
import java.util.List;

/**
 * BUILDER pattern. Required fields come through the constructor, optional ones through fluent
 * methods, and {@link #build()} validates everything and reports ALL problems at once.
 */
public final class ReservationBuilder {

    // required
    final String id;
    final String userId;
    final String resourceId;
    final TimeSlot slot;
    // optional (with defaults)
    String purpose = "";
    String notes = "";
    int attendeesCount = 1;
    ReservationStatus status = ReservationStatus.PENDING;
    private Integer maxCapacity;

    public ReservationBuilder(String id, String userId, String resourceId, TimeSlot slot) {
        this.id = id;
        this.userId = userId;
        this.resourceId = resourceId;
        this.slot = slot;
    }

    public ReservationBuilder purpose(String purpose) {
        this.purpose = purpose == null ? "" : purpose.trim();
        return this;
    }

    public ReservationBuilder notes(String notes) {
        this.notes = notes == null ? "" : notes.trim();
        return this;
    }

    public ReservationBuilder attendeesCount(int attendeesCount) {
        this.attendeesCount = attendeesCount;
        return this;
    }

    /** Accepts "CONFIRMED", "confirmed", "No-show", ... Throws IllegalArgumentException if unknown. */
    public ReservationBuilder status(String status) {
        this.status = ReservationStatus.parse(status);
        return this;
    }

    public ReservationBuilder status(ReservationStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("status must not be null");
        }
        this.status = status;
        return this;
    }

    /** Optional capacity of the target resource; when set, build() rejects attendeesCount above it. */
    public ReservationBuilder maxCapacity(int maxCapacity) {
        this.maxCapacity = maxCapacity;
        return this;
    }

    public Reservation build() {
        List<String> errors = new ArrayList<>();
        if (isBlank(id)) errors.add("id is required");
        if (isBlank(userId)) errors.add("userId is required");
        if (isBlank(resourceId)) errors.add("resourceId is required");
        if (slot == null) {
            errors.add("time slot is required");
        } else if (!slot.isValid()) {
            errors.add("time slot is invalid (start must be before end): " + slot);
        }
        if (attendeesCount < 0) {
            errors.add("attendeesCount must not be negative (was " + attendeesCount + ")");
        }
        if (maxCapacity != null) {
            if (maxCapacity <= 0) {
                errors.add("maxCapacity must be positive (was " + maxCapacity + ")");
            } else if (attendeesCount > maxCapacity) {
                errors.add("attendeesCount " + attendeesCount + " exceeds resource capacity " + maxCapacity);
            }
        }
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Cannot build Reservation: " + String.join("; ", errors));
        }
        return new Reservation(this);
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }
}
