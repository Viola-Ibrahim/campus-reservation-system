package main.java.com.campus.reservations.service;

import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.ReservationRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Objects;
import java.util.Optional;

/**
 * Decides whether a slot on a resource is free. Checks, in order:
 * valid slot, operating hours, maintenance windows, overlap with active reservations.
 */
public class ConflictChecker {

    private final ReservationRepository repository;

    public ConflictChecker(ReservationRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public boolean isFree(ResourceView resource, TimeSlot slot, String reservationIdToExclude) {
        return !findConflict(resource, slot, reservationIdToExclude).isPresent();
    }

    /**
     * @param reservationIdToExclude reservation to ignore (the one being modified), may be null
     * @return a human-readable reason, or empty if the slot is free
     */
    public Optional<String> findConflict(ResourceView resource, TimeSlot slot, String reservationIdToExclude) {
        if (resource == null) {
            return Optional.of("Resource not found");
        }
        if (slot == null || !slot.isValid()) {
            return Optional.of("Invalid time slot: start must be before end");
        }
        Optional<String> hours = checkOperatingHours(resource, slot);
        if (hours.isPresent()) {
            return hours;
        }
        if (resource.isUnderMaintenance(slot)) {
            return Optional.of(resource.getName() + " is under maintenance during " + slot);
        }
        for (Reservation existing : repository.findActiveByResource(resource.getId())) {
            if (existing.getId().equals(reservationIdToExclude)) {
                continue;
            }
            if (existing.getSlot().overlaps(slot)) {
                return Optional.of(resource.getName() + " is already booked during " + existing.getSlot()
                        + " (reservation " + existing.getId() + ")");
            }
        }
        return Optional.empty();
    }

    private Optional<String> checkOperatingHours(ResourceView resource, TimeSlot slot) {
        LocalTime opStart = resource.getOperatingStart();
        LocalTime opEnd = resource.getOperatingEnd();
        if (opStart == null || opEnd == null) {
            return Optional.of(resource.getName() + " has no operating hours configured");
        }
        boolean closesAtMidnight = LocalTime.MIDNIGHT.equals(opEnd);
        if (!closesAtMidnight && !opStart.isBefore(opEnd)) {
            return Optional.of(resource.getName() + " has invalid operating hours " + opStart + "-" + opEnd);
        }
        LocalDate day = slot.getStart().toLocalDate();
        LocalDateTime opens = day.atTime(opStart);
        LocalDateTime closes = closesAtMidnight ? day.plusDays(1).atStartOfDay() : day.atTime(opEnd);
        if (slot.getStart().isBefore(opens) || slot.getEnd().isAfter(closes)) {
            return Optional.of("Outside operating hours of " + resource.getName() + " (" + opStart + "-"
                    + (closesAtMidnight ? "24:00" : opEnd.toString()) + ")");
        }
        return Optional.empty();
    }
}
