package main.java.com.campus.waitlist.service;

import main.java.com.campus.reservations.model.TimeSlot;
import java.util.Optional;

/**
 * Extension point that lets the composition root plug in rules owned by other members
 * (Member 3 availability, Member 1 eligibility) without the waitlist package depending on them.
 * Every method has a permissive default, so {@link #NONE} keeps the plain FIFO behaviour.
 */
public interface WaitlistRules {

    WaitlistRules NONE = new WaitlistRules() { };

    /** Empty if the user may join; otherwise the reason (e.g. the slot is currently free). */
    default Optional<String> checkJoinable(String userId, String resourceId, TimeSlot slot) {
        return Optional.empty();
    }

    /** Is the slot really free right now? An offer is only sent for a free slot. */
    default boolean isSlotFree(String resourceId, TimeSlot slot) {
        return true;
    }

    /** Empty if the user is eligible to book now; otherwise why not. Ineligible users are skipped. */
    default Optional<String> ineligibleReason(String userId, String resourceId, TimeSlot slot) {
        return Optional.empty();
    }
}
