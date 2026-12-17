package main.java.com.campus.approvals.state;

import main.java.com.campus.approvals.model.LifecycleStatus;

/**
 * STATE pattern — Concrete State: CHECKED_IN (terminal active state).
 * The user has arrived and claimed the resource; no further transitions are permitted.
 */
public class CheckedInState extends AbstractBookingState {

    public static final CheckedInState INSTANCE = new CheckedInState();

    @Override
    public LifecycleStatus getStatus() {
        return LifecycleStatus.CHECKED_IN;
    }
}
