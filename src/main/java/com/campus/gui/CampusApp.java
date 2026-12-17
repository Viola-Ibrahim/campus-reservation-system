package main.java.com.campus.gui;

import main.java.com.campus.facade.CampusSystemFacade;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Main GUI entry point for the Campus Facilities & Equipment Reservation System.
 * Launches the Swing desktop workspace wired through {@link CampusSystemFacade}.
 */
public final class CampusApp {

    private CampusApp() {}

    public static void main(String[] args) {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {
            // Fall back to default Swing Look & Feel
        }

        SwingUtilities.invokeLater(() -> {
            CampusSystemFacade facade = CampusSystemFacade.createWithDemoData();
            MainFrame frame = new MainFrame(facade);
            frame.setVisible(true);
        });
    }
}
