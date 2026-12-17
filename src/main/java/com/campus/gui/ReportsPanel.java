package main.java.com.campus.gui;

import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reports.decorator.UtilizationReport;
import main.java.com.campus.reports.model.ReportOptions;
import main.java.com.campus.reports.model.ResourceUtilizationMetric;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.io.File;
import java.time.LocalDate;

/**
 * Tab 6 — Utilization & Frequent Cancellations Reports (Member 6: DECORATOR Pattern).
 * Each checkbox dynamically wraps or unwraps a Concrete {@code ReportDecorator} around
 * {@code BasicUtilizationReport} at runtime.
 */
public class ReportsPanel extends JPanel implements RefreshablePanel {

    private final CampusSystemFacade facade;

    private final JTextField fromDateField;
    private final JTextField toDateField;
    private final JCheckBox headerFooterBox = new JCheckBox("Header & Footer Decorator", true);
    private final JCheckBox summaryBox = new JCheckBox("Executive Summary Decorator", true);
    private final JCheckBox cancellationsBox = new JCheckBox("Frequent Cancellations Decorator", true);
    private final JCheckBox peakHoursBox = new JCheckBox("Peak Hours Decorator", true);

    private final DefaultTableModel metricsModel = new DefaultTableModel(
            new String[]{"Resource ID", "Resource Name", "Booked Hrs", "Avail. Hrs", "Utilization %",
                    "Active", "Cancelled", "No-Show", "Rejected"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable metricsTable = new JTable(metricsModel);
    private final JTextArea reportArea = Theme.monoArea(18, 92, false);
    private UtilizationReport lastReport;

    public ReportsPanel(CampusSystemFacade facade) {
        this.facade = facade;
        LocalDate d = facade.getDefaultDemoDate();
        this.fromDateField = new JTextField(d.toString(), 9);
        this.toDateField = new JTextField(d.toString(), 9);

        setLayout(new BorderLayout(10, 10));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        add(buildControlsCard(), BorderLayout.NORTH);

        Theme.styleTable(metricsTable);

        JPanel tableCard = Theme.cardPanel("Per-Resource Utilization & Cancellation Metrics");
        tableCard.setLayout(new BorderLayout());
        tableCard.add(Theme.wrapScroll(metricsTable), BorderLayout.CENTER);

        JPanel textCard = Theme.cardPanel("Live Decorated Report Output (Toggle Checkboxes Above to Stack Decorators)");
        textCard.setLayout(new BorderLayout());
        textCard.add(Theme.wrapScroll(reportArea), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableCard, textCard);
        split.setResizeWeight(0.35);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        refreshData();
    }

    private JPanel buildControlsCard() {
        JPanel outer = Theme.cardPanel("Report Period & Dynamic Decorator Composition");
        outer.setLayout(new BorderLayout(6, 6));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row1.setOpaque(false);
        JButton generateBtn = Theme.styledButton("Generate Report", Theme.PRIMARY);
        JButton exportBtn = Theme.styledButton("Export Report (.txt)", Theme.SUCCESS);
        generateBtn.addActionListener(e -> generateReport());
        exportBtn.addActionListener(e -> onExportReport());

        row1.add(new JLabel("From (YYYY-MM-DD):")); row1.add(fromDateField);
        row1.add(new JLabel("To (YYYY-MM-DD):")); row1.add(toDateField);
        row1.add(generateBtn);
        row1.add(exportBtn);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 2));
        row2.setOpaque(false);
        headerFooterBox.setOpaque(false);
        summaryBox.setOpaque(false);
        cancellationsBox.setOpaque(false);
        peakHoursBox.setOpaque(false);

        headerFooterBox.addActionListener(e -> generateReport());
        summaryBox.addActionListener(e -> generateReport());
        cancellationsBox.addActionListener(e -> generateReport());
        peakHoursBox.addActionListener(e -> generateReport());

        row2.add(new JLabel("Active Decorators:"));
        row2.add(headerFooterBox);
        row2.add(summaryBox);
        row2.add(cancellationsBox);
        row2.add(peakHoursBox);

        outer.add(row1, BorderLayout.NORTH);
        outer.add(row2, BorderLayout.SOUTH);
        return outer;
    }

    private void generateReport() {
        try {
            LocalDate from = LocalDate.parse(fromDateField.getText().trim());
            LocalDate to = LocalDate.parse(toDateField.getText().trim());
            ReportOptions opts = new ReportOptions()
                    .withHeaderFooter(headerFooterBox.isSelected())
                    .withExecutiveSummary(summaryBox.isSelected())
                    .withFrequentCancellations(cancellationsBox.isSelected())
                    .withPeakHours(peakHoursBox.isSelected());

            lastReport = facade.generateUtilizationReport(from, to, opts);
            metricsModel.setRowCount(0);
            for (ResourceUtilizationMetric m : lastReport.getMetrics()) {
                metricsModel.addRow(new Object[]{
                        m.getResourceId(),
                        m.getResourceName(),
                        String.format("%.1f", m.getBookedHours()),
                        String.format("%.1f", m.getAvailableHours()),
                        String.format("%.1f%%", m.getUtilizationPercent()),
                        m.getActiveOrCompletedCount(),
                        m.getCancelledCount(),
                        m.getNoShowCount(),
                        m.getRejectedCount()
                });
            }
            reportArea.setText(lastReport.generate());
            reportArea.setCaretPosition(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Could not generate report: " + ex.getMessage(),
                    "Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void onExportReport() {
        if (lastReport == null) generateReport();
        if (lastReport == null) return;
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File("campus-utilization-report.txt"));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                facade.exportReportToFile(lastReport, chooser.getSelectedFile().toPath());
                JOptionPane.showMessageDialog(this, "Report saved to " + chooser.getSelectedFile().getAbsolutePath());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    @Override
    public void refreshData() {
        generateReport();
    }
}
