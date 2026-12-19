package main.java.com.campus.gui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;

/** Shared visual styling constants and component factories for the Swing desktop application. */
public final class Theme {

    public static final Color NAVY_HEADER   = new Color(24, 42, 74);
    public static final Color PRIMARY       = new Color(37, 99, 235);
    public static final Color SUCCESS       = new Color(22, 138, 72);
    public static final Color WARNING       = new Color(202, 122, 16);
    public static final Color DANGER        = new Color(198, 40, 40);
    public static final Color SECONDARY     = new Color(71, 85, 105);

    public static final Color BG_APP        = new Color(244, 246, 250);
    public static final Color BG_CARD       = Color.WHITE;
    public static final Color BORDER_SUBTLE = new Color(218, 224, 234);
    public static final Color ROW_ALT       = new Color(248, 250, 253);
    public static final Color TEXT_DARK     = new Color(23, 33, 49);
    public static final Color TEXT_MUTED    = new Color(100, 116, 139);

    public static final Font FONT_TITLE     = new Font("SansSerif", Font.BOLD, 18);
    public static final Font FONT_SECTION   = new Font("SansSerif", Font.BOLD, 14);
    public static final Font FONT_BODY      = new Font("SansSerif", Font.PLAIN, 13);
    public static final Font FONT_BOLD      = new Font("SansSerif", Font.BOLD, 13);
    public static final Font FONT_MONO      = new Font("Monospaced", Font.PLAIN, 12);

    private Theme() {}

    public static JButton styledButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
        return btn;
    }

    public static Border cardBorder(String title) {
        Border outer = BorderFactory.createLineBorder(BORDER_SUBTLE, 1);
        if (title == null || title.isEmpty()) {
            return BorderFactory.createCompoundBorder(outer, BorderFactory.createEmptyBorder(10, 12, 10, 12));
        }
        Border titled = BorderFactory.createTitledBorder(
                outer, " " + title + " ",
                javax.swing.border.TitledBorder.LEFT,
                javax.swing.border.TitledBorder.TOP,
                FONT_SECTION,
                NAVY_HEADER);
        return BorderFactory.createCompoundBorder(titled, BorderFactory.createEmptyBorder(8, 10, 10, 10));
    }

    public static JPanel cardPanel(String title) {
        JPanel p = new JPanel();
        p.setBackground(BG_CARD);
        p.setBorder(cardBorder(title));
        return p;
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(26);
        table.setGridColor(BORDER_SUBTLE);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setSelectionBackground(new Color(219, 234, 254));
        table.setSelectionForeground(TEXT_DARK);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(new Color(235, 240, 248));
        header.setForeground(NAVY_HEADER);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 30));
    }

    public static DefaultTableCellRenderer statusCellRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                String text = value == null ? "" : value.toString().toUpperCase();
                setFont(FONT_BOLD);
                setHorizontalAlignment(JLabel.CENTER);
                if (!isSelected) {
                    if (text.contains("CONFIRMED") || text.contains("CHECKED_IN")
                            || text.contains("APPROVED") || text.contains("BOOKED")) {
                        c.setBackground(new Color(220, 252, 231));
                        c.setForeground(new Color(21, 128, 61));
                    } else if (text.contains("NOTIFIED")) {
                        c.setBackground(new Color(219, 234, 254));
                        c.setForeground(new Color(29, 78, 216));
                    } else if (text.contains("PENDING") || text.contains("AWAITING") || text.contains("WAITING")) {
                        c.setBackground(new Color(254, 243, 199));
                        c.setForeground(new Color(161, 98, 7));
                    } else if (text.contains("REJECTED") || text.contains("NO_SHOW") || text.contains("CANCELLED")
                            || text.contains("EXPIRED")) {
                        c.setBackground(new Color(254, 226, 226));
                        c.setForeground(new Color(185, 28, 28));
                    } else {
                        c.setBackground(row % 2 == 0 ? BG_CARD : ROW_ALT);
                        c.setForeground(TEXT_DARK);
                    }
                }
                return c;
            }
        };
    }

    public static JTextArea monoArea(int rows, int cols, boolean editable) {
        JTextArea area = new JTextArea(rows, cols);
        area.setFont(FONT_MONO);
        area.setEditable(editable);
        area.setBackground(editable ? Color.WHITE : new Color(250, 251, 253));
        area.setForeground(TEXT_DARK);
        area.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        return area;
    }

    public static JScrollPane wrapScroll(JComponent comp) {
        JScrollPane sp = new JScrollPane(comp);
        sp.setBorder(BorderFactory.createLineBorder(BORDER_SUBTLE));
        return sp;
    }
}
