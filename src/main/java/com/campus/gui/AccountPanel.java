package main.java.com.campus.gui;

import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.BookingPolicy;
import main.java.com.campus.facade.CampusSystemFacade;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;

/**
 * Tab 1 — Accounts, Roles & Policies (Member 1: Singleton SessionManager + Strategy BookingPolicy).
 */
public class AccountPanel extends JPanel implements RefreshablePanel {

    private final CampusSystemFacade facade;
    private final Runnable onSessionChanged;

    private final JTextField idField = new JTextField(14);
    private final JPasswordField passField = new JPasswordField(14);
    private final JLabel activeUserLabel = new JLabel();
    private final JLabel policyHoursLabel = new JLabel();
    private final JLabel policyActiveLabel = new JLabel();
    private final JLabel trainingLabel = new JLabel();

    public AccountPanel(CampusSystemFacade facade, Runnable onSessionChanged) {
        this.facade = facade;
        this.onSessionChanged = onSessionChanged;
        setLayout(new BorderLayout(14, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        JPanel topGrid = new JPanel(new GridLayout(1, 2, 14, 14));
        topGrid.setOpaque(false);
        topGrid.add(buildLoginCard());
        topGrid.add(buildSessionInfoCard());

        add(topGrid, BorderLayout.NORTH);
        add(buildQuickAccountsCard(), BorderLayout.CENTER);

        refreshData();
    }

    private JPanel buildLoginCard() {
        JPanel card = Theme.cardPanel("Campus Sign-In (Singleton SessionManager)");
        card.setLayout(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(6, 6, 6, 6);
        g.anchor = GridBagConstraints.WEST;

        g.gridx = 0; g.gridy = 0;
        card.add(new JLabel("User ID:"), g);
        g.gridx = 1; g.fill = GridBagConstraints.HORIZONTAL; g.weightx = 1.0;
        card.add(idField, g);

        g.gridx = 0; g.gridy = 1; g.fill = GridBagConstraints.NONE; g.weightx = 0;
        card.add(new JLabel("Password:"), g);
        g.gridx = 1; g.fill = GridBagConstraints.HORIZONTAL; g.weightx = 1.0;
        card.add(passField, g);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        btnRow.setOpaque(false);
        JButton loginBtn = Theme.styledButton("Sign In", Theme.PRIMARY);
        JButton logoutBtn = Theme.styledButton("Sign Out", Theme.SECONDARY);

        loginBtn.addActionListener(e -> {
            String id = idField.getText().trim();
            String pw = new String(passField.getPassword());
            if (facade.login(id, pw)) {
                onSessionChanged.run();
            } else {
                JOptionPane.showMessageDialog(this, "Invalid credentials. Try s1/1234, t1/1234, f1/1234, st1/1234, or a1/admin.",
                        "Login Failed", JOptionPane.WARNING_MESSAGE);
            }
        });
        logoutBtn.addActionListener(e -> {
            facade.logout();
            onSessionChanged.run();
        });

        btnRow.add(loginBtn);
        btnRow.add(logoutBtn);
        g.gridx = 0; g.gridy = 2; g.gridwidth = 2; g.fill = GridBagConstraints.NONE;
        card.add(btnRow, g);
        return card;
    }

    private JPanel buildSessionInfoCard() {
        JPanel card = Theme.cardPanel("Active Role Policy (Strategy Pattern)");
        card.setLayout(new GridLayout(5, 1, 6, 6));

        activeUserLabel.setFont(Theme.FONT_SECTION);
        activeUserLabel.setForeground(Theme.NAVY_HEADER);
        policyHoursLabel.setFont(Theme.FONT_BODY);
        policyActiveLabel.setFont(Theme.FONT_BODY);
        trainingLabel.setFont(Theme.FONT_BODY);

        JPanel trainingRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        trainingRow.setOpaque(false);
        JButton grantSafetyBtn = Theme.styledButton("Complete LAB_SAFETY Training", Theme.SUCCESS);
        grantSafetyBtn.addActionListener(e -> {
            User u = facade.getCurrentUser();
            if (u == null) {
                JOptionPane.showMessageDialog(this, "Sign in first.");
                return;
            }
            u.addTraining("LAB_SAFETY");
            onSessionChanged.run();
            JOptionPane.showMessageDialog(this, u.getName() + " now holds LAB_SAFETY certification!");
        });
        trainingRow.add(grantSafetyBtn);

        card.add(activeUserLabel);
        card.add(policyHoursLabel);
        card.add(policyActiveLabel);
        card.add(trainingLabel);
        card.add(trainingRow);
        return card;
    }

    private JPanel buildQuickAccountsCard() {
        JPanel card = Theme.cardPanel("One-Click Demo Accounts (Switch Roles Instantly)");
        card.setLayout(new GridLayout(5, 1, 8, 8));

        Object[][] accounts = {
                {"s1",  "1234",  "Ahmed (STUDENT)",  "Max 2h/booking, 2 active bookings. No LAB_SAFETY initially (great for testing lab rejection!)."},
                {"t1",  "1234",  "Sara (TA)",        "Max 4h/booking, 4 active bookings. Trained in LAB_SAFETY (can submit lab requests)."},
                {"f1",  "1234",  "Dr. Omar (FACULTY)","Max 8h/booking, 10 active bookings. LAB_SAFETY trained (can perform Lab Safety Review!)."},
                {"st1", "1234",  "Mona (STAFF)",     "Max 6h/booking, 5 active bookings. Can record Check-In and mark No-Show."},
                {"a1",  "admin", "Admin (ADMIN)",    "Unlimited hours/bookings. Full Catalog CRUD, Maintenance, and Final Admin Approvals."}
        };

        for (Object[] acc : accounts) {
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setBackground(Theme.ROW_ALT);
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Theme.BORDER_SUBTLE),
                    BorderFactory.createEmptyBorder(8, 12, 8, 12)));

            JLabel info = new JLabel("<html><b>" + acc[2] + "</b> &nbsp;[" + acc[0] + " / " + acc[1]
                    + "] — <span style='color:#475569'>" + acc[3] + "</span></html>");
            info.setFont(Theme.FONT_BODY);

            JButton switchBtn = Theme.styledButton("Login as " + acc[0], Theme.PRIMARY);
            final String uid = (String) acc[0];
            final String pw = (String) acc[1];
            switchBtn.addActionListener(e -> {
                facade.login(uid, pw);
                idField.setText(uid);
                passField.setText(pw);
                onSessionChanged.run();
            });

            row.add(info, BorderLayout.CENTER);
            row.add(switchBtn, BorderLayout.EAST);
            card.add(row);
        }
        return card;
    }

    @Override
    public void refreshData() {
        User user = facade.getCurrentUser();
        BookingPolicy policy = facade.getCurrentUserPolicy();
        if (user == null || policy == null) {
            activeUserLabel.setText("Not signed in");
            policyHoursLabel.setText("Max Hours / Booking: —");
            policyActiveLabel.setText("Max Active Bookings: —");
            trainingLabel.setText("LAB_SAFETY Certified: —");
            return;
        }
        activeUserLabel.setText("Signed in: " + user.getName() + " (" + user.getId() + ") — Role: " + user.getRole());
        String maxH = policy.maxHoursPerBooking() == Integer.MAX_VALUE ? "Unlimited" : policy.maxHoursPerBooking() + " hours";
        String maxA = policy.maxActiveBookings() == Integer.MAX_VALUE ? "Unlimited" : String.valueOf(policy.maxActiveBookings());
        policyHoursLabel.setText("BookingPolicy Strategy: " + policy.getClass().getSimpleName() + "  |  Max Hours/Booking: " + maxH);
        policyActiveLabel.setText("Max Active Bookings Allowed: " + maxA);
        trainingLabel.setText("LAB_SAFETY Certified: " + (user.hasTraining("LAB_SAFETY") ? "YES" : "NO"));
    }
}
