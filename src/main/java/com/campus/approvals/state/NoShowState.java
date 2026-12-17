package main.java.com.campus.approvals.state;

import main.java.com.campus.approvals.model.LifecycleStatus;

/**
 * STATE pattern — Concrete State: NO_SHOW (terminal freed state).
 * User did not check in on time and the slot has been released.
 */
public class NoShowState extends AbstractBookingState {

    public static final NoShowState INSTANCE = new NoShowState();

    @Override
    public LifecycleStatus getStatus() {
        return LifecycleStatus.NO_SHOW;
    }
}
