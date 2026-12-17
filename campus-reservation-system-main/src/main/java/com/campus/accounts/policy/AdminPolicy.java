package main.java.com.campus.accounts.policy;

import main.java.com.campus.accounts.User;

public class AdminPolicy implements BookingPolicy {

    @Override
    public int maxHoursPerBooking() { return Integer.MAX_VALUE; }

    @Override
    public int maxActiveBookings() { return Integer.MAX_VALUE; }

    @Override
    public String checkEligibility(User user, boolean requiresLabTraining, int requestedHours) {
        return null; // no constraints on it
    }
}
