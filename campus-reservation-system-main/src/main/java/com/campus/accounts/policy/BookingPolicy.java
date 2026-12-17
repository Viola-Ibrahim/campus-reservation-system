package main.java.com.campus.accounts.policy;
import main.java.com.campus.accounts.User;

public interface BookingPolicy {
      
    int maxHoursPerBooking();

    int maxActiveBookings();

    String checkEligibility(User user, boolean requiresLabTraining, int requestedHours);

}
