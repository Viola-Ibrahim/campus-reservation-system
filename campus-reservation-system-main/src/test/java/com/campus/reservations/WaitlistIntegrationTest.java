package test.java.com.campus.reservations;

import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import main.java.com.campus.waitlist.repository.InMemoryWaitlistRepository;
import main.java.com.campus.waitlist.service.CheckInService;
import main.java.com.campus.waitlist.service.NoShowService;
import main.java.com.campus.waitlist.service.NotificationService;
import main.java.com.campus.waitlist.service.WaitlistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

/** Integration tests: Member 1 users, Member 2 resource catalog, Member 3 repository,
 * Member 4 lifecycle, and Member 5 waitlist/notifications. */
class WaitlistIntegrationTest {
    private TestEnv env;
    private ApprovalWorkflowService approvals;
    private WaitlistService waitlists;
    private List<Notification> sent;

    @BeforeEach void setUp() {
        env = new TestEnv();
        approvals = new ApprovalWorkflowService(env.repo, env.provider, CLOCK);
        NotificationService notifications = new NotificationService(CLOCK);
        sent = new ArrayList<>();
        notifications.addObserver(sent::add);
        waitlists = new WaitlistService(new InMemoryWaitlistRepository(), notifications, CLOCK);
        waitlists.connectTo(approvals);
    }

    private Reservation confirmedBooking(String id) {
        Reservation reservation = env.seed(id, env.student, env.roomA, slot(10, 11), ReservationStatus.CONFIRMED);
        ApprovalDecision decision = approvals.submitForApproval(id, env.student);
        assertNotNull(decision);
        return reservation;
    }

    @Test @DisplayName("oldest matching user is notified when a booking is cancelled")
    void fifoNotificationAfterCancellation() {
        Reservation booking = confirmedBooking("RES-WAIT-1");
        WaitlistEntry first = waitlists.join(env.student2.getId(), "R1", slot(10, 11));
        WaitlistEntry second = waitlists.join("s3", "R1", slot(10, 11));

        TransitionResult result = approvals.cancel(booking.getId(), env.student, "No longer needed");

        assertTrue(result.isSuccess());
        assertEquals(1, sent.size());
        assertEquals(env.student2.getId(), sent.get(0).getUserId());
        assertEquals(WaitlistEntry.Status.NOTIFIED, first.getStatus());
        assertEquals(WaitlistEntry.Status.WAITING, second.getStatus());
    }

    @Test @DisplayName("a different resource or time slot is not notified")
    void onlyMatchingSlotGetsNotification() {
        Reservation booking = confirmedBooking("RES-WAIT-2");
        waitlists.join("s3", "R1", slot(11, 12));
        waitlists.join("s4", "R2", slot(10, 11));

        approvals.cancel(booking.getId(), env.student, "Release room");

        assertTrue(sent.isEmpty());
    }

    @Test @DisplayName("check-in uses Member 4 lifecycle and keeps the reservation active")
    void checkInUsesLifecycle() {
        Reservation booking = confirmedBooking("RES-WAIT-3");
        CheckInService checkIn = new CheckInService(approvals);

        TransitionResult result = checkIn.checkIn(booking.getId(), env.student);

        assertTrue(result.isSuccess());
        assertEquals(ReservationStatus.CHECKED_IN, booking.getStatus());
        assertTrue(sent.isEmpty());
    }

    @Test @DisplayName("no-show releases the slot and notifies the first waiting user")
    void noShowReleasesSlot() {
        Reservation booking = confirmedBooking("RES-WAIT-4");
        WaitlistEntry first = waitlists.join("s5", "R1", slot(10, 11));
        NoShowService noShow = new NoShowService(approvals);

        // Only STAFF or ADMIN may record a no-show in Member 4's lifecycle rules.
        TransitionResult result = noShow.markNoShow(booking.getId(), env.admin, "Did not arrive");

        assertTrue(result.isSuccess());
        assertEquals(ReservationStatus.NO_SHOW, booking.getStatus());
        assertEquals(1, sent.size());
        assertEquals("s5", sent.get(0).getUserId());
        assertEquals(WaitlistEntry.Status.NOTIFIED, first.getStatus());
    }
}
