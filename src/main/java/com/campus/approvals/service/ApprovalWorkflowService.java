package main.java.com.campus.approvals.service;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.chain.AdminApprovalHandler;
import main.java.com.campus.approvals.chain.ApprovalHandler;
import main.java.com.campus.approvals.chain.InstantApprovalHandler;
import main.java.com.campus.approvals.chain.LabSafetyReviewHandler;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleEvent;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.LifecycleTransitionListener;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.state.BookingLifecycleContext;
import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.ReservationRepository;
import main.java.com.campus.reservations.service.ReservationService;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Single entry point for Member 4 (Approvals & Booking Lifecycles).
 * Wires the Chain of Responsibility ({@code InstantApprovalHandler -> LabSafetyReviewHandler -> AdminApprovalHandler})
 * together with the State pattern ({@link BookingLifecycleContext}) and integrates directly with
 * Member 1's {@link User}/{@link Role}, Member 2's {@link ResourceProvider}, and Member 3's
 * {@link ReservationRepository} / {@link ReservationService}.
 */
public class ApprovalWorkflowService {

    private final ReservationRepository reservationRepository;
    private final ResourceProvider resourceProvider;
    private final ApprovalHandler approvalChain;
    private final Clock clock;

    private final Map<String, BookingLifecycleContext> lifecycles = new LinkedHashMap<>();
    private final Map<String, ApprovalRequest> requests = new LinkedHashMap<>();
    private final List<LifecycleTransitionListener> globalListeners = new CopyOnWriteArrayList<>();

    /** Standard production wiring with the default Instant -> LabSafety -> Admin chain. */
    public ApprovalWorkflowService(ReservationRepository reservationRepository, ResourceProvider resourceProvider) {
        this(reservationRepository, resourceProvider, buildDefaultChain(), Clock.systemDefaultZone());
    }

    public ApprovalWorkflowService(ReservationRepository reservationRepository, ResourceProvider resourceProvider,
                                   Clock clock) {
        this(reservationRepository, resourceProvider, buildDefaultChain(), clock);
    }

    public ApprovalWorkflowService(ReservationRepository reservationRepository, ResourceProvider resourceProvider,
                                   ApprovalHandler approvalChain, Clock clock) {
        this.reservationRepository = Objects.requireNonNull(reservationRepository, "reservationRepository");
        this.resourceProvider = Objects.requireNonNull(resourceProvider, "resourceProvider");
        this.approvalChain = Objects.requireNonNull(approvalChain, "approvalChain");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Builds the default GoF Chain of Responsibility: Instant -> Lab Safety Review -> Admin Approval. */
    public static ApprovalHandler buildDefaultChain() {
        ApprovalHandler instant = new InstantApprovalHandler();
        ApprovalHandler safety = new LabSafetyReviewHandler();
        ApprovalHandler admin = new AdminApprovalHandler();
        instant.setSuccessor(safety).setSuccessor(admin);
        return instant;
    }

    public ApprovalHandler getApprovalChain() { return approvalChain; }

    /** Registers a global listener (seam for Member 5 Observer waitlist notifications & Member 6 GUI). */
    public void addTransitionListener(LifecycleTransitionListener listener) {
        if (listener != null && !globalListeners.contains(listener)) {
            globalListeners.add(listener);
            synchronized (this) {
                for (BookingLifecycleContext ctx : lifecycles.values()) {
                    ctx.addListener(listener);
                }
            }
        }
    }

    public void removeTransitionListener(LifecycleTransitionListener listener) {
        globalListeners.remove(listener);
        synchronized (this) {
            for (BookingLifecycleContext ctx : lifecycles.values()) {
                ctx.removeListener(listener);
            }
        }
    }

    // ==================== Booking Submission into Approval Chain ====================

    /**
     * Convenience end-to-end helper: creates the booking through Member 3's {@link ReservationService}
     * and immediately routes it through Member 4's approval chain.
     */
    public synchronized ApprovalDecision bookAndSubmit(ReservationService reservationService,
                                                       User requester, String resourceId, TimeSlot slot,
                                                       String purpose, String notes, int attendeesCount) {
        Objects.requireNonNull(reservationService, "reservationService");
        OperationResult bookResult = reservationService.book(
                requester, resourceId, slot, purpose, notes, attendeesCount);
        if (!bookResult.isSuccess()) {
            return new ApprovalDecision(
                    ApprovalStage.REJECTED,
                    LifecycleStatus.REJECTED,
                    "ReservationService",
                    bookResult.getMessage(),
                    null);
        }
        String resId = bookResult.getReservation().getId();
        return submitForApproval(resId, requester);
    }

    /** Submits an existing reservation in Member 3's repository into the approval & lifecycle pipeline. */
    public synchronized ApprovalDecision submitForApproval(String reservationId, User requester) {
        if (requester == null) {
            return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                    "ApprovalWorkflowService", "No user is logged in", null);
        }
        Optional<Reservation> stored = reservationRepository.findById(reservationId);
        if (!stored.isPresent()) {
            return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                    "ApprovalWorkflowService", "Reservation not found: " + reservationId, null);
        }
        Reservation reservation = stored.get();
        Optional<ResourceView> resource = resourceProvider.findById(reservation.getResourceId());
        if (!resource.isPresent()) {
            return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                    "ApprovalWorkflowService", "Resource not found: " + reservation.getResourceId(), null);
        }

        BookingLifecycleContext lifecycle = getOrCreateLifecycle(reservation);
        ApprovalRequest request = new ApprovalRequest(reservation.getId(), requester, resource.get());
        requests.put(reservation.getId(), request);

        return approvalChain.handle(request, lifecycle);
    }

    // ==================== Multi-step Approval Decisions (Safety -> Admin) ====================

    /**
     * Records a Lab Safety Reviewer's approval and re-runs the chain so the request advances
     * automatically to {@link AdminApprovalHandler}.
     */
    public synchronized ApprovalDecision approveSafetyReview(String reservationId, User reviewer, String note) {
        ApprovalRequest req = requests.get(reservationId);
        BookingLifecycleContext lifecycle = lifecycles.get(reservationId);
        if (req == null || lifecycle == null) {
            return notFoundDecision(reservationId);
        }
        lifecycle.syncFromReservation();
        if (req.getStage() != ApprovalStage.AWAITING_SAFETY_REVIEW || lifecycle.getStatus() != LifecycleStatus.PENDING) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "LabSafetyReviewHandler",
                    "Reservation " + reservationId + " is not awaiting safety review (stage=" + req.getStage() + ")", req);
        }
        String authError = checkSafetyReviewerAuthorization(reviewer, req);
        if (authError != null) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "LabSafetyReviewHandler", authError, req);
        }

        req.recordSafetyReview(reviewer, true, note);
        return approvalChain.handle(req, lifecycle);
    }

    /** Records Facility Admin final approval and transitions the reservation to CONFIRMED. */
    public synchronized ApprovalDecision approveFinal(String reservationId, User admin, String note) {
        ApprovalRequest req = requests.get(reservationId);
        BookingLifecycleContext lifecycle = lifecycles.get(reservationId);
        if (req == null || lifecycle == null) {
            return notFoundDecision(reservationId);
        }
        lifecycle.syncFromReservation();
        if (admin == null || admin.getRole() != Role.ADMIN) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "AdminApprovalHandler",
                    "Access denied: only an ADMIN can grant final approval", req);
        }
        if (req.getStage() == ApprovalStage.AWAITING_SAFETY_REVIEW) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "AdminApprovalHandler",
                    "Lab safety review must be completed before final Admin approval", req);
        }
        if (req.getStage() != ApprovalStage.AWAITING_ADMIN_APPROVAL || lifecycle.getStatus() != LifecycleStatus.PENDING) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "AdminApprovalHandler",
                    "Reservation " + reservationId + " is not awaiting admin approval (stage=" + req.getStage() + ")", req);
        }

        req.recordAdminReview(admin, true, note);
        return approvalChain.handle(req, lifecycle);
    }

    /**
     * Rejects a pending approval request (either by a Safety Reviewer during safety review,
     * or by an Admin at any pending stage). Releases the time slot immediately.
     */
    public synchronized ApprovalDecision rejectRequest(String reservationId, User reviewer, String reason) {
        ApprovalRequest req = requests.get(reservationId);
        BookingLifecycleContext lifecycle = lifecycles.get(reservationId);
        if (req == null || lifecycle == null) {
            return notFoundDecision(reservationId);
        }
        lifecycle.syncFromReservation();
        if (reason == null || reason.trim().isEmpty()) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "ApprovalWorkflowService",
                    "A rejection reason is required", req);
        }
        if (!req.isPendingReview() || lifecycle.getStatus() != LifecycleStatus.PENDING) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "ApprovalWorkflowService",
                    "Cannot reject reservation " + reservationId + " in state " + lifecycle.getStatus(), req);
        }

        if (req.getStage() == ApprovalStage.AWAITING_SAFETY_REVIEW) {
            String authError = checkSafetyReviewerAuthorization(reviewer, req);
            if (authError != null) {
                return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "LabSafetyReviewHandler",
                        authError, req);
            }
            req.recordSafetyReview(reviewer, false, reason);
            return approvalChain.handle(req, lifecycle);
        }

        if (reviewer == null || reviewer.getRole() != Role.ADMIN) {
            return new ApprovalDecision(req.getStage(), lifecycle.getStatus(), "AdminApprovalHandler",
                    "Access denied: only an ADMIN can reject at stage " + req.getStage(), req);
        }
        req.recordAdminReview(reviewer, false, reason);
        return approvalChain.handle(req, lifecycle);
    }

    // ==================== Lifecycle State Transitions (delegated to State pattern) ====================

    /** Owner or ADMIN cancels a PENDING or CONFIRMED reservation, freeing the slot. */
    public synchronized TransitionResult cancel(String reservationId, User actor, String reason) {
        if (actor == null) {
            return TransitionResult.failure("No user is logged in", LifecycleStatus.PENDING);
        }
        BookingLifecycleContext lifecycle = resolveLifecycle(reservationId);
        if (lifecycle == null) {
            return TransitionResult.failure("Reservation not found: " + reservationId, LifecycleStatus.CANCELLED);
        }
        lifecycle.syncFromReservation();
        boolean isOwner = actor.getId().equals(lifecycle.getReservation().getUserId());
        if (!isOwner && actor.getRole() != Role.ADMIN) {
            return TransitionResult.failure("Only the reservation owner or an ADMIN can cancel", lifecycle.getStatus());
        }

        TransitionResult result = lifecycle.cancel(actor, reason);
        if (result.isSuccess()) {
            ApprovalRequest req = requests.get(reservationId);
            if (req != null && req.isPendingReview()) {
                req.setStage(ApprovalStage.CANCELLED);
                req.addLog("Cancelled by " + actor.getId());
            }
        }
        return result;
    }

    /** Owner, STAFF, or ADMIN checks in a CONFIRMED reservation. */
    public synchronized TransitionResult checkIn(String reservationId, User actor) {
        if (actor == null) {
            return TransitionResult.failure("No user is logged in", LifecycleStatus.PENDING);
        }
        BookingLifecycleContext lifecycle = resolveLifecycle(reservationId);
        if (lifecycle == null) {
            return TransitionResult.failure("Reservation not found: " + reservationId, LifecycleStatus.CANCELLED);
        }
        lifecycle.syncFromReservation();
        boolean isOwner = actor.getId().equals(lifecycle.getReservation().getUserId());
        boolean isStaffOrAdmin = actor.getRole() == Role.STAFF || actor.getRole() == Role.ADMIN;
        if (!isOwner && !isStaffOrAdmin) {
            return TransitionResult.failure("Only the owner, STAFF, or ADMIN can record check-in",
                    lifecycle.getStatus());
        }
        return lifecycle.checkIn(actor);
    }

    /** STAFF or ADMIN marks a CONFIRMED reservation as NO_SHOW (releasing the slot for waitlists). */
    public synchronized TransitionResult markNoShow(String reservationId, User actor, String reason) {
        if (actor == null) {
            return TransitionResult.failure("No user is logged in", LifecycleStatus.PENDING);
        }
        BookingLifecycleContext lifecycle = resolveLifecycle(reservationId);
        if (lifecycle == null) {
            return TransitionResult.failure("Reservation not found: " + reservationId, LifecycleStatus.CANCELLED);
        }
        lifecycle.syncFromReservation();
        if (actor.getRole() != Role.STAFF && actor.getRole() != Role.ADMIN) {
            return TransitionResult.failure("Only STAFF or ADMIN can mark a reservation as NO_SHOW",
                    lifecycle.getStatus());
        }
        return lifecycle.markNoShow(actor, reason);
    }

    // ==================== Query Methods (GUI Approvals Dashboard & Member 6 Reports) ====================

    public synchronized Optional<ApprovalRequest> getApprovalRequest(String reservationId) {
        return Optional.ofNullable(requests.get(reservationId));
    }

    public synchronized Optional<BookingLifecycleContext> getLifecycle(String reservationId) {
        BookingLifecycleContext ctx = resolveLifecycle(reservationId);
        if (ctx != null) ctx.syncFromReservation();
        return Optional.ofNullable(ctx);
    }

    public synchronized List<ApprovalRequest> getPendingRequests() {
        List<ApprovalRequest> pending = new ArrayList<>();
        for (ApprovalRequest req : requests.values()) {
            if (req.isPendingReview()) {
                pending.add(req);
            }
        }
        return Collections.unmodifiableList(pending);
    }

    public synchronized List<ApprovalRequest> getRequestsByStage(ApprovalStage stage) {
        if (stage == null) return Collections.emptyList();
        List<ApprovalRequest> out = new ArrayList<>();
        for (ApprovalRequest req : requests.values()) {
            if (req.getStage() == stage) {
                out.add(req);
            }
        }
        return Collections.unmodifiableList(out);
    }

    public synchronized List<LifecycleEvent> getAuditTrail(String reservationId) {
        BookingLifecycleContext ctx = resolveLifecycle(reservationId);
        return ctx == null ? Collections.emptyList() : ctx.getHistory();
    }

    public synchronized Map<String, LifecycleStatus> getAllStatuses() {
        Map<String, LifecycleStatus> out = new LinkedHashMap<>();
        for (Map.Entry<String, BookingLifecycleContext> e : lifecycles.entrySet()) {
            e.getValue().syncFromReservation();
            out.put(e.getKey(), e.getValue().getStatus());
        }
        return Collections.unmodifiableMap(out);
    }

    // ==================== Internal Helpers ====================

    private BookingLifecycleContext getOrCreateLifecycle(Reservation reservation) {
        BookingLifecycleContext ctx = lifecycles.get(reservation.getId());
        if (ctx == null) {
            ctx = new BookingLifecycleContext(reservation, clock);
            for (LifecycleTransitionListener listener : globalListeners) {
                ctx.addListener(listener);
            }
            lifecycles.put(reservation.getId(), ctx);
        }
        return ctx;
    }

    private BookingLifecycleContext resolveLifecycle(String reservationId) {
        if (reservationId == null) return null;
        BookingLifecycleContext existing = lifecycles.get(reservationId);
        if (existing != null) return existing;
        Optional<Reservation> stored = reservationRepository.findById(reservationId);
        return stored.map(this::getOrCreateLifecycle).orElse(null);
    }

    private static String checkSafetyReviewerAuthorization(User reviewer, ApprovalRequest req) {
        if (reviewer == null) {
            return "No user is logged in";
        }
        if (reviewer.getRole() == Role.ADMIN) {
            return null;
        }
        boolean isEligibleRole = reviewer.getRole() == Role.FACULTY || reviewer.getRole() == Role.STAFF;
        String requiredTraining = LabSafetyReviewHandler.requiredTrainingFor(req.getResource());
        if (!isEligibleRole || !reviewer.hasTraining(requiredTraining)) {
            return "Access denied: safety reviewer must be ADMIN or trained FACULTY/STAFF ("
                    + requiredTraining + ")";
        }
        if (reviewer.getId().equals(req.getRequester().getId())) {
            return "Access denied: requester cannot self-approve their own lab safety review";
        }
        return null;
    }

    private static ApprovalDecision notFoundDecision(String reservationId) {
        return new ApprovalDecision(ApprovalStage.REJECTED, LifecycleStatus.REJECTED,
                "ApprovalWorkflowService", "Approval request not found for reservation: " + reservationId, null);
    }
}
