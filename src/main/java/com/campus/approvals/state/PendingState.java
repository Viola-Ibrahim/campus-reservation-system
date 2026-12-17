package main.java.com.campus.approvals.state;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;

/**
 * STATE pattern — Concrete State: PENDING.
 * Awaiting safety review and/or admin approval.
 * Valid transitions: approve -> CONFIRMED, reject -> REJECTED, cancel -> CANCELLED.
 */
public class PendingState extends AbstractBookingState {

    public static final PendingState INSTANCE = new PendingState();

    @Override
    public LifecycleStatus getStatus() {
        return LifecycleStatus.PENDING;
    }

    @Override
    public TransitionResult approve(BookingLifecycleContext context, User actor, String note) {
        String msg = (note == null || note.trim().isEmpty())
                ? "Reservation approved and confirmed"
                : "Reservation approved and confirmed: " + note.trim();
        return context.transitionTo(ConfirmedState.INSTANCE, actor, "APPROVE", msg);
    }

    @Override
    public TransitionResult reject(BookingLifecycleContext context, User actor, String reason) {
        if (reason == null || reason.trim().isEmpty()) {
            return TransitionResult.failure("A rejection reason is required", getStatus());
        }
        return context.transitionTo(RejectedState.INSTANCE, actor, "REJECT", reason.trim());
    }

    @Override
    public TransitionResult cancel(BookingLifecycleContext context, User actor, String reason) {
        String msg = (reason == null || reason.trim().isEmpty())
                ? "Pending reservation cancelled"
                : "Pending reservation cancelled: " + reason.trim();
        return context.transitionTo(CancelledState.INSTANCE, actor, "CANCEL", msg);
    }
}
