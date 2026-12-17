package main.java.com.campus.approvals.model;

/** Outcome returned by the Chain of Responsibility approval pipeline. */
public final class ApprovalDecision {

    private final ApprovalStage stage;
    private final LifecycleStatus lifecycleStatus;
    private final String handledBy;
    private final String message;
    private final ApprovalRequest request;

    public ApprovalDecision(ApprovalStage stage, LifecycleStatus lifecycleStatus,
                            String handledBy, String message, ApprovalRequest request) {
        this.stage = stage;
        this.lifecycleStatus = lifecycleStatus;
        this.handledBy = handledBy;
        this.message = message;
        this.request = request;
    }

    public ApprovalStage getStage() { return stage; }
    public LifecycleStatus getLifecycleStatus() { return lifecycleStatus; }
    public String getHandledBy() { return handledBy; }
    public String getMessage() { return message; }
    public ApprovalRequest getRequest() { return request; }

    public boolean isApproved() { return stage == ApprovalStage.APPROVED; }
    public boolean isRejected() { return stage == ApprovalStage.REJECTED; }
    public boolean isPendingManualReview() {
        return stage == ApprovalStage.AWAITING_SAFETY_REVIEW || stage == ApprovalStage.AWAITING_ADMIN_APPROVAL;
    }

    @Override
    public String toString() {
        return "[" + stage + " | lifecycle=" + lifecycleStatus + " | by=" + handledBy + "] " + message;
    }
}
