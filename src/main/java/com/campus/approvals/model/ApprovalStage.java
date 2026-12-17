package main.java.com.campus.approvals.model;

/** Stages along the Chain of Responsibility approval pipeline. */
public enum ApprovalStage {
    SUBMITTED,
    AWAITING_SAFETY_REVIEW,
    AWAITING_ADMIN_APPROVAL,
    APPROVED,
    REJECTED,
    CANCELLED
}
