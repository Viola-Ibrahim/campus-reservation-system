package main.java.com.campus.approvals.state;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.TransitionResult;

/**
 * Convenience base class for Concrete States. By default every transition is disallowed;
 * each Concrete State overrides only the transitions valid from that state.
 */
public abstract class AbstractBookingState implements BookingState {

    protected TransitionResult invalidTransition(String action) {
        return TransitionResult.failure(
                "Cannot " + action + " a reservation while in " + getStatus() + " state",
                getStatus());
    }

    @Override
    public TransitionResult approve(BookingLifecycleContext context, User actor, String note) {
        return invalidTransition("approve");
    }

    @Override
    public TransitionResult reject(BookingLifecycleContext context, User actor, String reason) {
        return invalidTransition("reject");
    }

    @Override
    public TransitionResult cancel(BookingLifecycleContext context, User actor, String reason) {
        return invalidTransition("cancel");
    }

    @Override
    public TransitionResult checkIn(BookingLifecycleContext context, User actor) {
        return invalidTransition("check in");
    }

    @Override
    public TransitionResult markNoShow(BookingLifecycleContext context, User actor, String reason) {
        return invalidTransition("mark as no-show");
    }

    @Override
    public String toString() {
        return getStatus().name();
    }
}
