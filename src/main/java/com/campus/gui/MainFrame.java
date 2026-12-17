package main.java.com.campus.gui;

import main.java.com.campus.accounts.User;
import main.java.com.campus.facade.CampusSystemFacade;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * Main application window uniting all campus modules behind {@link CampusSystemFacade}.
 */
public class MainFrame extends JFrame {

    private final CampusSystemFacade facade;
    private final JLabel userBadgeLabel = new JLabel();
    private final JLabel statusBarLabel = new JLabel();
    private final JComboBox<String> quickSwitchBox = new JComboBox<>(new String[]{
            "a1 (Admin)", "f1 (Faculty - Dr. Omar)", "t1 (TA - Sara)", "st1 (Staff - Mona)", "s1 (Student - Ahmed)"
    });
    private final List<RefreshablePanel> panels = new ArrayList<>();
    private boolean updatingCombo = false;

    public MainFrame(CampusSystemFacade facade) {
        super("Campus Facilities & Equipment Reservation System");
        this.facade = facade;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 740));
        setPreferredSize(new Dimension(1240, 800));
        getContentPane().setBackground(Theme.BG_APP);
        setLayout(new BorderLayout());

        add(buildHeaderBar(), BorderLayout.NORTH);
        add(buildTabs(), BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        refreshAll();
        pack();
        setLocationRelativeTo(null);
    }

    private JPanel buildHeaderBar() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBackground(Theme.NAVY_HEADER);
        header.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));

        JLabel title = new JLabel("Campus Facilities & Equipment Reservation System");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Color.WHITE);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);

        userBadgeLabel.setFont(Theme.FONT_BOLD);
        userBadgeLabel.setForeground(new Color(191, 219, 254));

        JLabel switchLbl = new JLabel("Quick Role:");
        switchLbl.setFont(Theme.FONT_BODY);
        switchLbl.setForeground(Color.WHITE);

        quickSwitchBox.addActionListener(e -> {
            if (updatingCombo) return;
            String sel = (String) quickSwitchBox.getSelectedItem();
            if (sel != null) {
                String id = sel.split(" ")[0];
                String pw = "a1".equals(id) ? "admin" : "1234";
                facade.login(id, pw);
                refreshAll();
            }
        });

        JButton refreshBtn = Theme.styledButton("Refresh", Theme.PRIMARY);
        refreshBtn.addActionListener(e -> refreshAll());

        right.add(userBadgeLabel);
        right.add(switchLbl);
        right.add(quickSwitchBox);
        right.add(refreshBtn);

        header.add(title, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JTabbedPane buildTabs() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BOLD);
        tabs.setBackground(Theme.BG_APP);

        AccountPanel accountPanel = new AccountPanel(facade, this::refreshAll);
        CatalogPanel catalogPanel = new CatalogPanel(facade, this::refreshAll);
        ReservationsPanel reservationsPanel = new ReservationsPanel(facade, this::refreshAll);
        ApprovalsPanel approvalsPanel = new ApprovalsPanel(facade, this::refreshAll);
        CalendarPanel calendarPanel = new CalendarPanel(facade);
        ReportsPanel reportsPanel = new ReportsPanel(facade);
        WaitlistPanel waitlistPanel = new WaitlistPanel(facade, this::refreshAll);

        panels.add(accountPanel);
        panels.add(catalogPanel);
        panels.add(reservationsPanel);
        panels.add(approvalsPanel);
        panels.add(calendarPanel);
        panels.add(reportsPanel);
        panels.add(waitlistPanel);

        tabs.addTab("1. Accounts & Roles", accountPanel);
        tabs.addTab("2. Resource Catalog", catalogPanel);
        tabs.addTab("3. Search & Book", reservationsPanel);
        tabs.addTab("4. Approvals & Lifecycle", approvalsPanel);
        tabs.addTab("5. Calendar & Sync", calendarPanel);
        tabs.addTab("6. Utilization Reports", reportsPanel);
        tabs.addTab("7. Waitlists & Notifications", waitlistPanel);

        tabs.addChangeListener(e -> {
            int idx = tabs.getSelectedIndex();
            if (idx >= 0 && idx < panels.size()) {
                panels.get(idx).refreshData();
            }
        });
        return tabs;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(new Color(235, 240, 248));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER_SUBTLE),
                BorderFactory.createEmptyBorder(5, 14, 5, 14)));
        statusBarLabel.setFont(Theme.FONT_BODY);
        statusBarLabel.setForeground(Theme.TEXT_MUTED);
        bar.add(statusBarLabel, BorderLayout.WEST);
        return bar;
    }

    public void refreshAll() {
        User u = facade.getCurrentUser();
        if (u != null) {
            userBadgeLabel.setText(u.getName() + " [" + u.getRole() + "]");
            updatingCombo = true;
            for (int i = 0; i < quickSwitchBox.getItemCount(); i++) {
                if (quickSwitchBox.getItemAt(i).startsWith(u.getId() + " ")) {
                    quickSwitchBox.setSelectedIndex(i);
                    break;
                }
            }
            updatingCombo = false;
        } else {
            userBadgeLabel.setText("Signed Out");
        }

        for (RefreshablePanel p : panels) {
            p.refreshData();
        }

        statusBarLabel.setText(String.format(
                "Resources: %d  |  Reservations: %d  |  Pending Approvals: %d  |  Waitlist: %d  |  Notifications: %d  |  12 GoF Patterns Active (incl. Observer)",
                facade.getAllBookableResources().size(),
                facade.getAllReservations().size(),
                facade.getPendingApprovals().size(),
                facade.getAllWaitlistEntries().size(),
                facade.getAllNotifications().size()));
    }
}
