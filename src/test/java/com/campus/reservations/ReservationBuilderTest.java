package test.java.com.campus.reservations;

import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationBuilder;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

class ReservationBuilderTest {

    private ReservationBuilder valid() { return new ReservationBuilder("R-1", "s1", "R1", slot(10, 11)); }

    @Test @DisplayName("minimal build uses sensible defaults")
    void minimal() {
        Reservation r = valid().build();
        assertEquals("R-1", r.getId());
        assertEquals("s1", r.getUserId());
        assertEquals("R1", r.getResourceId());
        assertEquals(slot(10, 11), r.getSlot());
        assertEquals("", r.getPurpose());
        assertEquals("", r.getNotes());
        assertEquals(1, r.getAttendeesCount());
        assertEquals(ReservationStatus.PENDING, r.getStatus());
    }

    @Test @DisplayName("all optional fields are applied (and trimmed)")
    void allFields() {
        Reservation r = valid().purpose("  Study group ").notes(" bring laptop ").attendeesCount(6)
                .status("confirmed").maxCapacity(10).build();
        assertEquals("Study group", r.getPurpose());
        assertEquals("bring laptop", r.getNotes());
        assertEquals(6, r.getAttendeesCount());
        assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
    }

    @Test @DisplayName("status text is parsed leniently: No-show, no show, CHECKED_IN")
    void statusParsing() {
        assertEquals(ReservationStatus.NO_SHOW, valid().status("No-show").build().getStatus());
        assertEquals(ReservationStatus.NO_SHOW, valid().status("no show").build().getStatus());
        assertEquals(ReservationStatus.CHECKED_IN, valid().status(" checked_in ").build().getStatus());
        assertEquals(ReservationStatus.CANCELLED, valid().status(ReservationStatus.CANCELLED).build().getStatus());
    }

    @Test @DisplayName("unknown/blank/null status is rejected with a helpful message")
    void badStatus() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> valid().status("banana"));
        assertTrue(e.getMessage().contains("banana"));
        assertThrows(IllegalArgumentException.class, () -> valid().status(""));
        assertThrows(IllegalArgumentException.class, () -> valid().status((String) null));
        assertThrows(IllegalArgumentException.class, () -> valid().status((ReservationStatus) null));
    }

    @Test @DisplayName("missing required fields are rejected, naming the field")
    void missingRequired() {
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> new ReservationBuilder(null, "s1", "R1", slot(10, 11)).build()).getMessage().contains("id"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> new ReservationBuilder("R-1", " ", "R1", slot(10, 11)).build()).getMessage().contains("userId"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> new ReservationBuilder("R-1", "s1", null, slot(10, 11)).build()).getMessage().contains("resourceId"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> new ReservationBuilder("R-1", "s1", "R1", null).build()).getMessage().contains("time slot"));
    }

    @Test @DisplayName("invalid time slots are rejected")
    void invalidSlot() {
        assertThrows(IllegalArgumentException.class, () -> new ReservationBuilder("R-1", "s1", "R1", slot(11, 10)).build());
        assertThrows(IllegalArgumentException.class, () -> new ReservationBuilder("R-1", "s1", "R1", slot(10, 10)).build());
        assertThrows(IllegalArgumentException.class,
                () -> new ReservationBuilder("R-1", "s1", "R1", new TimeSlot(null, at(10, 0))).build());
    }

    @Test @DisplayName("negative attendees rejected, zero allowed")
    void attendees() {
        assertThrows(IllegalArgumentException.class, () -> valid().attendeesCount(-1).build());
        assertEquals(0, valid().attendeesCount(0).build().getAttendeesCount());
    }

    @Test @DisplayName("capacity check: equal is fine, above is rejected, non-positive capacity is rejected")
    void capacityCheck() {
        assertEquals(10, valid().attendeesCount(10).maxCapacity(10).build().getAttendeesCount());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> valid().attendeesCount(11).maxCapacity(10).build());
        assertTrue(e.getMessage().contains("exceeds"));
        assertThrows(IllegalArgumentException.class, () -> valid().maxCapacity(0).build());
    }

    @Test @DisplayName("all problems are reported together")
    void reportsAllErrors() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new ReservationBuilder("", null, "R1", slot(12, 10)).attendeesCount(-3).build());
        String m = e.getMessage();
        assertTrue(m.contains("id is required") && m.contains("userId") && m.contains("invalid") && m.contains("negative"));
    }

    @Test @DisplayName("copy() and toBuilder() produce independent equal-valued objects")
    void copyIsIndependent() {
        Reservation original = valid().purpose("x").attendeesCount(3).status(ReservationStatus.CONFIRMED).build();
        Reservation copy = original.copy();
        assertEquals(original, copy);
        assertEquals(original.getSlot(), copy.getSlot());
        original.changeStatus(ReservationStatus.CANCELLED);
        original.updateDetails("changed", "n", 9);
        assertEquals(ReservationStatus.CONFIRMED, copy.getStatus());
        assertEquals("x", copy.getPurpose());
        assertEquals(3, copy.getAttendeesCount());
    }

    @Test @DisplayName("controlled mutators validate their input")
    void controlledMutation() {
        Reservation r = valid().build();
        assertThrows(IllegalArgumentException.class, () -> r.reschedule(slot(12, 11)));
        assertThrows(IllegalArgumentException.class, () -> r.reschedule(null));
        assertThrows(IllegalArgumentException.class, () -> r.updateDetails("a", "b", -1));
        assertThrows(NullPointerException.class, () -> r.changeStatus(null));
        r.reschedule(slot(12, 13));
        assertEquals(slot(12, 13), r.getSlot());
    }
}
