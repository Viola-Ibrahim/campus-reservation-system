package main.java.com.campus.waitlist.service;

import main.java.com.campus.accounts.User;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;

public class CheckInService {
    private final ApprovalWorkflowService approvals;
    public CheckInService(ApprovalWorkflowService approvals) { this.approvals = approvals; }
    public TransitionResult checkIn(String reservationId, User user) {
        return approvals.checkIn(reservationId, user);
    }
}
