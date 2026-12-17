package test.java.com.campus.reservations;

import main.java.com.campus.reservations.command.BookReservationCommand;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationBuilder;
import main.java.com.campus.reservations.model.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class BookReservationCommandTest {

    private TestEnv env;

    @BeforeEach
    void setUp() { env = new TestEnv(); }

    @Test @DisplayName("execute stores the reservation")
    void executeStores() {
        BookReservationCommand cmd = env.bookCommand(env.student, env.roomA, slot(10, 11));
        OperationResult result = cmd.execute();
        assertTrue(result.isSuccess());
        assertEquals(1, env.repo.findAll().size());
        assertEquals(ReservationStatus.CONFIRMED, result.getReservation().getStatus());
        assertTrue(cmd.getDescription().contains("Study Room A"));
    }

    @Test @DisplayName("undo removes the reservation and frees the slot")
    void undoRemoves() {
        BookReservationCommand cmd = env.bookCommand(env.student, env.roomA, slot(10, 11));
        cmd.execute();
        OperationResult undo = cmd.undo();
        assertTrue(undo.isSuccess());
        assertTrue(env.repo.findAll().isEmpty());
        assertTrue(env.book(env.student2, env.roomA, slot(10, 11)).isSuccess());
    }

    @Test @DisplayName("overlapping booking is rejected and nothing is stored")
    void conflictRejected() {
        env.seed("EX-1", env.student2, env.roomA, slot(10, 12));
        OperationResult result = env.book(env.student, env.roomA, slot(11, 12));
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("already booked"));
        assertEquals(1, env.repo.findAll().size());
    }

    @Test @DisplayName("adjacent booking is accepted")
    void adjacentAccepted() {
        env.seed("EX-1", env.student2, env.roomA, slot(10, 11));
        assertTrue(env.book(env.student, env.roomA, slot(11, 12)).isSuccess());
    }

    @Test @DisplayName("outside operating hours / maintenance are rejected, invalid slot cannot even be built")
    void availabilityRules() {
        assertFalse(env.book(env.student, env.roomA, slot(6, 7)).isSuccess());
        assertFalse(env.book(env.student, env.roomB, slot(15, 16)).isSuccess());
        assertThrows(IllegalArgumentException.class, () -> env.book(env.student, env.roomA, slot(11, 10))); // Builder refuses start >= end
        assertTrue(env.repo.findAll().isEmpty());
    }

    @Test @DisplayName("slot in the past is rejected")
    void pastRejected() {
        OperationResult result = env.book(env.student, env.roomA, new main.java.com.campus.reservations.model.TimeSlot(
                DAY.minusDays(2).atTime(10, 0), DAY.minusDays(2).atTime(11, 0)));
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("past"));
    }

    @Test @DisplayName("Member 1 policy: student cannot book 3 hours, but faculty can")
    void policyHours() {
        OperationResult student = env.book(env.student, env.roomA, slot(10, 13));
        assertFalse(student.isSuccess());
        assertTrue(student.getMessage().contains("2 hours"));
        assertTrue(env.book(env.faculty, env.roomA, slot(10, 13)).isSuccess());
    }

    @Test @DisplayName("a 90-minute booking counts as 2 hours for the policy")
    void ninetyMinutes() {
        assertTrue(env.book(env.student, env.roomA, slot(10, 0, 11, 30)).isSuccess());
        assertFalse(env.book(env.student2, env.roomA, slot(12, 0, 14, 1)).isSuccess());
    }

    @Test @DisplayName("Member 1 policy: lab needs LAB_SAFETY training")
    void policyTraining() {
        OperationResult untrained = env.book(env.student, env.lab, slot(10, 11));
        assertFalse(untrained.isSuccess());
        assertTrue(untrained.getMessage().contains("LAB_SAFETY"));
        assertTrue(env.book(env.faculty, env.lab, slot(10, 11)).isSuccess());
    }

    @Test @DisplayName("Member 1 policy: active booking limit (student max 2)")
    void activeLimit() {
        assertTrue(env.book(env.student, env.roomA, slot(10, 11)).isSuccess());
        assertTrue(env.book(env.student, env.roomA, slot(11, 12)).isSuccess());
        OperationResult third = env.book(env.student, env.roomA, slot(12, 13));
        assertFalse(third.isSuccess());
        assertTrue(third.getMessage().contains("limit"));
    }

    @Test @DisplayName("cancelled bookings do not count against the active limit")
    void cancelledDoesNotCount() {
        env.seed("C-1", env.student, env.roomA, slot(8, 9), ReservationStatus.CANCELLED);
        env.seed("C-2", env.student, env.roomA, slot(9, 10), ReservationStatus.CANCELLED);
        assertTrue(env.book(env.student, env.roomA, slot(10, 11)).isSuccess());
    }

    @Test @DisplayName("more attendees than capacity is rejected even if the builder was not told the capacity")
    void capacityEnforced() {
        Reservation tooMany = new ReservationBuilder("X-1", "s1", "R1", slot(10, 11))
                .attendeesCount(50).status(ReservationStatus.CONFIRMED).build();
        OperationResult result = new BookReservationCommand(env.ctx, env.student, env.roomA, tooMany).execute();
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("capacity"));
    }

    @Test @DisplayName("cannot book for somebody else unless admin")
    void onBehalfOf() {
        Reservation forOther = env.candidate(env.student2, env.roomA, slot(10, 11), ReservationStatus.CONFIRMED);
        assertFalse(new BookReservationCommand(env.ctx, env.student, env.roomA, forOther).execute().isSuccess());
        Reservation forOther2 = env.candidate(env.student2, env.roomA, slot(10, 11), ReservationStatus.CONFIRMED);
        assertTrue(new BookReservationCommand(env.ctx, env.admin, env.roomA, forOther2).execute().isSuccess());
    }

    @Test @DisplayName("candidate for another resource, duplicate id and inactive status are rejected")
    void sanityChecks() {
        Reservation wrongResource = env.candidate(env.student, env.roomB, slot(10, 11), ReservationStatus.CONFIRMED);
        assertFalse(new BookReservationCommand(env.ctx, env.student, env.roomA, wrongResource).execute().isSuccess());

        env.seed("DUP", env.student, env.roomA, slot(8, 9));
        Reservation dup = new ReservationBuilder("DUP", "s1", "R1", slot(10, 11)).status(ReservationStatus.CONFIRMED).build();
        assertFalse(new BookReservationCommand(env.ctx, env.student, env.roomA, dup).execute().isSuccess());

        Reservation cancelled = env.candidate(env.student, env.roomA, slot(10, 11), ReservationStatus.CANCELLED);
        assertFalse(new BookReservationCommand(env.ctx, env.student, env.roomA, cancelled).execute().isSuccess());
    }

    @Test @DisplayName("execute twice, undo before execute, undo twice are all refused")
    void lifecycleGuards() {
        BookReservationCommand cmd = env.bookCommand(env.student, env.roomA, slot(10, 11));
        assertFalse(cmd.undo().isSuccess());
        assertTrue(cmd.execute().isSuccess());
        assertFalse(cmd.execute().isSuccess());
        assertEquals(1, env.repo.findAll().size());
        assertTrue(cmd.undo().isSuccess());
        assertFalse(cmd.undo().isSuccess());
    }

    @Test @DisplayName("a failed execute cannot be undone")
    void failedExecuteNotUndoable() {
        env.seed("EX-1", env.student2, env.roomA, slot(10, 11));
        BookReservationCommand cmd = env.bookCommand(env.student, env.roomA, slot(10, 11));
        assertFalse(cmd.execute().isSuccess());
        assertFalse(cmd.undo().isSuccess());
        assertEquals(1, env.repo.findAll().size());
    }

    @Test @DisplayName("undo is refused once the reservation moved on (e.g. checked in)")
    void undoRefusedAfterStatusChange() {
        BookReservationCommand cmd = env.bookCommand(env.student, env.roomA, slot(10, 11));
        String id = cmd.execute().getReservation().getId();
        env.repo.findById(id).get().changeStatus(ReservationStatus.CHECKED_IN);
        OperationResult undo = cmd.undo();
        assertFalse(undo.isSuccess());
        assertTrue(env.repo.findById(id).isPresent());
    }

    @Test @DisplayName("undo is refused if the reservation was already removed")
    void undoRefusedWhenGone() {
        BookReservationCommand cmd = env.bookCommand(env.student, env.roomA, slot(10, 11));
        String id = cmd.execute().getReservation().getId();
        env.repo.remove(id);
        assertFalse(cmd.undo().isSuccess());
    }

    @Test @DisplayName("the result holds a snapshot: changing it does not change the stored reservation")
    void resultIsSnapshot() {
        OperationResult result = env.book(env.student, env.roomA, slot(10, 11));
        result.getReservation().changeStatus(ReservationStatus.CANCELLED);
        assertEquals(ReservationStatus.CONFIRMED, env.repo.findById(result.getReservation().getId()).get().getStatus());
    }
}
