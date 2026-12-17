package test.java.com.campus.member6;

import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full 6-member end-to-end integration test through {@link CampusSystemFacade}:
 * Member 1 (Singleton + Strategy), Member 2 (Composite + Factory Method),
 * Member 3 (Builder + Command/Undo), Member 4 (State + Chain of Responsibility),
 * Member 5 (Observer + FIFO Waitlist + CheckIn/NoShow), and Member 6 (Adapter + Decorator + Facade).
 */
class CampusFacadeIntegrationTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("CampusSystemFacade integrates all 6 members end-to-end including live FIFO Waitlist Observer notifications")
    void fullSixMemberIntegrationWorkflow() {
        CampusSystemFacade facade = CampusSystemFacade.createWithDemoData(CLOCK);
        LocalDate d = facade.getDefaultDemoDate();

        assertTrue(facade.isLoggedIn());
        assertEquals(6, facade.getAllBookableResources().size());
        assertEquals(2, facade.getPendingApprovals().size());
        assertEquals(3, facade.getAllWaitlistEntries().size());
        // Seeded No-Show on R-101 14-16 already triggered Member 5's Observer notification to TA Sara (WL-1)
        assertEquals(1, facade.getAllNotifications().size());
        assertEquals("t1", facade.getAllNotifications().get(0).getUserId());

        // Subscribe a custom WaitlistObserver to verify live notifications
        List<Notification> observed = new ArrayList<>();
        facade.addWaitlistObserver(observed::add);

        // 1. TA Sara claims her NOTIFIED waitlist slot WL-1 (R-101 14-16) -> books & marks WL-1 BOOKED
        assertTrue(facade.login("t1", "1234"));
        ApprovalDecision claimed = facade.claimNotifiedWaitlistEntry("WL-1", "TA office hours", "", 3);
        assertTrue(claimed.isApproved());
        WaitlistEntry wl1 = facade.getAllWaitlistEntries().stream()
                .filter(e -> e.getId().equals("WL-1")).findFirst().orElseThrow(AssertionError::new);
        assertEquals(WaitlistEntry.Status.BOOKED, wl1.getStatus());

        // 2. Faculty approves TA's Chemistry Lab safety review -> Admin approves final
        assertTrue(facade.login("f1", "1234"));
        String pendingLabId = facade.getApprovalsByStage(ApprovalStage.AWAITING_SAFETY_REVIEW)
                .get(0).getReservationId();
        ApprovalDecision afterSafety = facade.approveSafetyReview(pendingLabId, "Safety verified");
        assertEquals(ApprovalStage.AWAITING_ADMIN_APPROVAL, afterSafety.getStage());

        assertTrue(facade.login("a1", "admin"));
        ApprovalDecision afterAdmin = facade.approveFinal(pendingLabId, "Approved");
        assertTrue(afterAdmin.isApproved());
        assertEquals(LifecycleStatus.CONFIRMED, facade.getLifecycleStatus(pendingLabId));

        // 3. Admin cancels their confirmed L-101 14-16 booking -> FIFO waitlist notifies #1 (t1) via Observer!
        String adminLabBookingId = facade.getAllReservations().stream()
                .filter(r -> r.getResourceId().equals("L-101")
                        && r.getUserId().equals("a1")
                        && r.getSlot().equals(new TimeSlot(d.atTime(14, 0), d.atTime(16, 0))))
                .findFirst().orElseThrow(AssertionError::new).getId();

        assertTrue(facade.cancelViaLifecycle(adminLabBookingId, "Calibration moved").isSuccess());
        assertEquals(1, observed.size());
        assertEquals("t1", observed.get(0).getUserId());

        // 4. Student books Study Room B 15-16, another user joins waitlist, Student cancels via Command -> notifies Observer, then Undo works
        assertTrue(facade.login("s1", "1234"));
        TimeSlot s15_16 = new TimeSlot(d.atTime(15, 0), d.atTime(16, 0));
        ApprovalDecision newBook = facade.createReservation("R-102", s15_16, "Study", "", 2);
        assertTrue(newBook.isApproved());
        String newBookId = newBook.getRequest().getReservationId();

        assertTrue(facade.login("f1", "1234"));
        WaitlistEntry fWait = facade.joinWaitlist("R-102", s15_16);
        assertEquals(1, facade.getWaitlistPosition(fWait.getId()));

        assertTrue(facade.login("s1", "1234"));
        OperationResult cancelledByCmd = facade.cancelViaCommand(newBookId);
        assertTrue(cancelledByCmd.isSuccess());
        // Command cancel also triggered Member 5's Observer for f1!
        assertEquals(2, observed.size());
        assertEquals("f1", observed.get(1).getUserId());

        // Student can still undo their Command cancellation!
        OperationResult undone = facade.undoLastReservationAction();
        assertTrue(undone.isSuccess());
    }
}
