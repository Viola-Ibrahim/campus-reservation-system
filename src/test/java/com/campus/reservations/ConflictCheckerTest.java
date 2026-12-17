package test.java.com.campus.reservations;

import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.integration.stub.SimpleResource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.HashSet;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class ConflictCheckerTest {

    private TestEnv env;

    @BeforeEach
    void setUp() {
        env = new TestEnv();
        env.seed("EX-1", env.student, env.roomA, slot(10, 12)); // existing booking 10:00-12:00
    }

    private boolean free(TimeSlot s) { return env.checker.isFree(env.roomA, s, null); }

    @Test @DisplayName("free slot far from existing booking")
    void freeSlot() { assertTrue(free(slot(14, 15))); }

    @Test @DisplayName("exact overlap blocked")
    void exactOverlap() { assertFalse(free(slot(10, 12))); }

    @Test @DisplayName("start inside existing booking blocked")
    void startInside() { assertFalse(free(slot(11, 13))); }

    @Test @DisplayName("end inside existing booking blocked")
    void endInside() { assertFalse(free(slot(9, 11))); }

    @Test @DisplayName("slot containing the existing booking blocked")
    void containing() { assertFalse(free(slot(9, 13))); }

    @Test @DisplayName("slot contained in the existing booking blocked")
    void contained() { assertFalse(free(slot(10, 30, 11, 30))); }

    @Test @DisplayName("adjacent slots 08-10 and 12-13 are free")
    void adjacent() {
        assertTrue(free(slot(8, 10)));
        assertTrue(free(slot(12, 13)));
    }

    @Test @DisplayName("invalid intervals: start == end, start > end, nulls")
    void invalidIntervals() {
        assertFalse(free(slot(15, 15)));
        assertFalse(free(slot(16, 15)));
        assertFalse(free(null));
        assertFalse(free(new TimeSlot(null, at(15, 0))));
        assertTrue(env.checker.findConflict(env.roomA, slot(15, 15), null).get().contains("Invalid time slot"));
    }

    @Test @DisplayName("outside operating hours: before opening, after closing, entirely outside")
    void outsideOperatingHours() {
        assertFalse(free(slot(7, 9)));
        assertFalse(free(slot(19, 21)));
        assertFalse(free(slot(22, 23)));
        assertTrue(env.checker.findConflict(env.roomA, slot(7, 9), null).get().contains("operating hours"));
    }

    @Test @DisplayName("slots touching the opening/closing time exactly are allowed")
    void boundariesAllowed() {
        assertTrue(free(slot(8, 9)));
        assertTrue(free(slot(19, 20)));
    }

    @Test @DisplayName("a slot spanning midnight is rejected for a normal resource")
    void multiDaySlot() {
        assertFalse(free(new TimeSlot(at(19, 0), at(21, 0).plusDays(1))));
    }

    @Test @DisplayName("24h resource (00:00-00:00) accepts 23:00 -> next-day midnight")
    void twentyFourHourResource() {
        assertTrue(env.checker.isFree(env.hall, new TimeSlot(at(23, 0), at(0, 0).plusDays(1)), null));
        assertTrue(env.checker.isFree(env.hall, slot(0, 1), null));
        assertFalse(env.checker.isFree(env.hall, new TimeSlot(at(23, 0), at(1, 0).plusDays(1)), null));
    }

    @Test @DisplayName("misconfigured operating hours are reported, not silently accepted")
    void misconfiguredHours() {
        SimpleResource broken = new SimpleResource("X", "Broken", 5, true, new HashSet<String>(),
                LocalTime.of(18, 0), LocalTime.of(9, 0));
        Optional<String> reason = env.checker.findConflict(broken, slot(10, 11), null);
        assertTrue(reason.isPresent());
        SimpleResource none = new SimpleResource("Y", "NoHours", 5, true, new HashSet<String>(), null, null);
        assertTrue(env.checker.findConflict(none, slot(10, 11), null).isPresent());
    }

    @Test @DisplayName("maintenance window blocks overlapping slots, adjacent slots are fine")
    void maintenance() {
        assertFalse(env.checker.isFree(env.roomB, slot(15, 17), null));
        assertFalse(env.checker.isFree(env.roomB, slot(13, 15), null));
        assertFalse(env.checker.isFree(env.roomB, slot(14, 15), null));
        assertTrue(env.checker.isFree(env.roomB, slot(16, 17), null));
        assertTrue(env.checker.isFree(env.roomB, slot(12, 14), null));
        assertTrue(env.checker.findConflict(env.roomB, slot(15, 17), null).get().contains("maintenance"));
    }

    @Test @DisplayName("cancelled and no-show reservations do not block; pending/confirmed/checked-in do")
    void onlyActiveReservationsBlock() {
        env.seed("C-1", env.student, env.roomA, slot(14, 15), ReservationStatus.CANCELLED);
        env.seed("N-1", env.student, env.roomA, slot(15, 16), ReservationStatus.NO_SHOW);
        env.seed("P-1", env.student, env.roomA, slot(16, 17), ReservationStatus.PENDING);
        env.seed("K-1", env.student, env.roomA, slot(17, 18), ReservationStatus.CHECKED_IN);
        assertTrue(free(slot(14, 15)));
        assertTrue(free(slot(15, 16)));
        assertFalse(free(slot(16, 17)));
        assertFalse(free(slot(17, 18)));
    }

    @Test @DisplayName("reservations of other resources do not block")
    void otherResourceDoesNotBlock() {
        assertTrue(env.checker.isFree(env.hall, slot(10, 12), null));
    }

    @Test @DisplayName("Modify: the reservation being edited is ignored (can shift into its own old slot)")
    void modifyExcludesSelf() {
        assertFalse(env.checker.isFree(env.roomA, slot(11, 13), null));
        assertTrue(env.checker.isFree(env.roomA, slot(11, 13), "EX-1"));
    }

    @Test @DisplayName("excluding one reservation does not hide conflicts with others")
    void excludeOnlyHidesThatOne() {
        env.seed("EX-2", env.student2, env.roomA, slot(12, 14));
        assertFalse(env.checker.isFree(env.roomA, slot(11, 13), "EX-1"));
    }

    @Test @DisplayName("null resource is reported")
    void nullResource() {
        assertEquals("Resource not found", env.checker.findConflict(null, slot(10, 11), null).get());
    }
}
