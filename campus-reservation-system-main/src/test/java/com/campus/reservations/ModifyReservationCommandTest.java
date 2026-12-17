package test.java.com.campus.reservations;

import main.java.com.campus.reservations.command.ModifyReservationCommand;
import main.java.com.campus.reservations.command.ReservationChanges;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class ModifyReservationCommandTest {

    private TestEnv env;
    private Reservation mine;

    @BeforeEach
    void setUp() {
        env = new TestEnv();
        mine = env.seed("EX-1", env.student, env.roomA, slot(10, 11));
    }

    private ModifyReservationCommand modify(String id, ReservationChanges changes) {
        return new ModifyReservationCommand(env.ctx, env.student, id, changes);
    }

    @Test @DisplayName("moves the reservation to a free slot; undo restores the old slot")
    void moveAndUndo() {
        ModifyReservationCommand cmd = modify("EX-1", ReservationChanges.none().withSlot(slot(14, 15)));
        assertTrue(cmd.execute().isSuccess());
        assertEquals(slot(14, 15), mine.getSlot());
        assertTrue(cmd.undo().isSuccess());
        assertEquals(slot(10, 11), mine.getSlot());
    }

    @Test @DisplayName("modification into a conflicting slot is rejected and nothing changes")
    void conflictRejected() {
        env.seed("OTHER", env.student2, env.roomA, slot(14, 15));
        OperationResult result = modify("EX-1", ReservationChanges.none().withSlot(slot(14, 15))).execute();
        assertFalse(result.isSuccess());
        assertEquals(slot(10, 11), mine.getSlot());
    }

    @Test @DisplayName("the booking being edited does not conflict with itself (shift by 30 minutes)")
    void excludesSelf() {
        env.repo.remove("EX-1");
        mine = env.seed("EX-1", env.student, env.roomA, slot(10, 12));
        OperationResult result = modify("EX-1", ReservationChanges.none().withSlot(slot(10, 30, 12, 30))).execute();
        assertTrue(result.isSuccess());
        assertEquals(slot(10, 30, 12, 30), mine.getSlot());
    }

    @Test @DisplayName("details-only change and its undo")
    void detailsOnly() {
        ModifyReservationCommand cmd = modify("EX-1",
                ReservationChanges.none().withPurpose("Exam revision").withNotes("quiet please").withAttendeesCount(5));
        assertTrue(cmd.execute().isSuccess());
        assertEquals("Exam revision", mine.getPurpose());
        assertEquals(5, mine.getAttendeesCount());
        assertEquals(slot(10, 11), mine.getSlot());
        assertTrue(cmd.undo().isSuccess());
        assertEquals("", mine.getPurpose());
        assertEquals("", mine.getNotes());
        assertEquals(1, mine.getAttendeesCount());
    }

    @Test @DisplayName("slot and details together, status is preserved")
    void slotAndDetails() {
        mine.changeStatus(ReservationStatus.PENDING);
        assertTrue(modify("EX-1", ReservationChanges.none().withSlot(slot(16, 17)).withPurpose("P")).execute().isSuccess());
        assertEquals(ReservationStatus.PENDING, mine.getStatus());
        assertEquals("P", mine.getPurpose());
    }

    @Test @DisplayName("policy applies to the new slot (student cannot stretch to 3 hours)")
    void policyOnNewSlot() {
        OperationResult result = modify("EX-1", ReservationChanges.none().withSlot(slot(10, 13))).execute();
        assertFalse(result.isSuccess());
        assertTrue(result.getMessage().contains("2 hours"));
    }

    @Test @DisplayName("maintenance, operating hours and the past are rejected for the new slot")
    void newSlotRules() {
        env.seed("B-1", env.student, env.roomB, slot(10, 11));
        assertFalse(modify("B-1", ReservationChanges.none().withSlot(slot(14, 15))).execute().isSuccess());
        assertFalse(modify("EX-1", ReservationChanges.none().withSlot(slot(6, 7))).execute().isSuccess());
        OperationResult past = modify("EX-1", ReservationChanges.none().withSlot(
                new main.java.com.campus.reservations.model.TimeSlot(DAY.minusDays(2).atTime(10, 0), DAY.minusDays(2).atTime(11, 0)))).execute();
        assertFalse(past.isSuccess());
        assertTrue(past.getMessage().contains("past"));
        assertEquals(slot(10, 11), mine.getSlot());
    }

    @Test @DisplayName("invalid new slot (start == end) is rejected")
    void invalidNewSlot() {
        assertFalse(modify("EX-1", ReservationChanges.none().withSlot(slot(12, 12))).execute().isSuccess());
    }

    @Test @DisplayName("attendees above capacity are rejected")
    void attendeesCapacity() {
        env.seed("B-1", env.student, env.roomB, slot(10, 11));
        assertFalse(modify("B-1", ReservationChanges.none().withAttendeesCount(5)).execute().isSuccess());
        assertTrue(modify("B-1", ReservationChanges.none().withAttendeesCount(4)).execute().isSuccess());
    }

    @Test @DisplayName("only owner or admin may modify")
    void authorization() {
        ReservationChanges move = ReservationChanges.none().withSlot(slot(14, 15));
        OperationResult stranger = new ModifyReservationCommand(env.ctx, env.student2, "EX-1", move).execute();
        assertFalse(stranger.isSuccess());
        assertTrue(stranger.getMessage().contains("owner"));
        assertTrue(new ModifyReservationCommand(env.ctx, env.admin, "EX-1", move).execute().isSuccess());
    }

    @Test @DisplayName("unknown, cancelled, no-show and already-ended reservations cannot be modified")
    void notModifiable() {
        ReservationChanges move = ReservationChanges.none().withSlot(slot(14, 15));
        assertFalse(modify("NOPE", move).execute().isSuccess());
        env.seed("C-1", env.student, env.roomA, slot(12, 13), ReservationStatus.CANCELLED);
        env.seed("N-1", env.student, env.roomA, slot(13, 14), ReservationStatus.NO_SHOW);
        assertFalse(modify("C-1", move).execute().isSuccess());
        assertFalse(modify("N-1", move).execute().isSuccess());
        env.seed("OLD", env.student, env.roomA,
                new main.java.com.campus.reservations.model.TimeSlot(DAY.minusDays(2).atTime(10, 0), DAY.minusDays(2).atTime(11, 0)));
        assertTrue(modify("OLD", move).execute().getMessage().contains("ended"));
    }

    @Test @DisplayName("empty or identical changes are rejected (so history is not polluted)")
    void noEffectiveChange() {
        assertFalse(modify("EX-1", ReservationChanges.none()).execute().isSuccess());
        assertFalse(modify("EX-1", ReservationChanges.none().withSlot(slot(10, 11))).execute().isSuccess());
    }

    @Test @DisplayName("undo is blocked when somebody took the old slot meanwhile; state stays unchanged")
    void undoBlockedByConflict() {
        ModifyReservationCommand cmd = modify("EX-1", ReservationChanges.none().withSlot(slot(14, 15)));
        assertTrue(cmd.execute().isSuccess());
        env.seed("OTHER", env.student2, env.roomA, slot(10, 11));
        OperationResult undo = cmd.undo();
        assertFalse(undo.isSuccess());
        assertTrue(undo.getMessage().contains("Undo blocked"));
        assertEquals(slot(14, 15), mine.getSlot());
        env.repo.remove("OTHER");
        assertTrue(cmd.undo().isSuccess()); // blocked undo can be retried once the conflict is gone
        assertEquals(slot(10, 11), mine.getSlot());
    }

    @Test @DisplayName("undo is refused if the reservation was changed again or removed")
    void undoRefusedAfterFurtherChanges() {
        ModifyReservationCommand cmd = modify("EX-1", ReservationChanges.none().withSlot(slot(14, 15)));
        cmd.execute();
        mine.reschedule(slot(16, 17));
        assertFalse(cmd.undo().isSuccess());
        env.repo.remove("EX-1");
        assertFalse(cmd.undo().isSuccess());
    }

    @Test @DisplayName("undo before execute and double execute are refused")
    void lifecycleGuards() {
        ModifyReservationCommand cmd = modify("EX-1", ReservationChanges.none().withPurpose("a"));
        assertFalse(cmd.undo().isSuccess());
        assertTrue(cmd.execute().isSuccess());
        assertFalse(cmd.execute().isSuccess());
    }
}
