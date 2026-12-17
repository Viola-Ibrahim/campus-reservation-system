package main.java.com.campus.approvals.service;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.service.InitialStatusResolver;

/**
 * Plugs into Member 3's {@link InitialStatusResolver} seam:
 * immediate resources and ADMIN bookings start as CONFIRMED;
 * all other approval-gated resources start as PENDING so Member 4's approval chain can process them.
 */
public class ApprovalInitialStatusResolver implements InitialStatusResolver {

    @Override
    public ReservationStatus resolve(User actor, ResourceView resource) {
        if (resource == null || !resource.requiresApproval()) {
            return ReservationStatus.CONFIRMED;
        }
        if (actor != null && actor.getRole() == Role.ADMIN) {
            return ReservationStatus.CONFIRMED;
        }
        return ReservationStatus.PENDING;
    }
}
