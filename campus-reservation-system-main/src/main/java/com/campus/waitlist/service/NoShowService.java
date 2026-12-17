package main.java.com.campus.waitlist.service;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;

public class NoShowService {
    private final ApprovalWorkflowService approvals;
    public NoShowService(ApprovalWorkflowService approvals) { this.approvals = approvals; }
    public TransitionResult markNoShow(String reservationId, User user, String reason) {
        return approvals.markNoShow(reservationId, user, reason);
    }
}
