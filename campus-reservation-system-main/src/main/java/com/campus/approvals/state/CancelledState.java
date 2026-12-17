package main.java.com.campus.approvals.state;

import main.java.com.campus.approvals.model.LifecycleStatus;

/**
 * STATE pattern — Concrete State: CANCELLED (terminal freed state).
 * Slot has been released; no further lifecycle transitions are permitted.
 */
public class CancelledState extends AbstractBookingState {

    public static final CancelledState INSTANCE = new CancelledState();

    @Override
    public LifecycleStatus getStatus() {
        return LifecycleStatus.CANCELLED;
    }
}
