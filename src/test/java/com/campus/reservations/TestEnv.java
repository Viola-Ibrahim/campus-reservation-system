package test.java.com.campus.reservations;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.PolicyFactory;
import main.java.com.campus.reservations.command.BookReservationCommand;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.integration.stub.InMemoryResourceProvider;
import main.java.com.campus.reservations.integration.stub.SimpleResource;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationBuilder;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.service.BookingValidator;
import main.java.com.campus.reservations.service.ConflictChecker;
import main.java.com.campus.reservations.service.ReservationContext;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.InitialStatusResolver;
import main.java.com.campus.reservations.service.SequentialIdGenerator;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Arrays;

/** Shared fixture: fixed clock (2026-12-17 08:00), stub catalog, in-memory repo, real Member 1 policies. */
public final class TestEnv {

    public TestEnv() {}

    /** Every test slot is on this day, i.e. tomorrow relative to the fixed clock. */
    public static final LocalDate DAY = LocalDate.of(2026, 12, 18);
    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    public final SimpleResource roomA = new SimpleResource("R1", "Study Room A", 10, true,
            new HashSet<>(Arrays.asList("Projector", "Whiteboard")), LocalTime.of(8, 0), LocalTime.of(20, 0));
    public final SimpleResource roomB = new SimpleResource("R2", "Study Room B", 4, false,
            new HashSet<>(Arrays.asList("Whiteboard")), LocalTime.of(8, 0), LocalTime.of(20, 0))
            .addMaintenanceWindow(slot(14, 16));
    public final SimpleResource lab = new SimpleResource("L1", "Chem Lab", 20, true,
            new HashSet<>(Arrays.asList("Microscope", "Fume Hood")), LocalTime.of(9, 0), LocalTime.of(17, 0))
            .requiresTraining(true).requiresApproval(true);
    public final SimpleResource hall = new SimpleResource("H1", "Main Hall", 100, true,
            new HashSet<>(Arrays.asList("Projector", "Microphone")), LocalTime.MIDNIGHT, LocalTime.MIDNIGHT);

    public final User student = new User("s1", "Ahmed", "1234", Role.STUDENT);
    public final User student2 = new User("s2", "Laila", "1234", Role.STUDENT);
    public final User ta = new User("t1", "Sara", "1234", Role.TA);
    public final User faculty = trained(new User("f1", "Dr. Omar", "1234", Role.FACULTY));
    public final User admin = trained(new User("a1", "Admin", "admin", Role.ADMIN));

    public final InMemoryResourceProvider provider = new InMemoryResourceProvider()
            .add(roomA).add(roomB).add(lab).add(hall);
    public final InMemoryReservationRepository repo = new InMemoryReservationRepository();
    public final ConflictChecker checker = new ConflictChecker(repo);
    public final BookingValidator validator = new BookingValidator(checker, repo, CLOCK, PolicyFactory::forRole);
    public final ReservationContext ctx = new ReservationContext(repo, validator, provider);
    public final SequentialIdGenerator ids = new SequentialIdGenerator();

    private static User trained(User u) {
        u.addTraining("LAB_SAFETY");
        return u;
    }

    public static LocalDateTime at(int hour, int minute) { return DAY.atTime(hour, minute); }

    public static TimeSlot slot(int startHour, int endHour) {
        return new TimeSlot(at(startHour, 0), at(endHour, 0));
    }

    public static TimeSlot slot(int sh, int sm, int eh, int em) {
        return new TimeSlot(at(sh, sm), at(eh, em));
    }

    public ReservationService newService() {
        return new ReservationService(provider, new InMemoryReservationRepository(), CLOCK,
                PolicyFactory::forRole, InitialStatusResolver.DEFAULT, new SequentialIdGenerator());
    }

    /** Puts a reservation straight into the repository (bypasses commands/validation). */
    public Reservation seed(String id, User owner, ResourceView resource, TimeSlot slot, ReservationStatus status) {
        Reservation r = new ReservationBuilder(id, owner.getId(), resource.getId(), slot)
                .status(status).build();
        repo.save(r);
        return r;
    }

    public Reservation seed(String id, User owner, ResourceView resource, TimeSlot slot) {
        return seed(id, owner, resource, slot, ReservationStatus.CONFIRMED);
    }

    public Reservation candidate(User owner, ResourceView resource, TimeSlot slot, ReservationStatus status) {
        return new ReservationBuilder(ids.get(), owner.getId(), resource.getId(), slot)
                .status(status).build();
    }

    public BookReservationCommand bookCommand(User owner, ResourceView resource, TimeSlot slot) {
        return new BookReservationCommand(ctx, owner, resource,
                candidate(owner, resource, slot, ReservationStatus.CONFIRMED));
    }

    /** Executes a Book command and returns the id of the created reservation (asserts nothing). */
    public OperationResult book(User owner, ResourceView resource, TimeSlot slot) {
        return bookCommand(owner, resource, slot).execute();
    }
}
