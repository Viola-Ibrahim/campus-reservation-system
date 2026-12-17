package main.java.com.campus.approvals.state;

import main.java.com.campus.approvals.model.LifecycleStatus;

/**
 * STATE pattern — Concrete State: REJECTED (terminal freed state).
 * Rejected during Lab Safety Review or Admin Approval; slot is released in the reservation repository.
 */
public class RejectedState extends AbstractBookingState {

    public static final RejectedState INSTANCE = new RejectedState();

    @Override
    public LifecycleStatus getStatus() {
        return LifecycleStatus.REJECTED;
    }
}
