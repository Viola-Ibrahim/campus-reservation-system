package main.java.com.campus.approvals.chain;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.state.BookingLifecycleContext;

/**
 * CHAIN OF RESPONSIBILITY — Concrete Handler 3: Facility Admin Approval Handler.
 * Final step in the approval chain. Auto-approves when the requester is an {@link Role#ADMIN};
 * otherwise holds the request in {@link ApprovalStage#AWAITING_ADMIN_APPROVAL} until an
 * administrator approves (transitioning lifecycle to CONFIRMED) or rejects (transitioning to REJECTED).
 */
public class AdminApprovalHandler extends ApprovalHandler {

    @Override
    public String getHandlerName() {
        return "AdminApprovalHandler";
    }

    @Override
    public ApprovalDecision handle(ApprovalRequest request, BookingLifecycleContext lifecycle) {
        // Admins auto-approve their own requests at the final stage
        if (request.getRequester().getRole() == Role.ADMIN) {
            request.setStage(ApprovalStage.APPROVED);
            request.addLog(getHandlerName() + ": auto-approved (requester is ADMIN)");
            if (lifecycle.getStatus() == LifecycleStatus.PENDING) {
                lifecycle.approve(request.getRequester(), "Auto-approved for ADMIN requester");
            }
            return new ApprovalDecision(
                    ApprovalStage.APPROVED,
                    lifecycle.getStatus(),
                    getHandlerName(),
                    "Admin booking auto-approved for " + request.getResource().getName(),
                    request);
        }

        if (!request.isAdminReviewed()) {
            String msg = "Awaiting Facility Admin approval for " + request.getResource().getName();
            request.setStage(ApprovalStage.AWAITING_ADMIN_APPROVAL);
            request.addLog(getHandlerName() + ": " + msg);
            return new ApprovalDecision(
                    ApprovalStage.AWAITING_ADMIN_APPROVAL,
                    lifecycle.getStatus(),
                    getHandlerName(),
                    msg,
                    request);
        }

        if (request.isAdminApproved()) {
            request.setStage(ApprovalStage.APPROVED);
            if (lifecycle.getStatus() == LifecycleStatus.PENDING) {
                lifecycle.approve(request.getAdminReviewer(), "Approved by Admin " + request.getAdminReviewerId());
            }
            return new ApprovalDecision(
                    ApprovalStage.APPROVED,
                    lifecycle.getStatus(),
                    getHandlerName(),
                    "Approved by Admin " + request.getAdminReviewerId(),
                    request);
        }

        String reason = request.getDecisionReason().isEmpty()
                ? "Rejected by Facility Admin"
                : request.getDecisionReason();
        request.setStage(ApprovalStage.REJECTED);
        if (!lifecycle.isTerminal()) {
            lifecycle.reject(request.getAdminReviewer(), reason);
        }
        return new ApprovalDecision(
                ApprovalStage.REJECTED,
                lifecycle.getStatus(),
                getHandlerName(),
                reason,
                request);
    }
}
