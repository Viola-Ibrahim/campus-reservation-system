package test.java.com.campus.approvals;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.LifecycleEvent;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.state.BookingLifecycleContext;
import main.java.com.campus.approvals.state.CancelledState;
import main.java.com.campus.approvals.state.CheckedInState;
import main.java.com.campus.approvals.state.ConfirmedState;
import main.java.com.campus.approvals.state.NoShowState;
import main.java.com.campus.approvals.state.PendingState;
import main.java.com.campus.approvals.state.RejectedState;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationBuilder;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BookingStateLifecycleTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

    private final User student = new User("s1", "Ahmed", "1234", Role.STUDENT);
    private final User staff = new User("st1", "Mona", "1234", Role.STAFF);
    private final User admin = new User("a1", "Admin", "admin", Role.ADMIN);

    private Reservation newReservation(String id, ReservationStatus initialStatus) {
        return new ReservationBuilder(id, student.getId(), "R-101",
                new TimeSlot(DAY.atTime(10, 0), DAY.atTime(11, 0)))
                .status(initialStatus)
                .build();
    }

    @Test
    @DisplayName("Pending -> Confirmed -> CheckedIn succeeds and blocks further transitions")
    void happyPathPendingToCheckedIn() {
        Reservation res = newReservation("RES-1", ReservationStatus.PENDING);
        BookingLifecycleContext ctx = new BookingLifecycleContext(res, CLOCK);

        assertTrue(ctx.getCurrentState() instanceof PendingState);
        assertFalse(ctx.checkIn(student).isSuccess());
        assertFalse(ctx.markNoShow(staff, "late").isSuccess());

        TransitionResult approved = ctx.approve(admin, "Looks good");
        assertTrue(approved.isSuccess());
        assertTrue(ctx.getCurrentState() instanceof ConfirmedState);
        assertEquals(ReservationStatus.CONFIRMED, res.getStatus());

        // Cannot approve or reject once confirmed
        assertFalse(ctx.approve(admin, "again").isSuccess());
        assertFalse(ctx.reject(admin, "changed mind").isSuccess());

        TransitionResult checkedIn = ctx.checkIn(student);
        assertTrue(checkedIn.isSuccess());
        assertTrue(ctx.getCurrentState() instanceof CheckedInState);
        assertEquals(ReservationStatus.CHECKED_IN, res.getStatus());
        assertTrue(ctx.isTerminal());

        // Terminal CheckedIn state blocks all transitions
        assertFalse(ctx.cancel(student, "leaving").isSuccess());
        assertFalse(ctx.markNoShow(staff, "wrong").isSuccess());
        assertEquals(3, ctx.getHistory().size()); // CREATED, APPROVE, CHECK_IN
    }

    @Test
    @DisplayName("Pending -> Rejected requires reason, marks REJECTED, and frees slot on Reservation")
    void pendingToRejectedFreesSlot() {
        Reservation res = newReservation("RES-2", ReservationStatus.PENDING);
        BookingLifecycleContext ctx = new BookingLifecycleContext(res, CLOCK);

        assertFalse(ctx.reject(admin, "  ").isSuccess());
        assertEquals(LifecycleStatus.PENDING, ctx.getStatus());

        TransitionResult rejected = ctx.reject(admin, "Safety hazard");
        assertTrue(rejected.isSuccess());
        assertTrue(ctx.getCurrentState() instanceof RejectedState);
        assertEquals(LifecycleStatus.REJECTED, ctx.getStatus());
        assertFalse(res.isActive()); // slot freed in Member 3 Reservation
        assertEquals(ReservationStatus.CANCELLED, res.getStatus());

        // Terminal state blocks approve/cancel
        assertFalse(ctx.approve(admin, "undo").isSuccess());
        assertFalse(ctx.cancel(student, "cancel").isSuccess());
    }

    @Test
    @DisplayName("Confirmed -> NoShow releases slot and notifies lifecycle listeners")
    void confirmedToNoShowNotifiesListeners() {
        Reservation res = newReservation("RES-3", ReservationStatus.CONFIRMED);
        BookingLifecycleContext ctx = new BookingLifecycleContext(res, CLOCK);

        List<LifecycleEvent> observed = new ArrayList<>();
        ctx.addListener((r, e) -> observed.add(e));

        TransitionResult noShow = ctx.markNoShow(staff, "15 min grace expired");
        assertTrue(noShow.isSuccess());
        assertTrue(ctx.getCurrentState() instanceof NoShowState);
        assertEquals(ReservationStatus.NO_SHOW, res.getStatus());
        assertFalse(res.isActive());
        assertEquals(1, observed.size());
        assertEquals(LifecycleStatus.NO_SHOW, observed.get(0).getToStatus());
        assertEquals("st1", observed.get(0).getActorId());

        // Terminal NoShow blocks check-in and cancel
        assertFalse(ctx.checkIn(student).isSuccess());
        assertFalse(ctx.cancel(student, "cancel").isSuccess());
    }

    @Test
    @DisplayName("Both Pending and Confirmed can transition to Cancelled (terminal)")
    void cancelFromPendingAndConfirmed() {
        Reservation pendingRes = newReservation("RES-4", ReservationStatus.PENDING);
        BookingLifecycleContext pendingCtx = new BookingLifecycleContext(pendingRes, CLOCK);
        assertTrue(pendingCtx.cancel(student, "Changed schedule").isSuccess());
        assertTrue(pendingCtx.getCurrentState() instanceof CancelledState);
        assertFalse(pendingRes.isActive());
        assertFalse(pendingCtx.approve(admin, "too late").isSuccess());

        Reservation confirmedRes = newReservation("RES-5", ReservationStatus.CONFIRMED);
        BookingLifecycleContext confirmedCtx = new BookingLifecycleContext(confirmedRes, CLOCK);
        assertTrue(confirmedCtx.cancel(student, "Not needed").isSuccess());
        assertTrue(confirmedCtx.getCurrentState() instanceof CancelledState);
        assertFalse(confirmedRes.isActive());
        assertFalse(confirmedCtx.checkIn(student).isSuccess());
    }
}
