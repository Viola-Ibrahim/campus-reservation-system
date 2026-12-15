package main.java.com.campus.accounts.policy;

import main.java.com.campus.accounts.User;

public class TAPolicy implements BookingPolicy {

    @Override
    public int maxHoursPerBooking() { return 4; }

    @Override
    public int maxActiveBookings() { return 4; }

    @Override
    public String checkEligibility(User user, boolean requiresLabTraining, int requestedHours) {
        if (requestedHours > maxHoursPerBooking()) {
            return "TAs can book up to " + maxHoursPerBooking() + " hours only";
        }
        if (requiresLabTraining && !user.hasTraining("LAB_SAFETY")) {
            return "LAB_SAFETY training is required";
        }
        return null;
    }
}