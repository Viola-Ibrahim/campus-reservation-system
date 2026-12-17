package main.java.com.campus.reservations.integration;

import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalTime;
import java.util.Set;

/**
 * Read-only view of a catalog resource. Member 3 depends ONLY on this interface;
 * Member 2's real Resource/Room/Equipment classes get an adapter that implements it.
 */
public interface ResourceView {

    String getId();

    String getName();

    int getCapacity();

    boolean isAccessible();

    Set<String> getEquipment();

    /** Daily opening time. */
    LocalTime getOperatingStart();

    /**
     * Daily closing time. {@code LocalTime.MIDNIGHT} means "closes at 24:00"
     * (so start=end=MIDNIGHT describes a resource open 24 hours).
     */
    LocalTime getOperatingEnd();

    boolean isUnderMaintenance(TimeSlot slot);

    /** Labs/equipment needing safety training (feeds Member 1's BookingPolicy). */
    default boolean requiresTraining() { return false; }

    /** Whether bookings start as PENDING (Member 4's approval flow) instead of CONFIRMED. */
    default boolean requiresApproval() { return false; }
}
