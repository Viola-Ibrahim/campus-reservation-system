package main.java.com.campus.reservations.demo;

import main.java.com.campus.accounts.SessionManager;
import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.command.ReservationChanges;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.integration.stub.InMemoryResourceProvider;
import main.java.com.campus.reservations.integration.stub.SimpleResource;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.service.InitialStatusResolver;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.SearchCriteria;
import main.java.com.campus.reservations.service.SequentialIdGenerator;
import main.java.com.campus.accounts.policy.PolicyFactory;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

/**
 * Runnable end-to-end scenarios for Member 3 (Builder + Command): search, conflict blocking,
 * booking, modifying, cancelling and undoing. Uses Member 1's real SessionManager/policies and a
 * stub catalog (Member 2). The clock is fixed so the output is always the same.
 */
public final class ReservationDemo {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

    private static TimeSlot slot(int sh, int sm, int eh, int em) {
        return new TimeSlot(DAY.atTime(sh, sm), DAY.atTime(eh, em));
    }

    private static TimeSlot slot(int sh, int eh) { return slot(sh, 0, eh, 0); }

    private static void title(String text) { System.out.println("\n=== " + text + " ==="); }

    private static void show(String what, OperationResult r) { System.out.println("  " + what + " -> " + r); }

    public static void main(String[] args) {
        InMemoryResourceProvider catalog = new InMemoryResourceProvider()
                .add(new SimpleResource("R1", "Study Room A", 10, true,
                        new HashSet<>(Arrays.asList("Projector", "Whiteboard")), LocalTime.of(8, 0), LocalTime.of(20, 0)))
                .add(new SimpleResource("R2", "Study Room B", 4, false,
                        new HashSet<>(Arrays.asList("Whiteboard")), LocalTime.of(8, 0), LocalTime.of(20, 0))
                        .addMaintenanceWindow(slot(14, 16)))
                .add(new SimpleResource("L1", "Chem Lab", 20, true,
                        new HashSet<>(Arrays.asList("Microscope")), LocalTime.of(9, 0), LocalTime.of(17, 0))
                        .requiresTraining(true).requiresApproval(true));

        ReservationService service = new ReservationService(catalog, new InMemoryReservationRepository(),
                Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC),
                PolicyFactory::forRole, InitialStatusResolver.DEFAULT, new SequentialIdGenerator());

        SessionManager session = SessionManager.getInstance();
        session.login("s1", "1234");
        User student = session.getCurrentUser();
        session.login("f1", "1234");
        User faculty = session.getCurrentUser();

        title("1. Search: >= 3 people, accessible, free 10:00-11:00");
        List<ResourceView> found = service.search(new SearchCriteria(3, null, true, slot(10, 11)));
        found.forEach(r -> System.out.println("  " + r));

        title("2. Book (Builder builds the Reservation, Book command validates + stores)");
        OperationResult booked = service.book(student, "R1", slot(10, 11), "Study group", "", 4);
        show("student books Room A 10-11", booked);
        String id = booked.getReservation().getId();

        title("3. Conflict blocking");
        show("faculty overlaps 10:30-11:30 ", service.book(faculty, "R1", slot(10, 30, 11, 30), "", "", 2));
        show("faculty adjacent 11:00-12:00 ", service.book(faculty, "R1", slot(11, 12), "", "", 2));
        show("outside hours 06:00-07:00    ", service.book(faculty, "R1", slot(6, 7), "", "", 2));
        show("maintenance Room B 15-16     ", service.book(faculty, "R2", slot(15, 16), "", "", 2));
        show("start == end                 ", service.book(faculty, "R1", slot(13, 13), "", "", 2));
        show("too many attendees (11 > 10) ", service.book(faculty, "R1", slot(13, 14), "", "", 11));

        title("4. Member 1 policies");
        show("student asks 3 hours         ", service.book(student, "R1", slot(14, 17), "", "", 2));
        show("student books lab (untrained)", service.book(student, "L1", slot(10, 11), "", "", 2));
        show("faculty books lab (trained)  ", service.book(faculty, "L1", slot(10, 11), "", "", 2));

        title("5. Modify, then Undo");
        show("move to 14:00-15:00          ", service.modify(student, id, ReservationChanges.none().withSlot(slot(14, 15))));
        show("undo                         ", service.undo(student));
        System.out.println("  slot is back at " + service.getRepository().findById(id).get().getSlot());

        title("6. Cancel, then Undo blocked by a conflict, then Undo succeeds");
        show("cancel                       ", service.cancel(student, id));
        OperationResult taker = service.book(faculty, "R1", slot(10, 11), "Took the slot", "", 2);
        show("faculty takes the freed slot ", taker);
        show("undo cancel (blocked)        ", service.undo(student));
        show("faculty cancels theirs       ", service.cancel(faculty, taker.getReservation().getId()));
        show("undo cancel (retry)          ", service.undo(student));

        title("7. History of the student (most recent first)");
        service.history(student).forEach(h -> System.out.println("  " + h));

        title("8. Final reservations");
        for (Reservation r : service.getRepository().findAll()) System.out.println("  " + r);
        session.logout();
    }
}
