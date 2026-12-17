package main.java.com.campus.gui;

import main.java.com.campus.calendar.adapter.CalendarFormatAdapter;
import main.java.com.campus.calendar.model.CalendarEvent;
import main.java.com.campus.calendar.model.DailySchedule;
import main.java.com.campus.calendar.service.CalendarSyncService;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.integration.ResourceView;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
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
import java.util.List;

/**
 * Tab 5 — Calendar Sync & Daily Schedule (Member 6: ADAPTER Pattern for iCal .ics and CSV .csv).
 */
public class CalendarPanel extends JPanel implements RefreshablePanel {

    private final CampusSystemFacade facade;

    private final JTextField dateField;
    private final JComboBox<String> scopeBox = new JComboBox<>();
    private final JCheckBox includeInactiveBox = new JCheckBox("Include Cancelled/No-Show", true);
    private final JComboBox<AdapterOption> formatBox = new JComboBox<>();

    private final DefaultTableModel scheduleModel = new DefaultTableModel(
            new String[]{"Event ID", "Time", "Resource", "Title", "Organizer", "Status", "Source"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable scheduleTable = new JTable(scheduleModel);
    private final JTextArea payloadArea = Theme.monoArea(18, 52, true);

    public CalendarPanel(CampusSystemFacade facade) {
        this.facade = facade;
        this.dateField = new JTextField(facade.getDefaultDemoDate().toString(), 9);

        setLayout(new BorderLayout(10, 10));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        for (CalendarFormatAdapter adapter : facade.getCalendarAdapters()) {
            formatBox.addItem(new AdapterOption(adapter));
        }

        add(buildControlsBar(), BorderLayout.NORTH);

        Theme.styleTable(scheduleTable);
        scheduleTable.getColumnModel().getColumn(5).setCellRenderer(Theme.statusCellRenderer());

        JPanel leftCard = Theme.cardPanel("Daily Schedule Timeline");
        leftCard.setLayout(new BorderLayout());
        leftCard.add(Theme.wrapScroll(scheduleTable), BorderLayout.CENTER);

        JPanel rightCard = Theme.cardPanel("Calendar Sync Payload (Adapter Pattern: iCal .ics / CSV .csv)");
        rightCard.setLayout(new BorderLayout(6, 6));
        rightCard.add(buildSyncButtonsBar(), BorderLayout.NORTH);
        rightCard.add(Theme.wrapScroll(payloadArea), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.55);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);

        refreshData();
    }

    private JPanel buildControlsBar() {
        JPanel bar = Theme.cardPanel("Daily Schedule Filter & Format Adapter");
        bar.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 4));

        JButton refreshBtn = Theme.styledButton("Load Schedule", Theme.PRIMARY);
        refreshBtn.addActionListener(e -> loadSchedule());
        includeInactiveBox.addActionListener(e -> loadSchedule());

        bar.add(new JLabel("Date (YYYY-MM-DD):")); bar.add(dateField);
        bar.add(new JLabel("Scope:")); bar.add(scopeBox);
        bar.add(includeInactiveBox);
        bar.add(refreshBtn);
        bar.add(new JLabel("  |  Format Adapter:")); bar.add(formatBox);
        return bar;
    }

    private JPanel buildSyncButtonsBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        bar.setOpaque(false);

        JButton exportPreviewBtn = Theme.styledButton("Export Preview", Theme.PRIMARY);
        JButton exportFileBtn = Theme.styledButton("Save File", Theme.SUCCESS);
        JButton loadSampleBtn = Theme.styledButton("Load Mock Sample", Theme.SECONDARY);
        JButton importTextBtn = Theme.styledButton("Import Payload", Theme.WARNING);
        JButton importFileBtn = Theme.styledButton("Import File", Theme.PRIMARY);
        JButton clearImpBtn = Theme.styledButton("Clear Imported", Theme.DANGER);

        exportPreviewBtn.addActionListener(e -> onExportPreview());
        exportFileBtn.addActionListener(e -> onExportFile());
        loadSampleBtn.addActionListener(e -> onLoadSample());
        importTextBtn.addActionListener(e -> onImportText());
        importFileBtn.addActionListener(e -> onImportFile());
        clearImpBtn.addActionListener(e -> {
            facade.clearImportedCalendarEvents();
            loadSchedule();
            JOptionPane.showMessageDialog(this, "Cleared all imported mock calendar events.");
        });

        bar.add(exportPreviewBtn);
        bar.add(exportFileBtn);
        bar.add(loadSampleBtn);
        bar.add(importTextBtn);
        bar.add(importFileBtn);
        bar.add(clearImpBtn);
        return bar;
    }

    private LocalDate parseDate() {
        return LocalDate.parse(dateField.getText().trim());
    }

    private CalendarFormatAdapter selectedAdapter() {
        AdapterOption opt = (AdapterOption) formatBox.getSelectedItem();
        return opt == null ? facade.getCalendarAdapters().get(0) : opt.adapter;
    }

    private DailySchedule fetchCurrentSchedule() {
        LocalDate d = parseDate();
        boolean inactive = includeInactiveBox.isSelected();
        String scope = (String) scopeBox.getSelectedItem();
        if (scope == null || scope.equals("All Campus Resources")) {
            return facade.getDailySchedule(d, inactive);
        }
        if (scope.equals("Current User Bookings")) {
            return facade.getDailyScheduleForCurrentUser(d, inactive);
        }
        String resourceId = scope.substring(0, scope.indexOf(" - ")).trim();
        return facade.getDailyScheduleForResource(d, resourceId, inactive);
    }

    private void loadSchedule() {
        try {
            DailySchedule schedule = fetchCurrentSchedule();
            scheduleModel.setRowCount(0);
            for (CalendarEvent ev : schedule.getEvents()) {
                scheduleModel.addRow(new Object[]{
                        ev.getEventId(),
                        ev.getSlot().getStart().toLocalTime() + " - " + ev.getSlot().getEnd().toLocalTime(),
                        ev.getResourceName(),
                        ev.getTitle(),
                        facade.resolveUserDisplay(ev.getOrganizerId()),
                        ev.getStatus(),
                        ev.isImportedExternal() ? "IMPORTED" : "Campus DB"
                });
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Invalid date format (use YYYY-MM-DD): " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onExportPreview() {
        try {
            DailySchedule schedule = fetchCurrentSchedule();
            String exported = selectedAdapter().exportEvents(schedule.getEvents());
            payloadArea.setText(exported);
            payloadArea.setCaretPosition(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onExportFile() {
        try {
            DailySchedule schedule = fetchCurrentSchedule();
            CalendarFormatAdapter adapter = selectedAdapter();
            JFileChooser chooser = new JFileChooser();
            chooser.setSelectedFile(new File("campus-schedule-" + schedule.getDate() + adapter.getFileExtension()));
            if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                facade.exportScheduleToFile(adapter.getFormatKey(), schedule, chooser.getSelectedFile().toPath());
                JOptionPane.showMessageDialog(this, "Exported " + schedule.size() + " event(s) to "
                        + chooser.getSelectedFile().getAbsolutePath());
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Save failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onLoadSample() {
        try {
            LocalDate d = parseDate();
            String key = selectedAdapter().getFormatKey();
            String sample = "ICS".equalsIgnoreCase(key)
                    ? CalendarSyncService.sampleICalPayload(d)
                    : CalendarSyncService.sampleCsvPayload(d);
            payloadArea.setText(sample);
            payloadArea.setCaretPosition(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error: " + ex.getMessage());
        }
    }

    private void onImportText() {
        try {
            String raw = payloadArea.getText();
            List<CalendarEvent> imported = facade.importMockCalendar(selectedAdapter().getFormatKey(), raw);
            loadSchedule();
            JOptionPane.showMessageDialog(this,
                    "Imported " + imported.size() + " mock calendar event(s) via " + selectedAdapter().getDisplayName() + "!");
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Import failed: " + ex.getMessage(), "Parse Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void onImportFile() {
        JFileChooser chooser = new JFileChooser();
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                List<CalendarEvent> imported = facade.importCalendarFile(
                        selectedAdapter().getFormatKey(), chooser.getSelectedFile().toPath());
                loadSchedule();
                JOptionPane.showMessageDialog(this, "Imported " + imported.size() + " event(s) from file.");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Import file failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    @Override
    public void refreshData() {
        String previous = (String) scopeBox.getSelectedItem();
        scopeBox.removeAllItems();
        scopeBox.addItem("All Campus Resources");
        scopeBox.addItem("Current User Bookings");
        for (ResourceView r : facade.getAllBookableResources()) {
            scopeBox.addItem(r.getId() + " - " + r.getName());
        }
        if (previous != null) scopeBox.setSelectedItem(previous);
        loadSchedule();
        onExportPreview();
    }

    private static final class AdapterOption {
        final CalendarFormatAdapter adapter;
        AdapterOption(CalendarFormatAdapter adapter) { this.adapter = adapter; }
        @Override public String toString() { return adapter.getDisplayName(); }
    }
}
