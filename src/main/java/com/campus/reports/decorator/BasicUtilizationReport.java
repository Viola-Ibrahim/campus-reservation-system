package main.java.com.campus.reports.decorator;

import main.java.com.campus.reports.model.ReportContext;
import main.java.com.campus.reports.model.ResourceUtilizationMetric;

import java.util.List;
import java.util.Objects;

/**
 * DECORATOR pattern — Concrete Component.
 * Produces the core Campus Facility & Equipment Utilization table without optional extras.
 */
public class BasicUtilizationReport implements UtilizationReport {

    private final ReportContext context;

    public BasicUtilizationReport(ReportContext context) {
        this.context = Objects.requireNonNull(context, "context");
    }

    @Override
    public String getTitle() {
        return "Campus Facility & Equipment Utilization Report";
    }

    @Override
    public ReportContext getContext() { return context; }

    @Override
    public List<ResourceUtilizationMetric> getMetrics() { return context.getMetrics(); }

    @Override
    public String generate() {
        StringBuilder sb = new StringBuilder();
        sb.append("[RESOURCE UTILIZATION BREAKDOWN] (")
                .append(context.getFromDate()).append(" to ").append(context.getToDate()).append(")\n");
        sb.append(String.format("%-10s %-26s %8s %8s %8s %7s %7s %7s%n",
                "ID", "Resource", "Booked", "Avail.", "Util.%", "Active", "Cancel", "NoShow"));
        sb.append("----------------------------------------------------------------------------------------\n");
        if (context.getMetrics().isEmpty()) {
            sb.append("  No bookable resources registered in catalog.\n");
        } else {
            for (ResourceUtilizationMetric m : context.getMetrics()) {
                sb.append(String.format("%-10s %-26s %7.1fh %7.1fh %7.1f%% %7d %7d %7d%n",
                        m.getResourceId(),
                        truncate(m.getResourceName(), 26),
                        m.getBookedHours(),
                        m.getAvailableHours(),
                        m.getUtilizationPercent(),
                        m.getActiveOrCompletedCount(),
                        m.getCancelledCount(),
                        m.getNoShowCount()));
            }
        }
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
