package main.java.com.campus.approvals.chain;

import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.state.BookingLifecycleContext;

/**
 * CHAIN OF RESPONSIBILITY — Concrete Handler 1: Instant Booking Handler.
 * Immediately approves bookings for resources that do not require manual approval
 * (e.g. standard Study Rooms or small Meeting Spaces). Forwards approval-gated resources
 * (e.g. Laboratories or large Halls) to the next handler in the chain.
 */
public class InstantApprovalHandler extends ApprovalHandler {

    @Override
    public String getHandlerName() {
        return "InstantApprovalHandler";
    }

    @Override
    public ApprovalDecision handle(ApprovalRequest request, BookingLifecycleContext lifecycle) {
        if (!request.getResource().requiresApproval()) {
            request.setStage(ApprovalStage.APPROVED);
            request.addLog(getHandlerName() + ": immediate booking approved automatically for "
                    + request.getResource().getName());
            if (lifecycle.getStatus() == LifecycleStatus.PENDING) {
                lifecycle.approve(request.getRequester(), "Instant booking auto-approved");
            }
            return new ApprovalDecision(
                    ApprovalStage.APPROVED,
                    lifecycle.getStatus(),
                    getHandlerName(),
                    "Immediate booking confirmed for " + request.getResource().getName(),
                    request);
        }

        request.addLog(getHandlerName() + ": " + request.getResource().getName()
                + " requires approval -> forwarding");
        return forward(request, lifecycle);
    }
}
