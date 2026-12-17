package main.java.com.campus.accounts.policy;

import main.java.com.campus.accounts.User;

public class StudentPolicy implements BookingPolicy {

    @Override
    public int maxHoursPerBooking() { return 2; }

    @Override
    public int maxActiveBookings() { return 2; }

    @Override
    public String checkEligibility(User user, boolean requiresLabTraining, int requestedHours) {
        if (requestedHours > maxHoursPerBooking()) {
            return "Students can book up to " + maxHoursPerBooking() + " hours only";
        }
        if (requiresLabTraining && !user.hasTraining("LAB_SAFETY")) {
            return "LAB_SAFETY training is required";
        }
        return null;
    }
}
