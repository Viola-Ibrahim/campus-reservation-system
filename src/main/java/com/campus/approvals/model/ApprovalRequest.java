package main.java.com.campus.approvals.model;

import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.integration.ResourceView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Request object travelling through the Chain of Responsibility approval handlers.
 * Tracks requester, target resource, current approval stage, safety review status,
 * admin decision status, and a complete audit log of handler evaluations.
 */
public class ApprovalRequest {

    private final String reservationId;
    private final User requester;
    private final ResourceView resource;

    private ApprovalStage stage = ApprovalStage.SUBMITTED;
    private boolean safetyReviewed;
    private boolean safetyApproved;
    private User safetyReviewer;
    private boolean adminReviewed;
    private boolean adminApproved;
    private User adminReviewer;
    private String decisionReason = "";
    private final List<String> auditLog = new ArrayList<>();

    public ApprovalRequest(String reservationId, User requester, ResourceView resource) {
        if (reservationId == null || reservationId.trim().isEmpty()) {
            throw new IllegalArgumentException("reservationId is required");
        }
        this.reservationId = reservationId.trim();
        this.requester = Objects.requireNonNull(requester, "requester");
        this.resource = Objects.requireNonNull(resource, "resource");
    }

    public String getReservationId() { return reservationId; }
    public User getRequester() { return requester; }
    public ResourceView getResource() { return resource; }

    public synchronized ApprovalStage getStage() { return stage; }
    public synchronized void setStage(ApprovalStage stage) {
        this.stage = Objects.requireNonNull(stage, "stage");
    }

    public synchronized boolean isSafetyReviewed() { return safetyReviewed; }
    public synchronized boolean isSafetyApproved() { return safetyApproved; }
    public synchronized User getSafetyReviewer() { return safetyReviewer; }
    public synchronized String getSafetyReviewerId() { return safetyReviewer == null ? null : safetyReviewer.getId(); }

    public synchronized void recordSafetyReview(User reviewer, boolean approved, String note) {
        this.safetyReviewed = true;
        this.safetyApproved = approved;
        this.safetyReviewer = reviewer;
        String reviewerId = reviewer == null ? "SYSTEM" : reviewer.getId();
        if (!approved && note != null && !note.trim().isEmpty()) {
            this.decisionReason = note.trim();
        }
        addLog("Safety review " + (approved ? "APPROVED" : "REJECTED")
                + " by " + reviewerId + (note == null || note.trim().isEmpty() ? "" : " (" + note.trim() + ")"));
    }

    public synchronized boolean isAdminReviewed() { return adminReviewed; }
    public synchronized boolean isAdminApproved() { return adminApproved; }
    public synchronized User getAdminReviewer() { return adminReviewer; }
    public synchronized String getAdminReviewerId() { return adminReviewer == null ? null : adminReviewer.getId(); }

    public synchronized void recordAdminReview(User admin, boolean approved, String note) {
        this.adminReviewed = true;
        this.adminApproved = approved;
        this.adminReviewer = admin;
        String reviewerId = admin == null ? "SYSTEM" : admin.getId();
        if (!approved && note != null && !note.trim().isEmpty()) {
            this.decisionReason = note.trim();
        }
        addLog("Admin review " + (approved ? "APPROVED" : "REJECTED")
                + " by " + reviewerId + (note == null || note.trim().isEmpty() ? "" : " (" + note.trim() + ")"));
    }

    public synchronized String getDecisionReason() { return decisionReason; }
    public synchronized void setDecisionReason(String reason) {
        this.decisionReason = reason == null ? "" : reason.trim();
    }

    public synchronized void addLog(String entry) {
        if (entry != null && !entry.trim().isEmpty()) {
            auditLog.add(entry.trim());
        }
    }

    public synchronized List<String> getAuditLog() {
        return Collections.unmodifiableList(new ArrayList<>(auditLog));
    }

    public synchronized boolean isPendingReview() {
        return stage == ApprovalStage.SUBMITTED
                || stage == ApprovalStage.AWAITING_SAFETY_REVIEW
                || stage == ApprovalStage.AWAITING_ADMIN_APPROVAL;
    }

    @Override
    public String toString() {
        return "ApprovalRequest{" + reservationId + ", user=" + requester.getId()
                + ", resource=" + resource.getId() + ", stage=" + stage + "}";
    }
}
