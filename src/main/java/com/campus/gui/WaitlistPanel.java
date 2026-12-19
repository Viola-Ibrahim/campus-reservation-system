package main.java.com.campus.gui;

import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import java.util.ArrayList;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Tab 7 - Waitlists, Check-In, No-Show Auto-Release & Observer Notifications (Member 5).
 * Live UI wired to Member 5's {@code WaitlistService}, {@code NotificationService},
 * {@code CheckInService}, and {@code NoShowService} through {@link CampusSystemFacade}.
 */
public class WaitlistPanel extends JPanel implements RefreshablePanel {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CampusSystemFacade facade;
    private final Runnable onDataChanged;

    private final JComboBox<String> resourceBox = new JComboBox<>();
    private final JTextField dateField;
    private final JTextField startField = new JTextField("14:00", 5);
    private final JTextField endField = new JTextField("16:00", 5);
    private final JCheckBox onlyMineNotifBox = new JCheckBox("Current User Only", false);

    private final DefaultTableModel waitlistModel = new DefaultTableModel(
            new String[]{"Entry ID", "User", "Resource", "Time Slot", "Joined At", "FIFO Pos.", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable waitlistTable = new JTable(waitlistModel);

    private final DefaultTableModel notifModel = new DefaultTableModel(
            new String[]{"Sent At", "Recipient", "Observer Notification Message"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable notifTable = new JTable(notifModel);

    private final DefaultTableModel confirmedModel = new DefaultTableModel(
            new String[]{"Res ID", "User", "Resource", "Time Slot", "State"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable confirmedTable = new JTable(confirmedModel);

    public WaitlistPanel(CampusSystemFacade facade, Runnable onDataChanged) {
        this.facade = facade;
        this.onDataChanged = onDataChanged;
        this.dateField = new JTextField(facade.getDefaultDemoDate().toString(), 9);

        setLayout(new BorderLayout(10, 10));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        Theme.styleTable(waitlistTable);
        Theme.styleTable(notifTable);
        Theme.styleTable(confirmedTable);
        waitlistTable.getColumnModel().getColumn(6).setCellRenderer(Theme.statusCellRenderer());
        confirmedTable.getColumnModel().getColumn(4).setCellRenderer(Theme.statusCellRenderer());

        add(buildJoinBar(), BorderLayout.NORTH);

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                buildWaitlistSection(), buildBottomSplit());
        mainSplit.setResizeWeight(0.45);
        mainSplit.setBorder(null);
        add(mainSplit, BorderLayout.CENTER);

        refreshData();
    }

    private JPanel buildJoinBar() {
        JPanel bar = Theme.cardPanel("Join FIFO Waitlist (Notified Automatically via Observer When Slot Reopens)");
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 4));

        JButton joinBtn = Theme.styledButton("Join Waitlist", Theme.PRIMARY);
        joinBtn.addActionListener(e -> onJoinWaitlist());

        bar.add(new JLabel("Resource:")); bar.add(resourceBox);
        bar.add(new JLabel("Date:")); bar.add(dateField);
        bar.add(new JLabel("From:")); bar.add(startField);
        bar.add(new JLabel("To:")); bar.add(endField);
        bar.add(joinBtn);
        return bar;
    }

    private JPanel buildWaitlistSection() {
        JPanel card = Theme.cardPanel("FIFO Waitlist Queue (WAITING -> NOTIFIED -> BOOKED)");
        card.setLayout(new BorderLayout(6, 6));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actions.setOpaque(false);
        JButton claimBtn = Theme.styledButton("Claim & Book Notified Slot", Theme.SUCCESS);
        claimBtn.addActionListener(e -> onClaimSelected());
        JButton leaveBtn = Theme.styledButton("Leave / Decline", Theme.WARNING);
        leaveBtn.addActionListener(e -> onLeaveSelected());
        JButton expireBtn = Theme.styledButton("Expire Stale Offers (30 min)", Theme.PRIMARY);
        expireBtn.addActionListener(e -> onExpireOffers());
        actions.add(claimBtn);
        actions.add(leaveBtn);
        actions.add(expireBtn);

        card.add(actions, BorderLayout.NORTH);
        card.add(Theme.wrapScroll(waitlistTable), BorderLayout.CENTER);
        return card;
    }

    private JSplitPane buildBottomSplit() {
        // Left: Observer Notifications Inbox
        JPanel left = Theme.cardPanel("Observer Notifications Inbox (NotificationService -> WaitlistObserver)");
        left.setLayout(new BorderLayout(6, 6));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filterBar.setOpaque(false);
        onlyMineNotifBox.setOpaque(false);
        onlyMineNotifBox.addActionListener(e -> refreshNotificationsTable());
        filterBar.add(onlyMineNotifBox);

        left.add(filterBar, BorderLayout.NORTH);
        left.add(Theme.wrapScroll(notifTable), BorderLayout.CENTER);

        // Right: Check-In & No-Show Auto-Release Actions (Member 5 CheckInService / NoShowService)
        JPanel right = Theme.cardPanel("Confirmed Bookings: Check-In & No-Show Auto-Release");
        right.setLayout(new BorderLayout(6, 6));

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        btnBar.setOpaque(false);
        JButton checkInBtn = Theme.styledButton("Check-In", Theme.SUCCESS);
        JButton noShowBtn = Theme.styledButton("Mark No-Show & Notify Waitlist", Theme.WARNING);

        checkInBtn.addActionListener(e -> onCheckInSelected());
        noShowBtn.addActionListener(e -> onNoShowSelected());
        JButton autoBtn = Theme.styledButton("Auto-Release Overdue (15 min)", Theme.WARNING);
        autoBtn.addActionListener(e -> onAutoRelease());
        btnBar.add(checkInBtn);
        btnBar.add(noShowBtn);
        btnBar.add(autoBtn);

        right.add(btnBar, BorderLayout.NORTH);
        right.add(Theme.wrapScroll(confirmedTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.55);
        split.setBorder(null);
        return split;
    }

    private void onJoinWaitlist() {
        String selected = (String) resourceBox.getSelectedItem();
        if (selected == null) {
            JOptionPane.showMessageDialog(this, "No bookable resources available.");
            return;
        }
        String resId = selected.substring(0, selected.indexOf(" - ")).trim();
        try {
            LocalDate d = LocalDate.parse(dateField.getText().trim());
            TimeSlot slot = new TimeSlot(
                    d.atTime(LocalTime.parse(startField.getText().trim())),
                    d.atTime(LocalTime.parse(endField.getText().trim())));
            WaitlistEntry entry = facade.joinWaitlist(resId, slot);
            int pos = facade.getWaitlistPosition(entry.getId());
            JOptionPane.showMessageDialog(this,
                    "Joined waitlist as " + entry.getId() + " (FIFO position #" + pos + ") for " + resId + " " + slot,
                    "Waitlist Joined", JOptionPane.INFORMATION_MESSAGE);
            onDataChanged.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not join waitlist: " + ex.getMessage(),
                    "Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void onClaimSelected() {
        int row = waitlistTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a NOTIFIED waitlist entry first.");
            return;
        }
        String entryId = (String) waitlistModel.getValueAt(row, 0);
        String purpose = JOptionPane.showInputDialog(this, "Booking purpose:", "Claimed from waitlist " + entryId);
        if (purpose == null) return;
        ApprovalDecision decision = facade.claimNotifiedWaitlistEntry(entryId, purpose, "Booked via waitlist notification", 2);
        JOptionPane.showMessageDialog(this, decision.toString(),
                decision.isRejected() ? "Claim Rejected" : "Slot Booked From Waitlist",
                decision.isRejected() ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
        onDataChanged.run();
    }

    private void onLeaveSelected() {
        int row = waitlistTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select one of your waitlist entries first.");
            return;
        }
        String entryId = (String) waitlistModel.getValueAt(row, 0);
        boolean done = facade.leaveWaitlist(entryId);
        JOptionPane.showMessageDialog(this,
                done ? "Entry " + entryId + " cancelled. If it held an offer, the next person in line was notified."
                     : "Could not cancel " + entryId + " (only the owner or an ADMIN can cancel an active entry).",
                done ? "Waitlist Updated" : "Action Rejected",
                done ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        onDataChanged.run();
    }

    private void onExpireOffers() {
        int expired = facade.expireStaleWaitlistOffers(Duration.ofMinutes(30)).size();
        JOptionPane.showMessageDialog(this,
                expired + " stale offer(s) expired and passed to the next person in line.",
                "Offers Checked", JOptionPane.INFORMATION_MESSAGE);
        onDataChanged.run();
    }

    private void onAutoRelease() {
        List<TransitionResult> results = new ArrayList<>(facade.autoReleaseOverdueReservations(Duration.ofMinutes(15)));
        long released = results.stream().filter(TransitionResult::isSuccess).count();
        String detail = results.isEmpty() ? "No overdue confirmed bookings."
                : released + " of " + results.size() + " overdue booking(s) released"
                  + (released < results.size() ? " (only STAFF or ADMIN can release)." : ".");
        JOptionPane.showMessageDialog(this, detail, "Auto-Release", JOptionPane.INFORMATION_MESSAGE);
        onDataChanged.run();
    }

    private void onCheckInSelected() {
        int row = confirmedTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a CONFIRMED reservation first.");
            return;
        }
        String resId = (String) confirmedModel.getValueAt(row, 0);
        TransitionResult result = facade.checkIn(resId);
        JOptionPane.showMessageDialog(this, result.toString(),
                result.isSuccess() ? "Check-In Recorded" : "Check-In Rejected",
                result.isSuccess() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        onDataChanged.run();
    }

    private void onNoShowSelected() {
        int row = confirmedTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a CONFIRMED reservation to mark No-Show.");
            return;
        }
        String resId = (String) confirmedModel.getValueAt(row, 0);
        TransitionResult result = facade.markNoShow(resId, "Auto-released after check-in grace period");
        JOptionPane.showMessageDialog(this, result.toString(),
                result.isSuccess() ? "No-Show Released & Waitlist Notified" : "Action Rejected",
                result.isSuccess() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
        onDataChanged.run();
    }

    private void refreshNotificationsTable() {
        notifModel.setRowCount(0);
        List<Notification> list = onlyMineNotifBox.isSelected()
                ? facade.getNotificationsForCurrentUser()
                : facade.getAllNotifications();
        for (Notification n : list) {
            notifModel.addRow(new Object[]{
                    n.getSentAt().format(TIME_FMT),
                    facade.resolveUserDisplay(n.getUserId()),
                    n.getMessage()
            });
        }
    }

    @Override
    public void refreshData() {
        String prev = (String) resourceBox.getSelectedItem();
        resourceBox.removeAllItems();
        for (ResourceView r : facade.getAllBookableResources()) {
            resourceBox.addItem(r.getId() + " - " + r.getName());
        }
        if (prev != null) resourceBox.setSelectedItem(prev);

        waitlistModel.setRowCount(0);
        for (WaitlistEntry e : facade.getAllWaitlistEntries()) {
            int pos = facade.getWaitlistPosition(e.getId());
            String posLabel = pos > 0 ? "#" + pos : (pos == 0 ? "NOTIFIED" : "-");
            waitlistModel.addRow(new Object[]{
                    e.getId(),
                    facade.resolveUserDisplay(e.getUserId()),
                    e.getResourceId(),
                    e.getSlot().getStart().toLocalDate() + " "
                            + e.getSlot().getStart().toLocalTime() + "-" + e.getSlot().getEnd().toLocalTime(),
                    e.getJoinedAt().format(TIME_FMT),
                    posLabel,
                    e.getStatus()
            });
        }

        refreshNotificationsTable();

        confirmedModel.setRowCount(0);
        for (Reservation r : facade.getAllReservations()) {
            LifecycleStatus st = facade.getLifecycleStatus(r.getId());
            if (st == LifecycleStatus.CONFIRMED || st == LifecycleStatus.PENDING) {
                confirmedModel.addRow(new Object[]{
                        r.getId(),
                        facade.resolveUserDisplay(r.getUserId()),
                        r.getResourceId(),
                        r.getSlot().getStart().toLocalDate() + " "
                                + r.getSlot().getStart().toLocalTime() + "-" + r.getSlot().getEnd().toLocalTime(),
                        st
                });
            }
        }
    }
}
