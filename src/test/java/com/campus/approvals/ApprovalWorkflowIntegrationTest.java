package test.java.com.campus.approvals;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.PolicyFactory;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.service.ApprovalInitialStatusResolver;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.catalog.service.CampusCatalogSeeder;
import main.java.com.campus.catalog.service.ResourceCatalogService;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.SequentialIdGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Full 4-member integration test:
 * Member 1 (Accounts & Policies) + Member 2 (Real Composite/Factory Catalog)
 * + Member 3 (ReservationService & ConflictChecker) + Member 4 (Chain of Responsibility & State).
 */
class ApprovalWorkflowIntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    private User admin;
    private User student;
    private User trainedTa;
    private User faculty;
    private User staff;

    private ResourceCatalogService catalog;
    private InMemoryReservationRepository repo;
    private ReservationService reservations;
    private ApprovalWorkflowService approvals;

    private static TimeSlot slot(int startHour, int endHour) {
        return new TimeSlot(DAY.atTime(startHour, 0), DAY.atTime(endHour, 0));
    }

    @BeforeEach
    void setUp() {
        admin = new User("a1", "Admin", "admin", Role.ADMIN);
        admin.addTraining("LAB_SAFETY");
        student = new User("s1", "Ahmed", "1234", Role.STUDENT);
        trainedTa = new User("t1", "Sara", "1234", Role.TA);
        trainedTa.addTraining("LAB_SAFETY");
        faculty = new User("f1", "Dr. Omar", "1234", Role.FACULTY);
        faculty.addTraining("LAB_SAFETY");
        staff = new User("st1", "Mona", "1234", Role.STAFF);

        catalog = CampusCatalogSeeder.createSeededCatalog(admin);
        repo = new InMemoryReservationRepository();
        reservations = new ReservationService(catalog, repo, CLOCK, PolicyFactory::forRole,
                new ApprovalInitialStatusResolver(), new SequentialIdGenerator());
        approvals = new ApprovalWorkflowService(repo, catalog, CLOCK);
    }

    @Test
    @DisplayName("Full Lab Safety -> Admin approval flow enforces order and role permissions")
    void labWorkflowEnforcesOrderAndPermissions() {
        ApprovalDecision submit = approvals.bookAndSubmit(
                reservations, trainedTa, "L-101", slot(10, 12), "Lab session", "", 12);
        assertEquals(ApprovalStage.AWAITING_SAFETY_REVIEW, submit.getStage());
        String id = submit.getRequest().getReservationId();
        assertEquals(1, approvals.getRequestsByStage(ApprovalStage.AWAITING_SAFETY_REVIEW).size());

        // Student cannot approve safety review
        ApprovalDecision badSafety = approvals.approveSafetyReview(id, student, "I approve");
        assertEquals(ApprovalStage.AWAITING_SAFETY_REVIEW, badSafety.getStage());
        assertTrue(badSafety.getMessage().contains("Access denied"));

        // Admin cannot skip safety review
        ApprovalDecision earlyAdmin = approvals.approveFinal(id, admin, "Skip safety");
        assertEquals(ApprovalStage.AWAITING_SAFETY_REVIEW, earlyAdmin.getStage());
        assertTrue(earlyAdmin.getMessage().contains("safety review must be completed"));

        // Trained Faculty approves safety -> moves to AWAITING_ADMIN_APPROVAL
        ApprovalDecision safetyOk = approvals.approveSafetyReview(id, faculty, "Verified");
        assertEquals(ApprovalStage.AWAITING_ADMIN_APPROVAL, safetyOk.getStage());
        assertEquals(1, approvals.getRequestsByStage(ApprovalStage.AWAITING_ADMIN_APPROVAL).size());

        // Non-admin cannot grant final approval
        ApprovalDecision badFinal = approvals.approveFinal(id, faculty, "Approve");
        assertEquals(ApprovalStage.AWAITING_ADMIN_APPROVAL, badFinal.getStage());

        // Admin grants final approval -> CONFIRMED
        ApprovalDecision finalOk = approvals.approveFinal(id, admin, "Confirmed");
        assertTrue(finalOk.isApproved());
        assertEquals(LifecycleStatus.CONFIRMED, finalOk.getLifecycleStatus());
        assertEquals(ReservationStatus.CONFIRMED, repo.findById(id).orElseThrow(AssertionError::new).getStatus());
        assertEquals(0, approvals.getPendingRequests().size());
    }

    @Test
    @DisplayName("Requester cannot self-approve their own Lab Safety Review (non-ADMIN)")
    void cannotSelfApproveLabSafety() {
        ApprovalDecision submit = approvals.bookAndSubmit(
                reservations, faculty, "L-101", slot(10, 12), "Research", "", 4);
        String id = submit.getRequest().getReservationId();

        ApprovalDecision selfReview = approvals.approveSafetyReview(id, faculty, "Self ok");
        assertEquals(ApprovalStage.AWAITING_SAFETY_REVIEW, selfReview.getStage());
        assertTrue(selfReview.getMessage().contains("cannot self-approve"));
    }

    @Test
    @DisplayName("Rejecting or No-Show releases the time slot so another user can book it in Member 3")
    void rejectionAndNoShowReleaseSlots() {
        // 1. Rejection releases slot
        ApprovalDecision submit = approvals.bookAndSubmit(
                reservations, trainedTa, "L-101", slot(10, 12), "Chem test", "", 8);
        String id = submit.getRequest().getReservationId();

        // While PENDING, another booking on the same slot is blocked by Member 3's ConflictChecker
        ApprovalDecision blocked = approvals.bookAndSubmit(
                reservations, faculty, "L-101", slot(10, 12), "Overlap", "", 5);
        assertTrue(blocked.isRejected());

        // Safety reviewer rejects -> slot freed immediately
        ApprovalDecision rejected = approvals.rejectRequest(id, faculty, "Missing MSDS sheet");
        assertTrue(rejected.isRejected());
        assertEquals(LifecycleStatus.REJECTED, rejected.getLifecycleStatus());

        // Now Faculty can book that exact slot!
        ApprovalDecision rebooked = approvals.bookAndSubmit(
                reservations, faculty, "L-101", slot(10, 12), "Approved experiment", "", 5);
        assertEquals(ApprovalStage.AWAITING_SAFETY_REVIEW, rebooked.getStage());

        // 2. No-Show releases slot on an instant StudyRoom booking
        ApprovalDecision roomBook = approvals.bookAndSubmit(
                reservations, student, "R-101", slot(14, 15), "Study", "", 3);
        assertTrue(roomBook.isApproved());
        String roomId = roomBook.getRequest().getReservationId();

        // Student cannot mark no-show; Staff can
        assertFalse(approvals.markNoShow(roomId, student, "test").isSuccess());
        TransitionResult noShow = approvals.markNoShow(roomId, staff, "Did not show up");
        assertTrue(noShow.isSuccess());
        assertEquals(LifecycleStatus.NO_SHOW, noShow.getCurrentStatus());

        // Slot 14-15 is now free again!
        ApprovalDecision nextBook = approvals.bookAndSubmit(
                reservations, faculty, "R-101", slot(14, 15), "Office hours", "", 2);
        assertTrue(nextBook.isApproved());
    }

    @Test
    @DisplayName("Cancelling a pending request removes it from pending queue and frees slot")
    void cancelPendingRemovesFromQueue() {
        ApprovalDecision submit = approvals.bookAndSubmit(
                reservations, faculty, "M-201", slot(11, 13), "Faculty meeting", "", 55);
        String id = submit.getRequest().getReservationId();
        assertEquals(1, approvals.getPendingRequests().size());

        // Another user cannot cancel faculty's reservation
        assertFalse(approvals.cancel(id, student, "not mine").isSuccess());

        // Owner cancels -> removed from pending queue and status CANCELLED
        TransitionResult cancelled = approvals.cancel(id, faculty, "Postponed");
        assertTrue(cancelled.isSuccess());
        assertEquals(LifecycleStatus.CANCELLED, cancelled.getCurrentStatus());
        assertEquals(0, approvals.getPendingRequests().size());
        assertEquals(ApprovalStage.CANCELLED, approvals.getApprovalRequest(id).orElseThrow(AssertionError::new).getStage());
    }
}
