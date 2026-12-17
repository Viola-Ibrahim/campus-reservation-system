package main.java.com.campus.calendar.adaptee;

import java.util.ArrayList;
import java.util.List;

/**
 * ADAPTER pattern — Adaptee 2 (CSV spreadsheet codec).
 * Works purely with raw header arrays and string matrix rows, incompatible with
 * the campus system's {@code CalendarEvent} domain interface.
 */
public class CsvScheduleCodec {

    /** Encodes a header row and tabular string rows into RFC 4180 CSV text. */
    public String encodeTable(String[] headers, List<String[]> rows) {
        StringBuilder sb = new StringBuilder();
        if (headers != null && headers.length > 0) {
            sb.append(joinRow(headers)).append("\n");
        }
        if (rows != null) {
            for (String[] row : rows) {
                sb.append(joinRow(row)).append("\n");
            }
        }
        return sb.toString();
    }

    /** Decodes CSV text into raw rows (including header row if present). */
    public List<String[]> decodeTable(String csvText) {
        List<String[]> table = new ArrayList<>();
        if (csvText == null || csvText.trim().isEmpty()) {
            return table;
        }
        String[] lines = csvText.replace("\r\n", "\n").replace("\r", "\n").split("\n");
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                table.add(parseCsvLine(line));
            }
        }
        return table;
    }

    private static String joinRow(String[] cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(escapeCell(cells[i]));
        }
        return sb.toString();
    }

    private static String escapeCell(String cell) {
        if (cell == null) return "";
        if (cell.contains(",") || cell.contains("\"") || cell.contains("\n")) {
            return "\"" + cell.replace("\"", "\"\"") + "\"";
        }
        return cell;
    }

    private static String[] parseCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    cells.add(current.toString().trim());
                    current.setLength(0);
                } else {
                    current.append(c);
                }
            }
        }
        cells.add(current.toString().trim());
        return cells.toArray(new String[0]);
    }
}
