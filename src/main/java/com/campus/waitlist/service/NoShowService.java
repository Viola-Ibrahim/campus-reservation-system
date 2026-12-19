package main.java.com.campus.waitlist.service;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.reservations.model.Reservation;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class NoShowService {
    private final ApprovalWorkflowService approvals;
    private final Clock clock;

    public NoShowService(ApprovalWorkflowService approvals) { this(approvals, Clock.systemDefaultZone()); }
    public NoShowService(ApprovalWorkflowService approvals, Clock clock) {
        this.approvals = Objects.requireNonNull(approvals);
        this.clock = Objects.requireNonNull(clock);
    }

    public TransitionResult markNoShow(String reservationId, User user, String reason) {
        return approvals.markNoShow(reservationId, user, reason);
    }

    /**
     * Auto-release: every CONFIRMED reservation that was not checked in within {@code grace} after
     * its start time becomes NO_SHOW, which frees the slot and (through the lifecycle listener)
     * notifies the first person on the waitlist. {@code actor} must be STAFF or ADMIN, because
     * Member 4's lifecycle only lets them record a no-show.
     * @return one result per overdue reservation that was processed
     */
    public List<TransitionResult> autoReleaseOverdue(User actor, Duration grace) {
        Objects.requireNonNull(grace, "grace");
        if (grace.isNegative()) throw new IllegalArgumentException("grace must not be negative");
        LocalDateTime now = LocalDateTime.now(clock);
        List<TransitionResult> results = new ArrayList<>();
        for (Map.Entry<String, LifecycleStatus> e : approvals.getAllStatuses().entrySet()) {
            if (e.getValue() != LifecycleStatus.CONFIRMED) continue;
            Optional<Reservation> reservation = approvals.getLifecycle(e.getKey())
                    .map(ctx -> ctx.getReservation());
            if (!reservation.isPresent()) continue;
            LocalDateTime deadline = reservation.get().getSlot().getStart().plus(grace);
            if (deadline.isAfter(now)) continue;
            results.add(approvals.markNoShow(e.getKey(), actor,
                    "Auto-released: not checked in within " + grace.toMinutes() + " minutes of the start time"));
        }
        return results;
    }
}
