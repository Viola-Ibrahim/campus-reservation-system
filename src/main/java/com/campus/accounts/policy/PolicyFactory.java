package main.java.com.campus.accounts.policy;


import main.java.com.campus.accounts.Role;

public class PolicyFactory {

    private PolicyFactory() {}

    public static BookingPolicy forRole(Role role) {
        switch (role) {
            case STUDENT: return new StudentPolicy();
            case TA:      return new TAPolicy();
            case FACULTY: return new FacultyPolicy();
            case STAFF:   return new StaffPolicy();
            case ADMIN:   return new AdminPolicy();
            default: throw new IllegalArgumentException("Unknown role: " + role);
        }
    }
}