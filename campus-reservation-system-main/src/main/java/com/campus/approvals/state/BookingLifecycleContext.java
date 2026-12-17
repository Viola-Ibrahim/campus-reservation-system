package main.java.com.campus.approvals.state;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.LifecycleEvent;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.LifecycleTransitionListener;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * STATE pattern — Context.
 * Wraps Member 3's {@link Reservation}, maintains the current {@link BookingState} object,
 * delegates all lifecycle operations to it, keeps Member 3's {@link ReservationStatus} in sync,
 * and records an immutable audit trail of every state transition.
 */
public class BookingLifecycleContext {

    private final Reservation reservation;
    private final Clock clock;
    private BookingState currentState;
    private final List<LifecycleEvent> history = new ArrayList<>();
    private final List<LifecycleTransitionListener> listeners = new CopyOnWriteArrayList<>();

    public BookingLifecycleContext(Reservation reservation) {
        this(reservation, Clock.systemDefaultZone());
    }

    public BookingLifecycleContext(Reservation reservation, Clock clock) {
        this.reservation = Objects.requireNonNull(reservation, "reservation");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.currentState = stateFor(LifecycleStatus.fromReservationStatus(reservation.getStatus()));
        this.history.add(new LifecycleEvent(
                LocalDateTime.now(clock),
                this.currentState.getStatus(),
                this.currentState.getStatus(),
                reservation.getUserId(),
                "CREATED",
                "Initial booking status: " + this.currentState.getStatus()));
    }

    public Reservation getReservation() { return reservation; }

    public String getReservationId() { return reservation.getId(); }

    public synchronized BookingState getCurrentState() { return currentState; }

    public synchronized LifecycleStatus getStatus() { return currentState.getStatus(); }

    public synchronized boolean isTerminal() { return currentState.isTerminal(); }

    public synchronized List<LifecycleEvent> getHistory() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    public void addListener(LifecycleTransitionListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(LifecycleTransitionListener listener) {
        listeners.remove(listener);
    }

    // ==================== Operations delegated to current BookingState ====================

    public synchronized TransitionResult approve(User actor, String note) {
        return currentState.approve(this, actor, note);
    }

    public synchronized TransitionResult reject(User actor, String reason) {
        return currentState.reject(this, actor, reason);
    }

    public synchronized TransitionResult cancel(User actor, String reason) {
        return currentState.cancel(this, actor, reason);
    }

    public synchronized TransitionResult checkIn(User actor) {
        return currentState.checkIn(this, actor);
    }

    public synchronized TransitionResult markNoShow(User actor, String reason) {
        return currentState.markNoShow(this, actor, reason);
    }

    // ==================== State transition called by Concrete States ====================

    synchronized TransitionResult transitionTo(BookingState nextState, User actor, String action, String note) {
        Objects.requireNonNull(nextState, "nextState");
        LifecycleStatus previous = currentState.getStatus();
        LifecycleStatus next = nextState.getStatus();

        this.currentState = nextState;
        this.reservation.changeStatus(next.toReservationStatus());

        String actorId = actor == null ? "SYSTEM" : actor.getId();
        LifecycleEvent event = new LifecycleEvent(LocalDateTime.now(clock), previous, next, actorId, action, note);
        history.add(event);

        for (LifecycleTransitionListener listener : listeners) {
            listener.onTransition(reservation, event);
        }
        return TransitionResult.success(note, previous, next, reservation);
    }

    /** Re-synchronizes state if Member 3's Command (e.g. CancelCommand/Undo) changed ReservationStatus externally. */
    public synchronized void syncFromReservation() {
        ReservationStatus external = reservation.getStatus();
        if (currentState.getStatus().toReservationStatus() != external) {
            LifecycleStatus mapped = LifecycleStatus.fromReservationStatus(external);
            LifecycleStatus previous = currentState.getStatus();
            this.currentState = stateFor(mapped);
            history.add(new LifecycleEvent(
                    LocalDateTime.now(clock), previous, mapped, "EXTERNAL", "SYNC",
                    "Synchronized state with reservation repository (" + external + ")"));
        }
    }

    public static BookingState stateFor(LifecycleStatus status) {
        switch (status) {
            case PENDING: return PendingState.INSTANCE;
            case CONFIRMED: return ConfirmedState.INSTANCE;
            case CHECKED_IN: return CheckedInState.INSTANCE;
            case CANCELLED: return CancelledState.INSTANCE;
            case NO_SHOW: return NoShowState.INSTANCE;
            case REJECTED: return RejectedState.INSTANCE;
            default: throw new IllegalArgumentException("Unknown lifecycle status: " + status);
        }
    }
}
