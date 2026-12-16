package main.java.com.campus.accounts;

import main.java.com.campus.accounts.policy.BookingPolicy;
import main.java.com.campus.accounts.policy.PolicyFactory;

public class Main {

    public static void main(String[] args) {


        // Demo for testing, it's ok to delete this

        SessionManager session = SessionManager.getInstance();
        // case1: student trys to book 5 hours
        session.login("s1", "1234");
        tryBooking(session, false, 5);

        // case2: student trys to book lab without training
        tryBooking(session, true, 2);

        // case3: doctor trys to book session
        session.login("f1", "1234");
        tryBooking(session, false, 5);

        // case4: doctor books lab (has training) 
        tryBooking(session, true, 5);

        // test5: same instanace?
        System.out.println("Singleton OK: " + (session == SessionManager.getInstance()));

        // ---------------------------------------------------------------------------------

        // for member 3, da shakl el policy lma t call it in your class
        
        // User user = SessionManager.getInstance().getCurrentUser();
        // BookingPolicy policy = PolicyFactory.forRole(user.getRole());
        // String reason = policy.checkEligibility(user:User, requiresLabTraining:boolean, requestedHours:int);

    }
    // also for demo, delete it bardo 3ady
    private static void tryBooking(SessionManager session, boolean lab, int hours) {
        User user = session.getCurrentUser();
        BookingPolicy policy = PolicyFactory.forRole(user.getRole());
        String reason = policy.checkEligibility(user, lab, hours);

        System.out.println(user + " | lab=" + lab + ", hours=" + hours + " -> "
                + (reason == null ? "ALLOWED" : "REJECTED: " + reason));
    }
}
