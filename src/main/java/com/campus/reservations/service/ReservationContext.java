package main.java.com.campus.reservations.service;

import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.repository.ReservationRepository;

import java.util.Objects;

/** Collaborators shared by all commands (keeps command constructors short). */
public final class ReservationContext {

    private final ReservationRepository repository;
    private final BookingValidator validator;
    private final ResourceProvider resources;

    public ReservationContext(ReservationRepository repository, BookingValidator validator,
                              ResourceProvider resources) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.resources = Objects.requireNonNull(resources, "resources");
    }

    public ReservationRepository repository() { return repository; }
    public BookingValidator validator() { return validator; }
    public ResourceProvider resources() { return resources; }
}
