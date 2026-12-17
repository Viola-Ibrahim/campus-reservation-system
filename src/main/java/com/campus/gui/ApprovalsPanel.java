package main.java.com.campus.gui;

import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.ApprovalRequest;
import main.java.com.campus.approvals.model.LifecycleEvent;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.model.Reservation;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/**
 * Tab 4 — Approvals & Booking Lifecycles (Member 4: Chain of Responsibility + State Pattern).
 */
public class ApprovalsPanel extends JPanel implements RefreshablePanel {

    private final CampusSystemFacade facade;
    private final Runnable onDataChanged;

    private final DefaultTableModel pendingModel = new DefaultTableModel(
            new String[]{"Res ID", "Requester", "Resource", "Stage", "Safety OK?", "Last Chain Log"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable pendingTable = new JTable(pendingModel);

    private final DefaultTableModel allModel = new DefaultTableModel(
            new String[]{"Res ID", "User", "Resource", "Start", "End", "Lifecycle State", "Purpose"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable allTable = new JTable(allModel);
    private final JTextArea auditArea = Theme.monoArea(8, 45, false);

    public ApprovalsPanel(CampusSystemFacade facade, Runnable onDataChanged) {
        this.facade = facade;
        this.onDataChanged = onDataChanged;

        setLayout(new BorderLayout(10, 10));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        Theme.styleTable(pendingTable);
        Theme.styleTable(allTable);
        pendingTable.getColumnModel().getColumn(3).setCellRenderer(Theme.statusCellRenderer());
        allTable.getColumnModel().getColumn(5).setCellRenderer(Theme.statusCellRenderer());

        allTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) refreshAuditTrail();
        });

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                buildPendingSection(), buildLifecycleSection());
        mainSplit.setResizeWeight(0.42);
        mainSplit.setBorder(null);
        add(mainSplit, BorderLayout.CENTER);

        refreshData();
    }

    private JPanel buildPendingSection() {
        JPanel card = Theme.cardPanel("Pending Approval Queue (Chain of Responsibility: Safety Review -> Admin Approval)");
        card.setLayout(new BorderLayout(6, 6));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        bar.setOpaque(false);
        JButton safetyApproveBtn = Theme.styledButton("Approve Safety Review", Theme.PRIMARY);
        JButton adminApproveBtn = Theme.styledButton("Admin Final Approve", Theme.SUCCESS);
        JButton rejectBtn = Theme.styledButton("Reject Request", Theme.DANGER);

        safetyApproveBtn.addActionListener(e -> {
            String id = selectedPendingId();
            if (id == null) return;
            String note = JOptionPane.showInputDialog(this, "Safety review note:", "PPE and safety rules verified");
            if (note != null) {
                showDecision(facade.approveSafetyReview(id, note));
            }
        });
        adminApproveBtn.addActionListener(e -> {
            String id = selectedPendingId();
            if (id == null) return;
            String note = JOptionPane.showInputDialog(this, "Admin approval note:", "Approved by Facility Admin");
            if (note != null) {
                showDecision(facade.approveFinal(id, note));
            }
        });
        rejectBtn.addActionListener(e -> {
            String id = selectedPendingId();
            if (id == null) return;
            String reason = JOptionPane.showInputDialog(this, "Rejection reason (required):", "Safety / schedule conflict");
            if (reason != null) {
                showDecision(facade.rejectApproval(id, reason));
            }
        });

        bar.add(safetyApproveBtn);
        bar.add(adminApproveBtn);
        bar.add(rejectBtn);

        card.add(bar, BorderLayout.NORTH);
        card.add(Theme.wrapScroll(pendingTable), BorderLayout.CENTER);
        return card;
    }

    private JPanel buildLifecycleSection() {
        JPanel left = Theme.cardPanel("All Reservations Lifecycle (State Pattern)");
        left.setLayout(new BorderLayout(6, 6));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        bar.setOpaque(false);
        JButton checkInBtn = Theme.styledButton("Check-In", Theme.SUCCESS);
        JButton noShowBtn = Theme.styledButton("Mark No-Show", Theme.WARNING);
        JButton cancelBtn = Theme.styledButton("Cancel", Theme.DANGER);

        checkInBtn.addActionListener(e -> {
            String id = selectedLifecycleId();
            if (id != null) showTransition(facade.checkIn(id));
        });
        noShowBtn.addActionListener(e -> {
            String id = selectedLifecycleId();
            if (id != null) {
                String reason = JOptionPane.showInputDialog(this, "No-show reason:", "Grace period expired");
                if (reason != null) showTransition(facade.markNoShow(id, reason));
            }
        });
        cancelBtn.addActionListener(e -> {
            String id = selectedLifecycleId();
            if (id != null) {
                String reason = JOptionPane.showInputDialog(this, "Cancellation reason:", "User cancelled");
                if (reason != null) showTransition(facade.cancelViaLifecycle(id, reason));
            }
        });

        bar.add(checkInBtn);
        bar.add(noShowBtn);
        bar.add(cancelBtn);

        left.add(bar, BorderLayout.NORTH);
        left.add(Theme.wrapScroll(allTable), BorderLayout.CENTER);

        JPanel right = Theme.cardPanel("State Audit Trail (Selected Reservation)");
        right.setLayout(new BorderLayout());
        right.add(Theme.wrapScroll(auditArea), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.66);
        split.setBorder(null);

        JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);
        container.add(split, BorderLayout.CENTER);
        return container;
    }

    private String selectedPendingId() {
        int row = pendingTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a pending request first.");
            return null;
        }
        return (String) pendingModel.getValueAt(row, 0);
    }

    private String selectedLifecycleId() {
        int row = allTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a reservation in the lifecycle table first.");
            return null;
        }
        return (String) allModel.getValueAt(row, 0);
    }

    private void showDecision(ApprovalDecision d) {
        JOptionPane.showMessageDialog(this, d.toString(), "Approval Pipeline Result",
                d.isRejected() ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
        onDataChanged.run();
    }

    private void showTransition(TransitionResult t) {
        JOptionPane.showMessageDialog(this, t.toString(),
                t.isSuccess() ? "State Updated" : "Transition Blocked",
                t.isSuccess() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        onDataChanged.run();
    }

    private void refreshAuditTrail() {
        int row = allTable.getSelectedRow();
        if (row < 0) {
            auditArea.setText("Select a reservation on the left to inspect its full State transition history.");
            return;
        }
        String resId = (String) allModel.getValueAt(row, 0);
        StringBuilder sb = new StringBuilder("Audit Trail for ").append(resId).append(":\n\n");
        for (LifecycleEvent ev : facade.getAuditTrail(resId)) {
            sb.append(ev).append("\n");
        }
        auditArea.setText(sb.toString());
        auditArea.setCaretPosition(0);
    }

    @Override
    public void refreshData() {
        pendingModel.setRowCount(0);
        for (ApprovalRequest req : facade.getPendingApprovals()) {
            String lastLog = req.getAuditLog().isEmpty() ? "" : req.getAuditLog().get(req.getAuditLog().size() - 1);
            pendingModel.addRow(new Object[]{
                    req.getReservationId(),
                    facade.resolveUserDisplay(req.getRequester().getId()),
                    req.getResource().getName() + " (" + req.getResource().getId() + ")",
                    req.getStage(),
                    req.isSafetyReviewed() ? (req.isSafetyApproved() ? "PASSED" : "FAILED") : "Pending / N/A",
                    lastLog
            });
        }

        allModel.setRowCount(0);
        for (Reservation r : facade.getAllReservations()) {
            allModel.addRow(new Object[]{
                    r.getId(),
                    facade.resolveUserDisplay(r.getUserId()),
                    r.getResourceId(),
                    r.getSlot().getStart().toString().replace("T", " "),
                    r.getSlot().getEnd().toString().replace("T", " "),
                    facade.getLifecycleStatus(r.getId()),
                    r.getPurpose()
            });
        }
        refreshAuditTrail();
    }
}
