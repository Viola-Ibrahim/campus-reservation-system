package test.java.com.campus.reservations;

import main.java.com.campus.reservations.command.CancelReservationCommand;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class CancelReservationCommandTest {

    private TestEnv env;
    private Reservation mine;

    @BeforeEach
    void setUp() {
        env = new TestEnv();
        mine = env.seed("EX-1", env.student, env.roomA, slot(10, 11));
    }

    private CancelReservationCommand cancel(String id) {
        return new CancelReservationCommand(env.ctx, env.student, id);
    }

    @Test @DisplayName("cancel frees the slot for others")
    void cancelFreesSlot() {
        assertFalse(env.book(env.student2, env.roomA, slot(10, 11)).isSuccess());
        assertTrue(cancel("EX-1").execute().isSuccess());
        assertEquals(ReservationStatus.CANCELLED, mine.getStatus());
        assertTrue(env.book(env.student2, env.roomA, slot(10, 11)).isSuccess());
    }

    @Test @DisplayName("the cancelled record stays queryable (for reports and waitlists)")
    void recordKept() {
        cancel("EX-1").execute();
        assertTrue(env.repo.findById("EX-1").isPresent());
        assertEquals(1, env.repo.findByUser("s1").size());
        assertTrue(env.repo.findActiveByResource("R1").isEmpty());
    }

    @Test @DisplayName("undo reactivates the reservation with its previous status")
    void undoRestoresStatus() {
        CancelReservationCommand cmd = cancel("EX-1");
        cmd.execute();
        assertTrue(cmd.undo().isSuccess());
        assertEquals(ReservationStatus.CONFIRMED, mine.getStatus());
    }

    @Test @DisplayName("a PENDING reservation comes back as PENDING, not CONFIRMED")
    void undoRestoresPending() {
        Reservation labBooking = env.seed("L-1", env.faculty, env.lab, slot(10, 11), ReservationStatus.PENDING);
        CancelReservationCommand cmd = new CancelReservationCommand(env.ctx, env.faculty, "L-1");
        assertTrue(cmd.execute().isSuccess());
        assertTrue(cmd.undo().isSuccess());
        assertEquals(ReservationStatus.PENDING, labBooking.getStatus());
    }

    @Test @DisplayName("undo is blocked if someone booked the slot after the cancellation")
    void undoBlockedByConflict() {
        CancelReservationCommand cmd = cancel("EX-1");
        cmd.execute();
        assertTrue(env.book(env.student2, env.roomA, slot(10, 11)).isSuccess());
        OperationResult undo = cmd.undo();
        assertFalse(undo.isSuccess());
        assertTrue(undo.getMessage().contains("Undo blocked"));
        assertEquals(ReservationStatus.CANCELLED, mine.getStatus());
    }

    @Test @DisplayName("undo is blocked when it would exceed the owner's active booking limit")
    void undoBlockedByLimit() {
        CancelReservationCommand cmd = cancel("EX-1");
        cmd.execute();
        env.seed("B-1", env.student, env.roomA, slot(11, 12));
        env.seed("B-2", env.student, env.roomA, slot(12, 13));
        OperationResult undo = cmd.undo();
        assertFalse(undo.isSuccess());
        assertTrue(undo.getMessage().contains("limit"));
        assertEquals(ReservationStatus.CANCELLED, mine.getStatus());
    }

    @Test @DisplayName("cannot cancel twice, or a checked-in / no-show reservation")
    void invalidStates() {
        assertTrue(cancel("EX-1").execute().isSuccess());
        assertFalse(cancel("EX-1").execute().isSuccess());
        env.seed("K-1", env.student, env.roomA, slot(12, 13), ReservationStatus.CHECKED_IN);
        env.seed("N-1", env.student, env.roomA, slot(13, 14), ReservationStatus.NO_SHOW);
        assertFalse(cancel("K-1").execute().isSuccess());
        assertFalse(cancel("N-1").execute().isSuccess());
    }

    @Test @DisplayName("unknown id and already-ended reservation are rejected")
    void notFoundAndEnded() {
        assertFalse(cancel("NOPE").execute().isSuccess());
        env.seed("OLD", env.student, env.roomA,
                new main.java.com.campus.reservations.model.TimeSlot(DAY.minusDays(2).atTime(10, 0), DAY.minusDays(2).atTime(11, 0)));
        assertTrue(cancel("OLD").execute().getMessage().contains("ended"));
    }

    @Test @DisplayName("only owner or admin may cancel")
    void authorization() {
        assertFalse(new CancelReservationCommand(env.ctx, env.student2, "EX-1").execute().isSuccess());
        assertEquals(ReservationStatus.CONFIRMED, mine.getStatus());
        assertTrue(new CancelReservationCommand(env.ctx, env.admin, "EX-1").execute().isSuccess());
    }

    @Test @DisplayName("undo is refused when the reservation is no longer cancelled or was removed")
    void undoGuards() {
        CancelReservationCommand cmd = cancel("EX-1");
        assertFalse(cmd.undo().isSuccess());
        cmd.execute();
        mine.changeStatus(ReservationStatus.CONFIRMED); // someone else (e.g. Member 4) already reactivated it
        assertFalse(cmd.undo().isSuccess());
        mine.changeStatus(ReservationStatus.CANCELLED);
        env.repo.remove("EX-1");
        assertFalse(cmd.undo().isSuccess());
    }
}
