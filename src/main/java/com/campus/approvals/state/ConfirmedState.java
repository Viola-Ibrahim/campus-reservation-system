package main.java.com.campus.approvals.state;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;

/**
 * STATE pattern — Concrete State: CONFIRMED.
 * Reservation is active and confirmed for its time slot.
 * Valid transitions: checkIn -> CHECKED_IN, cancel -> CANCELLED, markNoShow -> NO_SHOW.
 */
public class ConfirmedState extends AbstractBookingState {

    public static final ConfirmedState INSTANCE = new ConfirmedState();

    @Override
    public LifecycleStatus getStatus() {
        return LifecycleStatus.CONFIRMED;
    }

    @Override
    public TransitionResult checkIn(BookingLifecycleContext context, User actor) {
        return context.transitionTo(CheckedInState.INSTANCE, actor, "CHECK_IN", "User checked in");
    }

    @Override
    public TransitionResult cancel(BookingLifecycleContext context, User actor, String reason) {
        String msg = (reason == null || reason.trim().isEmpty())
                ? "Confirmed reservation cancelled (slot released)"
                : "Confirmed reservation cancelled: " + reason.trim();
        return context.transitionTo(CancelledState.INSTANCE, actor, "CANCEL", msg);
    }

    @Override
    public TransitionResult markNoShow(BookingLifecycleContext context, User actor, String reason) {
        String msg = (reason == null || reason.trim().isEmpty())
                ? "Marked as no-show (unused slot released)"
                : "Marked as no-show: " + reason.trim();
        return context.transitionTo(NoShowState.INSTANCE, actor, "NO_SHOW", msg);
    }
}
