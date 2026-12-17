package main.java.com.campus.approvals.state;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;

/**
 * STATE pattern — State interface.
 * Each concrete booking state encapsulates which transitions are valid and how the
 * {@link BookingLifecycleContext} behaves in that state, eliminating conditionals on status.
 */
public interface BookingState {

    LifecycleStatus getStatus();

    default boolean isTerminal() { return getStatus().isTerminal(); }

    default boolean occupiesSlot() { return getStatus().occupiesSlot(); }

    TransitionResult approve(BookingLifecycleContext context, User actor, String note);

    TransitionResult reject(BookingLifecycleContext context, User actor, String reason);

    TransitionResult cancel(BookingLifecycleContext context, User actor, String reason);

    TransitionResult checkIn(BookingLifecycleContext context, User actor);

    TransitionResult markNoShow(BookingLifecycleContext context, User actor, String reason);
}
