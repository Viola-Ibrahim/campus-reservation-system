package main.java.com.campus.reservations.service;

import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.ReservationStatus;

/** Seam for Member 4: decides the first status of a new booking. Default: approval-needed -> PENDING. */
@FunctionalInterface
public interface InitialStatusResolver {

    ReservationStatus resolve(User actor, ResourceView resource);

    InitialStatusResolver DEFAULT = (actor, resource) ->
            resource.requiresApproval() ? ReservationStatus.PENDING : ReservationStatus.CONFIRMED;
}
