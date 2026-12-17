package main.java.com.campus.reservations.service;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.BookingPolicy;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.ReservationRepository;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Business rules around a booking request. Delegates eligibility to Member 1's BookingPolicy
 * (never re-implements it) and availability to {@link ConflictChecker}.
 * Every method returns an empty Optional when the rule passes, otherwise the rejection reason.
 */
public class BookingValidator {

    private final ConflictChecker conflictChecker;
    private final ReservationRepository repository;
    private final Clock clock;
    private final Function<Role, BookingPolicy> policyLookup;

    public BookingValidator(ConflictChecker conflictChecker, ReservationRepository repository,
                            Clock clock, Function<Role, BookingPolicy> policyLookup) {
        this.conflictChecker = Objects.requireNonNull(conflictChecker, "conflictChecker");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.policyLookup = Objects.requireNonNull(policyLookup, "policyLookup");
    }

    public LocalDateTime now() { return LocalDateTime.now(clock); }

    public boolean hasEnded(TimeSlot slot) {
        return slot != null && slot.isValid() && !slot.getEnd().isAfter(now());
    }

    /** Full validation for a brand-new booking. */
    public Optional<String> validateNewBooking(User actor, ResourceView resource, TimeSlot slot, int attendees) {
        Optional<String> problem = validateReschedule(actor, resource, slot, null);
        if (problem.isPresent()) return problem;
        problem = checkAttendees(resource, attendees);
        if (problem.isPresent()) return problem;
        return checkActiveLimit(actor, null);
    }

    /** Slot-level validation shared by Book and Modify (past, policy hours/training, availability). */
    public Optional<String> validateReschedule(User actor, ResourceView resource, TimeSlot slot,
                                               String reservationIdToExclude) {
        if (resource == null) return Optional.of("Resource not found");
        if (slot == null || !slot.isValid()) {
            return Optional.of("Invalid time slot: start must be before end");
        }
        if (slot.getStart().isBefore(now())) {
            return Optional.of("Cannot book a time slot in the past");
        }
        String reason = policyLookup.apply(actor.getRole())
                .checkEligibility(actor, resource.requiresTraining(), slot.getRequestedHours());
        if (reason != null) return Optional.of(reason);
        return conflictChecker.findConflict(resource, slot, reservationIdToExclude);
    }

    /** Used when undoing: only availability matters, the user's own earlier action was already allowed. */
    public Optional<String> validateRestore(ResourceView resource, TimeSlot slot, String reservationIdToExclude) {
        if (hasEnded(slot)) {
            return Optional.of("Cannot restore: that time slot has already ended");
        }
        return conflictChecker.findConflict(resource, slot, reservationIdToExclude);
    }

    public Optional<String> checkAttendees(ResourceView resource, int attendees) {
        if (attendees < 0) return Optional.of("Attendees count must not be negative");
        if (attendees > resource.getCapacity()) {
            return Optional.of(attendees + " attendees exceed the capacity of " + resource.getName()
                    + " (" + resource.getCapacity() + ")");
        }
        return Optional.empty();
    }

    /** Only the owner or an admin may change a reservation. */
    public Optional<String> checkAuthorization(User actor, Reservation reservation) {
        boolean owner = actor.getId().equals(reservation.getUserId());
        if (owner || actor.getRole() == Role.ADMIN) return Optional.empty();
        return Optional.of("Only the owner or an administrator can change reservation " + reservation.getId());
    }

    /** Member 1's maxActiveBookings(): counts the user's reservations that still hold a future slot. */
    public Optional<String> checkActiveLimit(User actor, String reservationIdToExclude) {
        int limit = policyLookup.apply(actor.getRole()).maxActiveBookings();
        LocalDateTime now = now();
        long active = repository.findByUser(actor.getId()).stream()
                .filter(Reservation::isActive)
                .filter(r -> !r.getId().equals(reservationIdToExclude))
                .filter(r -> r.getSlot().getEnd().isAfter(now))
                .count();
        if (active >= limit) {
            return Optional.of("Active booking limit reached (" + limit + " for " + actor.getRole() + ")");
        }
        return Optional.empty();
    }
}
