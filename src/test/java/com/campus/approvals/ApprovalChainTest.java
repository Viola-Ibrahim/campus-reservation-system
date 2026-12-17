package test.java.com.campus.approvals;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.chain.AdminApprovalHandler;
import main.java.com.campus.approvals.chain.ApprovalHandler;
import main.java.com.campus.approvals.chain.InstantApprovalHandler;
import main.java.com.campus.approvals.chain.LabSafetyReviewHandler;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.approvals.state.BookingLifecycleContext;
import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.factory.LaboratoryFactory;
import main.java.com.campus.catalog.factory.MeetingSpaceFactory;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.factory.StudyRoomFactory;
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

import static org.junit.jupiter.api.Assertions.*;

class ApprovalChainTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);
    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

    private final BookableResource studyRoom = new StudyRoomFactory()
            .create(ResourceSpec.of("R-1", "Study Room 1").capacity(6));
    private final BookableResource largeHall = new MeetingSpaceFactory()
            .create(ResourceSpec.of("M-1", "Main Hall").capacity(80));
    private final BookableResource chemLab = new LaboratoryFactory()
            .create(ResourceSpec.of("L-1", "Chem Lab").capacity(20).safetyLevel("BSL-2"));

    private final User untrainedStudent = new User("s1", "Ahmed", "1234", Role.STUDENT);
    private final User trainedTa = trained(new User("t1", "Sara", "1234", Role.TA));
    private final User safetyFaculty = trained(new User("f1", "Dr. Omar", "1234", Role.FACULTY));
    private final User admin = trained(new User("a1", "Admin", "admin", Role.ADMIN));

    private static User trained(User u) {
        u.addTraining("LAB_SAFETY");
        return u;
    }

    private BookingLifecycleContext lifecycleFor(String id, User user, BookableResource res) {
        Reservation r = new ReservationBuilder(id, user.getId(), res.getId(),
                new TimeSlot(DAY.atTime(10, 0), DAY.atTime(11, 0)))
                .status(ReservationStatus.PENDING)
                .build();
        return new BookingLifecycleContext(r, CLOCK);
    }

    @Test
    @DisplayName("InstantApprovalHandler approves immediate resources without forwarding")
    void instantResourceAutoApproved() {
        ApprovalHandler chain = ApprovalWorkflowService.buildDefaultChain();
        BookingLifecycleContext ctx = lifecycleFor("RES-1", untrainedStudent, studyRoom);
        ApprovalRequest req = new ApprovalRequest("RES-1", untrainedStudent, studyRoom);

        ApprovalDecision decision = chain.handle(req, ctx);

        assertTrue(decision.isApproved());
        assertEquals("InstantApprovalHandler", decision.getHandledBy());
        assertEquals(LifecycleStatus.CONFIRMED, ctx.getStatus());
    }

    @Test
    @DisplayName("Large MeetingSpace bypasses LabSafetyReviewHandler and stops at AdminApprovalHandler")
    void largeHallSkipsSafetyAndAwaitsAdmin() {
        ApprovalHandler chain = ApprovalWorkflowService.buildDefaultChain();
        BookingLifecycleContext ctx = lifecycleFor("RES-2", safetyFaculty, largeHall);
        ApprovalRequest req = new ApprovalRequest("RES-2", safetyFaculty, largeHall);

        ApprovalDecision step1 = chain.handle(req, ctx);
        assertEquals(ApprovalStage.AWAITING_ADMIN_APPROVAL, step1.getStage());
        assertEquals("AdminApprovalHandler", step1.getHandledBy());
        assertEquals(LifecycleStatus.PENDING, ctx.getStatus());

        req.recordAdminReview(admin, true, "Approved for conference");
        ApprovalDecision step2 = chain.handle(req, ctx);
        assertTrue(step2.isApproved());
        assertEquals(LifecycleStatus.CONFIRMED, ctx.getStatus());
    }

    @Test
    @DisplayName("LabSafetyReviewHandler immediately rejects untrained requester for a Laboratory")
    void labRejectsUntrainedRequester() {
        ApprovalHandler chain = ApprovalWorkflowService.buildDefaultChain();
        BookingLifecycleContext ctx = lifecycleFor("RES-3", untrainedStudent, chemLab);
        ApprovalRequest req = new ApprovalRequest("RES-3", untrainedStudent, chemLab);

        ApprovalDecision decision = chain.handle(req, ctx);

        assertTrue(decision.isRejected());
        assertEquals("LabSafetyReviewHandler", decision.getHandledBy());
        assertEquals(LifecycleStatus.REJECTED, ctx.getStatus());
        assertFalse(ctx.getReservation().isActive());
    }

    @Test
    @DisplayName("Laboratory request travels Safety Review -> Admin Approval sequentially before confirming")
    void labTwoStageChainSafetyThenAdmin() {
        ApprovalHandler chain = ApprovalWorkflowService.buildDefaultChain();
        BookingLifecycleContext ctx = lifecycleFor("RES-4", trainedTa, chemLab);
        ApprovalRequest req = new ApprovalRequest("RES-4", trainedTa, chemLab);

        // Stage 1: pauses at LabSafetyReviewHandler
        ApprovalDecision d1 = chain.handle(req, ctx);
        assertEquals(ApprovalStage.AWAITING_SAFETY_REVIEW, d1.getStage());
        assertEquals(LifecycleStatus.PENDING, ctx.getStatus());

        // Stage 2: Safety passes -> forwards to AdminApprovalHandler
        req.recordSafetyReview(safetyFaculty, true, "Protocol safe");
        ApprovalDecision d2 = chain.handle(req, ctx);
        assertEquals(ApprovalStage.AWAITING_ADMIN_APPROVAL, d2.getStage());
        assertEquals(LifecycleStatus.PENDING, ctx.getStatus());

        // Stage 3: Admin approves -> Confirmed
        req.recordAdminReview(admin, true, "Scheduled");
        ApprovalDecision d3 = chain.handle(req, ctx);
        assertTrue(d3.isApproved());
        assertEquals(LifecycleStatus.CONFIRMED, ctx.getStatus());
    }

    @Test
    @DisplayName("ADMIN requester auto-approves through the entire chain including Laboratories")
    void adminRequesterAutoApproved() {
        ApprovalHandler chain = ApprovalWorkflowService.buildDefaultChain();
        BookingLifecycleContext ctx = lifecycleFor("RES-5", admin, chemLab);
        ApprovalRequest req = new ApprovalRequest("RES-5", admin, chemLab);

        ApprovalDecision decision = chain.handle(req, ctx);

        assertTrue(decision.isApproved());
        assertEquals("AdminApprovalHandler", decision.getHandledBy());
        assertEquals(LifecycleStatus.CONFIRMED, ctx.getStatus());
    }

    @Test
    @DisplayName("Chain supports custom handler insertion without modifying existing handlers (OCP)")
    void customChainExtensibility() {
        ApprovalHandler instant = new InstantApprovalHandler();
        ApprovalHandler customBlockAll = new ApprovalHandler() {
            @Override public String getHandlerName() { return "BlackoutPolicyHandler"; }
            @Override public ApprovalDecision handle(ApprovalRequest req, BookingLifecycleContext ctx) {
                req.setStage(ApprovalStage.REJECTED);
                ctx.reject(null, "Exam week blackout");
                return new ApprovalDecision(ApprovalStage.REJECTED, ctx.getStatus(), getHandlerName(),
                        "Exam week blackout", req);
            }
        };
        instant.setSuccessor(customBlockAll).setSuccessor(new LabSafetyReviewHandler()).setSuccessor(new AdminApprovalHandler());

        BookingLifecycleContext ctx = lifecycleFor("RES-6", trainedTa, chemLab);
        ApprovalRequest req = new ApprovalRequest("RES-6", trainedTa, chemLab);
        ApprovalDecision decision = instant.handle(req, ctx);

        assertTrue(decision.isRejected());
        assertEquals("BlackoutPolicyHandler", decision.getHandledBy());
        assertEquals(LifecycleStatus.REJECTED, ctx.getStatus());
    }
}
