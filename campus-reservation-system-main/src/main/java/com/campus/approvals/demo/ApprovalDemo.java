package main.java.com.campus.approvals.demo;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.SessionManager;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.PolicyFactory;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleEvent;
import main.java.com.campus.approvals.service.ApprovalInitialStatusResolver;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.catalog.service.CampusCatalogSeeder;
import main.java.com.campus.catalog.service.ResourceCatalogService;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.SequentialIdGenerator;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Runnable end-to-end scenarios for Member 4 (State + Chain of Responsibility):
 * instant vs. approval-based bookings, Lab Safety Review -> Admin Approval chain,
 * lifecycle state transitions (Pending -> Confirmed -> CheckedIn / Cancelled / NoShow / Rejected),
 * and live integration across Members 1, 2, and 3.
 */
public final class ApprovalDemo {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    private static TimeSlot slot(int startHour, int endHour) {
        return new TimeSlot(DAY.atTime(startHour, 0), DAY.atTime(endHour, 0));
    }

    private static void title(String text) {
        System.out.println("\n=== " + text + " ===");
    }

    public static void main(String[] args) {
        // Real Member 1 accounts
        SessionManager session = SessionManager.getInstance();
        session.login("a1", "admin");
        User admin = session.getCurrentUser();
        session.login("s1", "1234");
        User student = session.getCurrentUser();
        session.login("f1", "1234");
        User faculty = session.getCurrentUser();
        session.login("st1", "1234");
        User staff = session.getCurrentUser();

        // Trained TA booking a lab, and a trained Lab Safety Officer reviewing safety
        User trainedTa = new User("t1", "Sara", "1234", Role.TA);
        trainedTa.addTraining("LAB_SAFETY");

        // Real Member 2 Catalog + Real Member 3 ReservationService + Real Member 4 ApprovalWorkflowService
        ResourceCatalogService catalog = CampusCatalogSeeder.createSeededCatalog(admin);
        InMemoryReservationRepository repo = new InMemoryReservationRepository();
        ReservationService reservations = new ReservationService(
                catalog, repo, FIXED_CLOCK, PolicyFactory::forRole,
                new ApprovalInitialStatusResolver(), new SequentialIdGenerator());
        ApprovalWorkflowService approvals = new ApprovalWorkflowService(repo, catalog, FIXED_CLOCK);

        approvals.addTransitionListener((res, evt) ->
                System.out.println("  [Listener] " + res.getId() + " transitioned: " + evt));

        title("1. Instant Booking (Study Room R-101 -> InstantApprovalHandler)");
        ApprovalDecision studyDecision = approvals.bookAndSubmit(
                reservations, student, "R-101", slot(10, 11), "Group revision", "", 4);
        System.out.println("  Result: " + studyDecision);
        String studyId = studyDecision.getRequest().getReservationId();
        System.out.println("  Check-in -> " + approvals.checkIn(studyId, student));
        System.out.println("  Try cancel after check-in (blocked by CheckedInState) -> "
                + approvals.cancel(studyId, student, "Too late"));

        title("2. Large Meeting Hall (M-201 -> skips Lab Safety, goes directly to AdminApprovalHandler)");
        ApprovalDecision hallDecision = approvals.bookAndSubmit(
                reservations, faculty, "M-201", slot(12, 14), "Department seminar", "", 45);
        System.out.println("  Submitted : " + hallDecision);
        String hallId = hallDecision.getRequest().getReservationId();
        System.out.println("  Admin approves -> " + approvals.approveFinal(hallId, admin, "Hall reserved"));
        System.out.println("  Mark No-Show   -> " + approvals.markNoShow(hallId, staff, "No attendees arrived"));

        title("3. Lab Safety Review -> Admin Approval Chain (Chemistry Lab L-101)");
        ApprovalDecision labDecision = approvals.bookAndSubmit(
                reservations, trainedTa, "L-101", slot(10, 12), "Titration lab", "", 15);
        System.out.println("  Submitted           : " + labDecision);
        String labId = labDecision.getRequest().getReservationId();
        System.out.println("  Admin tries early   : " + approvals.approveFinal(labId, admin, "Skipping safety?"));
        System.out.println("  Faculty Safety OK   : " + approvals.approveSafetyReview(labId, faculty, "PPE verified"));
        System.out.println("  Admin Final OK      : " + approvals.approveFinal(labId, admin, "Lab schedule confirmed"));

        title("4. Rejection Flow & Immediate Slot Release (Chemistry Lab L-101 13-15)");
        ApprovalDecision rejectedLab = approvals.bookAndSubmit(
                reservations, trainedTa, "L-101", slot(13, 15), "High-heat test", "", 10);
        String rejId = rejectedLab.getRequest().getReservationId();
        System.out.println("  Submitted      : " + rejectedLab);
        System.out.println("  Safety rejects : " + approvals.rejectRequest(rejId, faculty, "Requires fume hood inspection"));
        System.out.println("  Slot freed? Admin books same slot 13-15 -> "
                + approvals.bookAndSubmit(reservations, admin, "L-101", slot(13, 15), "Inspection", "", 2));

        title("5. Pending Queue Summary & Audit Trail for " + labId);
        System.out.println("  Remaining pending requests: " + approvals.getPendingRequests().size());
        System.out.println("  Awaiting safety review    : " + approvals.getRequestsByStage(ApprovalStage.AWAITING_SAFETY_REVIEW).size());
        for (LifecycleEvent e : approvals.getAuditTrail(labId)) {
            System.out.println("  " + e);
        }

        session.logout();
    }
}
