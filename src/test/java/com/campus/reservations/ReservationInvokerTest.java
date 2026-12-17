package test.java.com.campus.reservations;

import main.java.com.campus.reservations.command.CancelReservationCommand;
import main.java.com.campus.reservations.command.ModifyReservationCommand;
import main.java.com.campus.reservations.command.ReservationChanges;
import main.java.com.campus.reservations.command.ReservationInvoker;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class ReservationInvokerTest {

    private TestEnv env;
    private ReservationInvoker invoker;

    @BeforeEach
    void setUp() {
        env = new TestEnv();
        invoker = new ReservationInvoker();
    }

    @Test @DisplayName("multi-step history is undone in LIFO order")
    void multiStepUndo() {
        String first = invoker.execute(env.bookCommand(env.student, env.roomA, slot(10, 11))).getReservation().getId();
        String second = invoker.execute(env.bookCommand(env.student, env.roomA, slot(12, 13))).getReservation().getId();
        assertTrue(invoker.execute(new ModifyReservationCommand(env.ctx, env.student, first,
                ReservationChanges.none().withSlot(slot(14, 15)))).isSuccess());
        assertTrue(invoker.execute(new CancelReservationCommand(env.ctx, env.student, second)).isSuccess());
        assertEquals(4, invoker.historySize());

        assertTrue(invoker.undoLast().isSuccess()); // un-cancel
        assertEquals(ReservationStatus.CONFIRMED, env.repo.findById(second).get().getStatus());
        assertTrue(invoker.undoLast().isSuccess()); // un-modify
        assertEquals(slot(10, 11), env.repo.findById(first).get().getSlot());
        assertTrue(invoker.undoLast().isSuccess()); // un-book second
        assertFalse(env.repo.findById(second).isPresent());
        assertTrue(invoker.undoLast().isSuccess()); // un-book first
        assertTrue(env.repo.findAll().isEmpty());
        assertFalse(invoker.canUndo());
    }

    @Test @DisplayName("undo on an empty history fails cleanly")
    void undoEmpty() {
        OperationResult result = invoker.undoLast();
        assertFalse(result.isSuccess());
        assertEquals("Nothing to undo", result.getMessage());
    }

    @Test @DisplayName("failed executions never enter the history")
    void failedNotRecorded() {
        env.seed("EX-1", env.student2, env.roomA, slot(10, 11));
        assertFalse(invoker.execute(env.bookCommand(env.student, env.roomA, slot(10, 11))).isSuccess());
        assertFalse(invoker.execute(new CancelReservationCommand(env.ctx, env.student, "NOPE")).isSuccess());
        assertEquals(0, invoker.historySize());
        assertFalse(invoker.canUndo());
        assertFalse(invoker.undoLast().isSuccess());
    }

    @Test @DisplayName("a failure in the middle leaves earlier history intact")
    void failureKeepsHistory() {
        invoker.execute(env.bookCommand(env.student, env.roomA, slot(10, 11)));
        invoker.execute(env.bookCommand(env.student2, env.roomA, slot(10, 11))); // conflicts
        assertEquals(1, invoker.historySize());
        assertTrue(invoker.undoLast().isSuccess());
    }

    @Test @DisplayName("blocked undo keeps the command on the stack; it succeeds after the conflict is gone")
    void blockedUndoStaysOnStack() {
        String id = invoker.execute(env.bookCommand(env.student, env.roomA, slot(10, 11))).getReservation().getId();
        invoker.execute(new CancelReservationCommand(env.ctx, env.student, id));
        Reservation taker = env.seed("TAKER", env.student2, env.roomA, slot(10, 11));

        OperationResult blocked = invoker.undoLast();
        assertFalse(blocked.isSuccess());
        assertEquals(2, invoker.historySize());
        assertEquals(ReservationStatus.CANCELLED, env.repo.findById(id).get().getStatus());

        env.repo.remove(taker.getId());
        assertTrue(invoker.undoLast().isSuccess());
        assertEquals(ReservationStatus.CONFIRMED, env.repo.findById(id).get().getStatus());
        assertEquals(1, invoker.historySize());
    }

    @Test @DisplayName("discardLast drops a permanently blocked undo so earlier commands are reachable")
    void discardLast() {
        String id = invoker.execute(env.bookCommand(env.student, env.roomA, slot(10, 11))).getReservation().getId();
        invoker.execute(new CancelReservationCommand(env.ctx, env.student, id));
        env.seed("TAKER", env.student2, env.roomA, slot(10, 11));
        assertFalse(invoker.undoLast().isSuccess());
        assertTrue(invoker.discardLast());
        assertEquals(1, invoker.historySize());
        assertFalse(new ReservationInvoker().discardLast());
    }

    @Test @DisplayName("history is bounded: the oldest commands are dropped")
    void boundedHistory() {
        ReservationInvoker small = new ReservationInvoker(2);
        small.execute(env.bookCommand(env.faculty, env.roomA, slot(8, 9)));
        small.execute(env.bookCommand(env.faculty, env.roomA, slot(9, 10)));
        small.execute(env.bookCommand(env.faculty, env.roomA, slot(10, 11)));
        assertEquals(2, small.historySize());
        assertTrue(small.undoLast().isSuccess());
        assertTrue(small.undoLast().isSuccess());
        assertFalse(small.undoLast().isSuccess());
        assertEquals(1, env.repo.findAll().size()); // the oldest booking can no longer be undone
        assertThrows(IllegalArgumentException.class, () -> new ReservationInvoker(0));
    }

    @Test @DisplayName("describeHistory lists the most recent command first; clear empties it")
    void describeAndClear() {
        String id = invoker.execute(env.bookCommand(env.student, env.roomA, slot(10, 11))).getReservation().getId();
        invoker.execute(new CancelReservationCommand(env.ctx, env.student, id));
        assertTrue(invoker.describeHistory().get(0).startsWith("Cancel"));
        assertTrue(invoker.describeHistory().get(1).startsWith("Book"));
        invoker.clear();
        assertEquals(0, invoker.historySize());
    }

    @Test @DisplayName("null command is rejected without exception")
    void nullCommand() {
        assertFalse(invoker.execute(null).isSuccess());
    }
}
