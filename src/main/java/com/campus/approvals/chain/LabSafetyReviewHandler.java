package main.java.com.campus.approvals.chain;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.state.BookingLifecycleContext;
import main.java.com.campus.catalog.composite.Laboratory;
import main.java.com.campus.reservations.integration.ResourceView;

/**
 * CHAIN OF RESPONSIBILITY — Concrete Handler 2: Lab Safety Review Handler.
 * Inspects requests targeting laboratories or training-gated equipment:
 * <ul>
 *   <li>Non-lab/non-training resources pass straight through to the successor (e.g. Admin).</li>
 *   <li>Requesters missing required safety training (non-ADMIN) are rejected immediately.</li>
 *   <li>Trained requesters are routed to {@link ApprovalStage#AWAITING_SAFETY_REVIEW} until a
 *       Safety Reviewer approves or rejects; once approved, the request forwards to the successor.</li>
 * </ul>
 */
public class LabSafetyReviewHandler extends ApprovalHandler {

    public static final String DEFAULT_TRAINING = "LAB_SAFETY";

    @Override
    public String getHandlerName() {
        return "LabSafetyReviewHandler";
    }

    public static boolean requiresSafetyReview(ResourceView resource) {
        return resource instanceof Laboratory || resource.requiresTraining();
    }

    public static String requiredTrainingFor(ResourceView resource) {
        if (resource instanceof Laboratory) {
            return ((Laboratory) resource).getRequiredTrainingName();
        }
        return DEFAULT_TRAINING;
    }

    @Override
    public ApprovalDecision handle(ApprovalRequest request, BookingLifecycleContext lifecycle) {
        ResourceView resource = request.getResource();
        if (!requiresSafetyReview(resource)) {
            request.addLog(getHandlerName() + ": resource does not require lab safety review -> forwarding");
            return forward(request, lifecycle);
        }

        User requester = request.getRequester();
        String requiredTraining = requiredTrainingFor(resource);

        // Administrators bypass manual training gating
        if (requester.getRole() == Role.ADMIN) {
            request.addLog(getHandlerName() + ": requester is ADMIN -> safety check passed, forwarding");
            return forward(request, lifecycle);
        }

        // Verify training prerequisite before routing for manual safety review
        if (!requester.hasTraining(requiredTraining)) {
            String reason = "Lab safety check failed: requester " + requester.getName()
                    + " lacks required training (" + requiredTraining + ")";
            request.setStage(ApprovalStage.REJECTED);
            request.setDecisionReason(reason);
            request.addLog(getHandlerName() + ": " + reason);
            if (!lifecycle.isTerminal()) {
                lifecycle.reject(request.getSafetyReviewer(), reason);
            }
            return new ApprovalDecision(
                    ApprovalStage.REJECTED,
                    lifecycle.getStatus(),
                    getHandlerName(),
                    reason,
                    request);
        }

        // Await explicit safety reviewer decision
        if (!request.isSafetyReviewed()) {
            String safetyDetails = (resource instanceof Laboratory)
                    ? " (safetyLevel=" + ((Laboratory) resource).getSafetyLevel() + ")"
                    : "";
            String msg = "Routed to Lab Safety Review for " + resource.getName() + safetyDetails;
            request.setStage(ApprovalStage.AWAITING_SAFETY_REVIEW);
            request.addLog(getHandlerName() + ": " + msg);
            return new ApprovalDecision(
                    ApprovalStage.AWAITING_SAFETY_REVIEW,
                    lifecycle.getStatus(),
                    getHandlerName(),
                    msg,
                    request);
        }

        // Safety reviewer rejected the request
        if (!request.isSafetyApproved()) {
            String reason = request.getDecisionReason().isEmpty()
                    ? "Rejected during Lab Safety Review"
                    : request.getDecisionReason();
            request.setStage(ApprovalStage.REJECTED);
            if (!lifecycle.isTerminal()) {
                lifecycle.reject(request.getSafetyReviewer(), reason);
            }
            return new ApprovalDecision(
                    ApprovalStage.REJECTED,
                    lifecycle.getStatus(),
                    getHandlerName(),
                    reason,
                    request);
        }

        // Safety review passed -> forward to Admin approval
        request.addLog(getHandlerName() + ": safety review cleared by "
                + request.getSafetyReviewerId() + " -> forwarding to Admin");
        return forward(request, lifecycle);
    }
}
