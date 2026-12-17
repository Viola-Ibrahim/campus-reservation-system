package main.java.com.campus.reservations.service;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.BookingPolicy;
import main.java.com.campus.accounts.policy.PolicyFactory;
import main.java.com.campus.reservations.command.BookReservationCommand;
import main.java.com.campus.reservations.command.CancelReservationCommand;
import main.java.com.campus.reservations.command.ModifyReservationCommand;
import main.java.com.campus.reservations.command.ReservationChanges;
import main.java.com.campus.reservations.command.ReservationInvoker;
import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationBuilder;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.repository.ReservationRepository;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Single entry point for the GUI / other members: wires builder, validator, commands and
 * per-user undo history together. Contains no business rules of its own.
 */
public class ReservationService {

    private final ResourceProvider resources;
    private final ReservationRepository repository;
    private final ResourceSearchService searchService;
    private final ReservationContext context;
    private final InitialStatusResolver statusResolver;
    private final Supplier<String> idGenerator;
    private final Map<String, ReservationInvoker> invokers = new ConcurrentHashMap<>();

    /** Production wiring: in-memory repository, system clock, Member 1's PolicyFactory. */
    public ReservationService(ResourceProvider resources) {
        this(resources, new InMemoryReservationRepository(), Clock.systemDefaultZone(),
                PolicyFactory::forRole, InitialStatusResolver.DEFAULT, new SequentialIdGenerator());
    }

    public ReservationService(ResourceProvider resources, ReservationRepository repository, Clock clock,
                              Function<Role, BookingPolicy> policyLookup,
                              InitialStatusResolver statusResolver, Supplier<String> idGenerator) {
        this.resources = Objects.requireNonNull(resources, "resources");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.statusResolver = Objects.requireNonNull(statusResolver, "statusResolver");
        this.idGenerator = Objects.requireNonNull(idGenerator, "idGenerator");
        ConflictChecker checker = new ConflictChecker(repository);
        BookingValidator validator = new BookingValidator(checker, repository, clock, policyLookup);
        this.searchService = new ResourceSearchService(resources, checker);
        this.context = new ReservationContext(repository, validator, resources);
    }

    public List<ResourceView> search(SearchCriteria criteria) {
        return searchService.search(criteria);
    }

    public OperationResult book(User actor, String resourceId, TimeSlot slot,
                                String purpose, String notes, int attendeesCount) {
        if (actor == null) return notLoggedIn();
        Optional<ResourceView> resource = resources.findById(resourceId);
        if (!resource.isPresent()) {
            return OperationResult.failure("Resource not found: " + resourceId);
        }
        Reservation candidate;
        try {
            candidate = new ReservationBuilder(idGenerator.get(), actor.getId(), resourceId, slot)
                    .purpose(purpose).notes(notes).attendeesCount(attendeesCount)
                    .maxCapacity(resource.get().getCapacity())
                    .status(statusResolver.resolve(actor, resource.get()))
                    .build();
        } catch (IllegalArgumentException e) {
            return OperationResult.failure(e.getMessage());
        }
        return invokerFor(actor).execute(new BookReservationCommand(context, actor, resource.get(), candidate));
    }

    public OperationResult modify(User actor, String reservationId, ReservationChanges changes) {
        if (actor == null) return notLoggedIn();
        if (reservationId == null || changes == null) {
            return OperationResult.failure("Reservation id and changes are required");
        }
        return invokerFor(actor).execute(new ModifyReservationCommand(context, actor, reservationId, changes));
    }

    public OperationResult cancel(User actor, String reservationId) {
        if (actor == null) return notLoggedIn();
        if (reservationId == null) return OperationResult.failure("Reservation id is required");
        return invokerFor(actor).execute(new CancelReservationCommand(context, actor, reservationId));
    }

    /** Undoes the actor's own most recent successful operation. */
    public OperationResult undo(User actor) {
        if (actor == null) return notLoggedIn();
        return invokerFor(actor).undoLast();
    }

    public List<String> history(User actor) {
        return actor == null ? java.util.Collections.<String>emptyList() : invokerFor(actor).describeHistory();
    }

    public ReservationInvoker invokerFor(User actor) {
        return invokers.computeIfAbsent(actor.getId(), id -> new ReservationInvoker());
    }

    /** Read access for Members 4-6 (waitlist, calendar, reports). */
    public ReservationRepository getRepository() { return repository; }

    private static OperationResult notLoggedIn() {
        return OperationResult.failure("No user is logged in");
    }

    /** Convenience for Member 4 to inspect a status without touching the repository directly. */
    public Optional<ReservationStatus> statusOf(String reservationId) {
        return repository.findById(reservationId).map(Reservation::getStatus);
    }
}
