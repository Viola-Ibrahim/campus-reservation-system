package test.java.com.campus.reservations;

import main.java.com.campus.reservations.model.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class TimeSlotTest {

    @Test @DisplayName("valid only when start is strictly before end")
    void validity() {
        assertTrue(slot(10, 11).isValid());
        assertFalse(slot(10, 10).isValid());
        assertFalse(slot(11, 10).isValid());
        assertFalse(new TimeSlot(null, at(10, 0)).isValid());
        assertFalse(new TimeSlot(at(10, 0), null).isValid());
        assertFalse(new TimeSlot(null, null).isValid());
    }

    @Test @DisplayName("exact same interval overlaps")
    void exactOverlap() { assertTrue(slot(10, 11).overlaps(slot(10, 11))); }

    @Test @DisplayName("other starts inside this slot")
    void startInside() { assertTrue(slot(10, 12).overlaps(slot(11, 13))); }

    @Test @DisplayName("other ends inside this slot")
    void endInside() { assertTrue(slot(10, 12).overlaps(slot(9, 11))); }

    @Test @DisplayName("full containment in both directions")
    void containment() {
        assertTrue(slot(9, 13).overlaps(slot(10, 11)));
        assertTrue(slot(10, 11).overlaps(slot(9, 13)));
    }

    @Test @DisplayName("adjacent slots (10-11 and 11-12) do NOT overlap, in either direction")
    void adjacentDoesNotOverlap() {
        assertFalse(slot(10, 11).overlaps(slot(11, 12)));
        assertFalse(slot(11, 12).overlaps(slot(10, 11)));
    }

    @Test @DisplayName("one-minute overlap is detected")
    void oneMinuteOverlap() {
        assertTrue(slot(10, 0, 11, 1).overlaps(slot(11, 0, 12, 0)));
    }

    @Test @DisplayName("disjoint slots do not overlap")
    void disjoint() { assertFalse(slot(8, 9).overlaps(slot(15, 16))); }

    @Test @DisplayName("invalid slots and null never overlap")
    void invalidNeverOverlaps() {
        assertFalse(slot(10, 10).overlaps(slot(9, 12)));
        assertFalse(slot(9, 12).overlaps(slot(11, 10)));
        assertFalse(slot(9, 12).overlaps(null));
    }

    @Test @DisplayName("requested hours round up to whole hours")
    void requestedHours() {
        assertEquals(1, slot(10, 11).getRequestedHours());
        assertEquals(2, slot(10, 0, 11, 30).getRequestedHours());
        assertEquals(2, slot(10, 0, 11, 1).getRequestedHours());
        assertEquals(1, slot(10, 0, 10, 15).getRequestedHours());
        assertEquals(0, slot(11, 10).getRequestedHours());
    }

    @Test @DisplayName("equals/hashCode compare start and end")
    void equality() {
        assertEquals(slot(10, 11), slot(10, 11));
        assertEquals(slot(10, 11).hashCode(), slot(10, 11).hashCode());
        assertFalse(slot(10, 11).equals(slot(10, 12)));
    }
}
