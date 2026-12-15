package main.java.com.campus.accounts.policy;


import main.java.com.campus.accounts.User;

public class StaffPolicy implements BookingPolicy {

    @Override
    public int maxHoursPerBooking() { return 6; }

    @Override
    public int maxActiveBookings() { return 5; }

    @Override
    public String checkEligibility(User user, boolean requiresLabTraining, int requestedHours) {
        if (requestedHours > maxHoursPerBooking()) {
            return "Staff can book up to " + maxHoursPerBooking() + " hours only";
        }
        if (requiresLabTraining && !user.hasTraining("LAB_SAFETY")) {
            return "LAB_SAFETY training is required";
        }
        return null;
    }
}
