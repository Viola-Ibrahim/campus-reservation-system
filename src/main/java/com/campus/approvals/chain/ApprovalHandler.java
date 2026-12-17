package main.java.com.campus.approvals.chain;

import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.ApprovalStage;
import main.java.com.campus.approvals.state.BookingLifecycleContext;

/**
 * CHAIN OF RESPONSIBILITY pattern — Abstract Handler.
 * Each handler keeps a reference to its {@code successor} and either makes a decision
 * (auto-approve, pause for manual review, or reject) or forwards the request along the chain.
 */
public abstract class ApprovalHandler {

    private ApprovalHandler successor;

    /** Links the next handler in the chain and returns it for fluent chain construction. */
    public ApprovalHandler setSuccessor(ApprovalHandler next) {
        this.successor = next;
        return next;
    }

    public ApprovalHandler getSuccessor() {
        return successor;
    }

    public abstract String getHandlerName();

    public abstract ApprovalDecision handle(ApprovalRequest request, BookingLifecycleContext lifecycle);

    /** Forwards the request to the next handler in the chain, or fails safely if chain ended unhandled. */
    protected ApprovalDecision forward(ApprovalRequest request, BookingLifecycleContext lifecycle) {
        if (successor != null) {
            return successor.handle(request, lifecycle);
        }
        request.setStage(ApprovalStage.REJECTED);
        request.setDecisionReason("No approval handler could process this request");
        request.addLog(getHandlerName() + ": reached end of chain with no handler");
        if (!lifecycle.isTerminal()) {
            lifecycle.reject(null, request.getDecisionReason());
        }
        return new ApprovalDecision(
                ApprovalStage.REJECTED,
                lifecycle.getStatus(),
                getHandlerName(),
                request.getDecisionReason(),
                request);
    }
}
