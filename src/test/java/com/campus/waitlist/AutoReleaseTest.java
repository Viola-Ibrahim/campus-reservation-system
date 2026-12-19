package test.java.com.campus.waitlist;

import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import main.java.com.campus.waitlist.repository.InMemoryWaitlistRepository;
import main.java.com.campus.waitlist.service.CheckInService;
import main.java.com.campus.waitlist.service.NoShowService;
import main.java.com.campus.waitlist.service.NotificationService;
import main.java.com.campus.waitlist.service.WaitlistService;
import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import test.java.com.campus.reservations.TestEnv;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.slot;

/** Member 5: auto-release of confirmed bookings that were never checked in. */
class AutoReleaseTest {
    private static final Duration GRACE = Duration.ofMinutes(15);

    private MutableClock clock;
    private TestEnv env;
    private ApprovalWorkflowService approvals;
    private WaitlistService waitlists;
    private NoShowService noShows;
    private List<Notification> sent;

    @BeforeEach void setUp() {
        clock = new MutableClock("2026-12-17T08:00:00Z");
        env = new TestEnv();
        approvals = new ApprovalWorkflowService(env.repo, env.provider, clock);
        NotificationService notifications = new NotificationService(clock);
        sent = new ArrayList<>();
        notifications.addObserver(sent::add);
        waitlists = new WaitlistService(new InMemoryWaitlistRepository(), notifications, clock);
        waitlists.connectTo(approvals);
        noShows = new NoShowService(approvals, clock);
    }

    private Reservation confirmed(String id, main.java.com.campus.reservations.integration.stub.SimpleResource room,
                                  int startHour, int endHour) {
        Reservation r = env.seed(id, env.student, room, slot(startHour, endHour), ReservationStatus.CONFIRMED);
        approvals.submitForApproval(id, env.student);
        return r;
    }

    /** Moves the clock to the given time on the booking day. */
    private void clockAt(int hour, int minute) {
        java.time.Duration d = java.time.Duration.between(
                java.time.LocalDateTime.now(clock), TestEnv.at(hour, minute));
        clock.advance(d);
    }

    @Test @DisplayName("an overdue booking is released as NO_SHOW and the first waiting user is notified")
    void overdueBookingReleasedAndWaitlistNotified() {
        Reservation r = confirmed("RES-AR-1", env.roomA, 10, 11);
        WaitlistEntry waiting = waitlists.join("s2", "R1", slot(10, 11));

        clockAt(10, 16);
        List<TransitionResult> results = noShows.autoReleaseOverdue(env.admin, GRACE);

        assertEquals(1, results.size());
        assertTrue(results.get(0).isSuccess());
        assertEquals(ReservationStatus.NO_SHOW, r.getStatus());
        assertEquals(WaitlistEntry.Status.NOTIFIED, waiting.getStatus());
        assertEquals("s2", sent.get(0).getUserId());
    }

    @Test @DisplayName("nothing is released before the grace period is over")
    void notReleasedInsideGracePeriod() {
        Reservation r = confirmed("RES-AR-2", env.roomA, 10, 11);

        clockAt(10, 14);
        assertTrue(noShows.autoReleaseOverdue(env.admin, GRACE).isEmpty());
        assertEquals(ReservationStatus.CONFIRMED, r.getStatus());

        clockAt(10, 15);   // exactly at start + grace
        assertEquals(1, noShows.autoReleaseOverdue(env.admin, GRACE).size());
        assertEquals(ReservationStatus.NO_SHOW, r.getStatus());
    }

    @Test @DisplayName("checked-in, cancelled and future bookings are never auto-released")
    void onlyUncheckedConfirmedBookingsAreReleased() {
        Reservation checkedIn = confirmed("RES-AR-3", env.roomA, 10, 11);
        Reservation cancelled = confirmed("RES-AR-4", env.roomB, 10, 11);
        Reservation later = confirmed("RES-AR-5", env.roomA, 15, 16);
        assertTrue(new CheckInService(approvals).checkIn(checkedIn.getId(), env.student).isSuccess());
        assertTrue(approvals.cancel(cancelled.getId(), env.student, "no").isSuccess());

        clockAt(12, 0);
        assertTrue(noShows.autoReleaseOverdue(env.admin, GRACE).isEmpty());

        assertEquals(ReservationStatus.CHECKED_IN, checkedIn.getStatus());
        assertEquals(ReservationStatus.CANCELLED, cancelled.getStatus());
        assertEquals(ReservationStatus.CONFIRMED, later.getStatus());
    }

    @Test @DisplayName("running auto-release twice does not release anything twice")
    void idempotent() {
        confirmed("RES-AR-6", env.roomA, 10, 11);
        clockAt(11, 0);
        assertEquals(1, noShows.autoReleaseOverdue(env.admin, GRACE).size());
        assertTrue(noShows.autoReleaseOverdue(env.admin, GRACE).isEmpty());
    }

    @Test @DisplayName("only STAFF or ADMIN can run it; a student's attempt changes nothing")
    void studentCannotAutoRelease() {
        Reservation r = confirmed("RES-AR-7", env.roomA, 10, 11);
        clockAt(11, 0);

        List<TransitionResult> results = noShows.autoReleaseOverdue(env.student, GRACE);

        assertEquals(1, results.size());
        assertFalse(results.get(0).isSuccess());
        assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
        assertEquals(LifecycleStatus.CONFIRMED, approvals.getAllStatuses().get("RES-AR-7"));

        User staff = new User("st1", "Mona", "1234", Role.STAFF);
        assertTrue(noShows.autoReleaseOverdue(staff, GRACE).get(0).isSuccess());
    }

    @Test @DisplayName("invalid arguments are rejected")
    void invalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> noShows.autoReleaseOverdue(env.admin, Duration.ofMinutes(-1)));
        assertThrows(NullPointerException.class, () -> noShows.autoReleaseOverdue(env.admin, null));
    }
}
