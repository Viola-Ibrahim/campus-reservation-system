package main.java.com.campus.approvals.model;

import main.java.com.campus.reservations.model.Reservation;

/**
 * Callback seam for Member 5 (Waitlists & Observer notifications) and Member 6 (GUI live refresh):
 * notified whenever a reservation changes lifecycle state (e.g. cancelled, rejected, no-show -> slot freed).
 */
@FunctionalInterface
public interface LifecycleTransitionListener {

    void onTransition(Reservation reservation, LifecycleEvent event);
}
