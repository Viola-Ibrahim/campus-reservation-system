package main.java.com.campus.gui;

import main.java.com.campus.approvals.model.ApprovalDecision;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.command.ReservationChanges;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.service.SearchCriteria;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Tab 3 — Search, Availability & Reservations (Member 3: Builder + Command + Undo + Conflict Prevention).
 */
public class ReservationsPanel extends JPanel implements RefreshablePanel {

    private final CampusSystemFacade facade;
    private final Runnable onDataChanged;

    private final JTextField capField = new JTextField("1", 4);
    private final JTextField equipField = new JTextField("", 12);
    private final JCheckBox accessibleBox = new JCheckBox("Accessible Only", false);
    private final JTextField dateField;
    private final JTextField startField = new JTextField("10:00", 5);
    private final JTextField endField = new JTextField("11:00", 5);

    private final JTextField purposeField = new JTextField("Study Session", 14);
    private final JTextField notesField = new JTextField("", 14);
    private final JTextField attendeesField = new JTextField("2", 4);

    private final DefaultTableModel searchModel = new DefaultTableModel(
            new String[]{"ID", "Name", "Cap.", "Accessible", "Hours", "Approval?", "Training?", "Equipment / Features"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable searchTable = new JTable(searchModel);

    private final DefaultTableModel myResModel = new DefaultTableModel(
            new String[]{"Res ID", "Resource", "Start", "End", "Attendees", "Status", "Purpose"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable myResTable = new JTable(myResModel);
    private final DefaultListModel<String> historyModel = new DefaultListModel<>();

    public ReservationsPanel(CampusSystemFacade facade, Runnable onDataChanged) {
        this.facade = facade;
        this.onDataChanged = onDataChanged;
        this.dateField = new JTextField(facade.getDefaultDemoDate().toString(), 9);

        setLayout(new BorderLayout(10, 10));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildSearchAndBookSection(), BorderLayout.CENTER);
        add(buildMyReservationsSection(), BorderLayout.SOUTH);

        Theme.styleTable(searchTable);
        Theme.styleTable(myResTable);
        myResTable.getColumnModel().getColumn(5).setCellRenderer(Theme.statusCellRenderer());

        refreshData();
    }

    private JPanel buildSearchAndBookSection() {
        JPanel wrapper = new JPanel(new BorderLayout(8, 8));
        wrapper.setOpaque(false);

        JPanel filterCard = Theme.cardPanel("Search Available Facilities & Equipment (Conflict-Free)");
        filterCard.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton searchBtn = Theme.styledButton("Search", Theme.PRIMARY);
        JButton showAllBtn = Theme.styledButton("Show All", Theme.SECONDARY);

        searchBtn.addActionListener(e -> runSearch());
        showAllBtn.addActionListener(e -> {
            capField.setText("1");
            equipField.setText("");
            accessibleBox.setSelected(false);
            populateSearchTable(facade.searchResources(SearchCriteria.none()));
        });

        filterCard.add(new JLabel("Min Cap:")); filterCard.add(capField);
        filterCard.add(new JLabel("Equipment:")); filterCard.add(equipField);
        filterCard.add(accessibleBox);
        filterCard.add(new JLabel("Date:")); filterCard.add(dateField);
        filterCard.add(new JLabel("From:")); filterCard.add(startField);
        filterCard.add(new JLabel("To:")); filterCard.add(endField);
        filterCard.add(searchBtn);
        filterCard.add(showAllBtn);

        JPanel bookBar = Theme.cardPanel("Create Booking (Builder Pattern + Command Pattern -> Approval Chain)");
        bookBar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 4));
        JButton bookBtn = Theme.styledButton("Book Selected Resource", Theme.SUCCESS);
        JButton joinWaitlistBtn = Theme.styledButton("Join Waitlist for Slot", Theme.PRIMARY);
        bookBtn.addActionListener(e -> onBookSelected());
        joinWaitlistBtn.addActionListener(e -> onJoinWaitlistSelected());

        bookBar.add(new JLabel("Purpose:")); bookBar.add(purposeField);
        bookBar.add(new JLabel("Notes:")); bookBar.add(notesField);
        bookBar.add(new JLabel("Attendees:")); bookBar.add(attendeesField);
        bookBar.add(bookBtn);
        bookBar.add(joinWaitlistBtn);

        wrapper.add(filterCard, BorderLayout.NORTH);
        wrapper.add(Theme.wrapScroll(searchTable), BorderLayout.CENTER);
        wrapper.add(bookBar, BorderLayout.SOUTH);
        return wrapper;
    }

    private JPanel buildMyReservationsSection() {
        JPanel left = Theme.cardPanel("Current User's Reservations");
        left.setLayout(new BorderLayout(6, 6));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actions.setOpaque(false);
        JButton modifyBtn = Theme.styledButton("Modify Slot", Theme.PRIMARY);
        JButton cancelBtn = Theme.styledButton("Cancel Booking", Theme.DANGER);
        JButton undoBtn = Theme.styledButton("Undo Last Command", Theme.WARNING);

        modifyBtn.addActionListener(e -> onModifySelected());
        cancelBtn.addActionListener(e -> onCancelSelected());
        undoBtn.addActionListener(e -> {
            OperationResult res = facade.undoLastReservationAction();
            JOptionPane.showMessageDialog(this, res.toString(),
                    res.isSuccess() ? "Undo Successful" : "Undo Blocked",
                    res.isSuccess() ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
            onDataChanged.run();
        });

        actions.add(modifyBtn);
        actions.add(cancelBtn);
        actions.add(undoBtn);

        left.add(actions, BorderLayout.NORTH);
        left.add(Theme.wrapScroll(myResTable), BorderLayout.CENTER);

        JPanel right = Theme.cardPanel("Undo Command Stack (Command Pattern)");
        right.setLayout(new BorderLayout());
        JList<String> historyList = new JList<>(historyModel);
        historyList.setFont(Theme.FONT_MONO);
        right.add(Theme.wrapScroll(historyList), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.68);
        split.setBorder(null);
        split.setPreferredSize(new java.awt.Dimension(900, 220));

        JPanel container = new JPanel(new BorderLayout());
        container.setOpaque(false);
        container.add(split, BorderLayout.CENTER);
        return container;
    }

    private TimeSlot parseSlot() {
        LocalDate d = LocalDate.parse(dateField.getText().trim());
        LocalTime s = LocalTime.parse(startField.getText().trim());
        LocalTime e = LocalTime.parse(endField.getText().trim());
        return new TimeSlot(d.atTime(s), d.atTime(e));
    }

    private void runSearch() {
        try {
            Integer minCap = capField.getText().trim().isEmpty() ? null : Integer.parseInt(capField.getText().trim());
            Set<String> eq = equipField.getText().trim().isEmpty()
                    ? Collections.emptySet()
                    : Collections.singleton(equipField.getText().trim());
            Boolean acc = accessibleBox.isSelected() ? Boolean.TRUE : null;
            TimeSlot slot = parseSlot();
            SearchCriteria criteria = new SearchCriteria(minCap, eq, acc, slot);
            if (criteria.validate().isPresent()) {
                JOptionPane.showMessageDialog(this, criteria.validate().get(), "Invalid Criteria", JOptionPane.WARNING_MESSAGE);
                return;
            }
            populateSearchTable(facade.searchResources(criteria));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Invalid search input: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void populateSearchTable(List<ResourceView> items) {
        searchModel.setRowCount(0);
        for (ResourceView r : items) {
            searchModel.addRow(new Object[]{
                    r.getId(), r.getName(), r.getCapacity(), r.isAccessible() ? "Yes" : "No",
                    r.getOperatingStart() + "-" + r.getOperatingEnd(),
                    r.requiresApproval() ? "Yes" : "Instant",
                    r.requiresTraining() ? "LAB_SAFETY" : "None",
                    String.join(", ", r.getEquipment())
            });
        }
    }

    private void onBookSelected() {
        int row = searchTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a resource from the search table first.");
            return;
        }
        String resId = (String) searchModel.getValueAt(row, 0);
        try {
            TimeSlot slot = parseSlot();
            int attendees = Integer.parseInt(attendeesField.getText().trim());
            ApprovalDecision decision = facade.createReservation(
                    resId, slot, purposeField.getText(), notesField.getText(), attendees);
            JOptionPane.showMessageDialog(this, decision.toString(),
                    decision.isRejected() ? "Booking Rejected" : "Booking Submitted",
                    decision.isRejected() ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
            onDataChanged.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Invalid booking input: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onJoinWaitlistSelected() {
        int row = searchTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a resource from the table first to join its waitlist.");
            return;
        }
        String resId = (String) searchModel.getValueAt(row, 0);
        try {
            TimeSlot slot = parseSlot();
            main.java.com.campus.waitlist.model.WaitlistEntry entry = facade.joinWaitlist(resId, slot);
            int pos = facade.getWaitlistPosition(entry.getId());
            JOptionPane.showMessageDialog(this,
                    "Added to FIFO waitlist: " + entry.getId() + " (position #" + pos + ") for " + resId + " " + slot,
                    "Joined Waitlist", JOptionPane.INFORMATION_MESSAGE);
            onDataChanged.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not join waitlist: " + ex.getMessage(),
                    "Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void onModifySelected() {
        int row = myResTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select one of your reservations first.");
            return;
        }
        String resId = (String) myResModel.getValueAt(row, 0);
        JTextField dF = new JTextField(dateField.getText().trim());
        JTextField sF = new JTextField("15:00");
        JTextField eF = new JTextField("16:00");
        JTextField pF = new JTextField((String) myResModel.getValueAt(row, 6));
        JPanel form = new JPanel(new GridLayout(4, 2, 6, 6));
        form.add(new JLabel("New Date (YYYY-MM-DD):")); form.add(dF);
        form.add(new JLabel("New Start (HH:MM):")); form.add(sF);
        form.add(new JLabel("New End (HH:MM):")); form.add(eF);
        form.add(new JLabel("New Purpose:")); form.add(pF);

        if (JOptionPane.showConfirmDialog(this, form, "Modify " + resId, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                LocalDate d = LocalDate.parse(dF.getText().trim());
                TimeSlot newSlot = new TimeSlot(
                        d.atTime(LocalTime.parse(sF.getText().trim())),
                        d.atTime(LocalTime.parse(eF.getText().trim())));
                OperationResult res = facade.modifyReservation(resId,
                        ReservationChanges.none().withSlot(newSlot).withPurpose(pF.getText()));
                JOptionPane.showMessageDialog(this, res.toString());
                onDataChanged.run();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onCancelSelected() {
        int row = myResTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a reservation to cancel.");
            return;
        }
        String resId = (String) myResModel.getValueAt(row, 0);
        OperationResult res = facade.cancelViaCommand(resId);
        JOptionPane.showMessageDialog(this, res.toString());
        onDataChanged.run();
    }

    @Override
    public void refreshData() {
        populateSearchTable(facade.searchResources(SearchCriteria.none()));
        myResModel.setRowCount(0);
        for (Reservation r : facade.getCurrentUserReservations()) {
            myResModel.addRow(new Object[]{
                    r.getId(), r.getResourceId(),
                    r.getSlot().getStart().toString().replace("T", " "),
                    r.getSlot().getEnd().toString().replace("T", " "),
                    r.getAttendeesCount(),
                    facade.getLifecycleStatus(r.getId()),
                    r.getPurpose()
            });
        }
        historyModel.clear();
        for (String h : facade.getCommandHistoryForCurrentUser()) {
            historyModel.addElement(h);
        }
    }
}
