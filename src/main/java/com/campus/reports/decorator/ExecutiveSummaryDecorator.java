package main.java.com.campus.reports.decorator;

import main.java.com.campus.reports.model.ResourceUtilizationMetric;

import java.util.List;

/**
 * DECORATOR pattern — Concrete Decorator 3: Executive KPI Summary.
 * Prepends high-level campus utilization KPIs (overall utilization %, total hours booked,
 * highest-demand and underutilized facilities) before the detailed report body.
 */
public class ExecutiveSummaryDecorator extends ReportDecorator {

    public ExecutiveSummaryDecorator(UtilizationReport wrappedReport) {
        super(wrappedReport);
    }

    @Override
    public String generate() {
        List<ResourceUtilizationMetric> metrics = getMetrics();
        double totalBooked = 0.0;
        double totalAvailable = 0.0;
        int totalBookings = 0;
        int totalLost = 0;
        for (ResourceUtilizationMetric m : metrics) {
            totalBooked += m.getBookedHours();
            totalAvailable += m.getAvailableHours();
            totalBookings += m.getTotalBookings();
            totalLost += m.getLostBookingsCount();
        }
        double overallUtil = totalAvailable <= 0.0 ? 0.0 : Math.min(100.0, (totalBooked / totalAvailable) * 100.0);

        StringBuilder sb = new StringBuilder();
        sb.append("[EXECUTIVE KPI SUMMARY]\n");
        sb.append(String.format("  Cataloged Bookable Resources : %d%n", metrics.size()));
        sb.append(String.format("  Total Booked / Available Hrs : %.1fh / %.1fh (Overall Utilization: %.1f%%)%n",
                totalBooked, totalAvailable, overallUtil));
        sb.append(String.format("  Total Bookings / Lost Slots  : %d total (%d cancelled or no-show)%n",
                totalBookings, totalLost));
        if (!metrics.isEmpty()) {
            ResourceUtilizationMetric top = metrics.get(0);
            ResourceUtilizationMetric lowest = metrics.get(metrics.size() - 1);
            sb.append(String.format("  Highest Demand Resource      : %s (%.1f%% utilization, %.1fh booked)%n",
                    top.getResourceName(), top.getUtilizationPercent(), top.getBookedHours()));
            sb.append(String.format("  Lowest Demand Resource       : %s (%.1f%% utilization, %.1fh booked)%n",
                    lowest.getResourceName(), lowest.getUtilizationPercent(), lowest.getBookedHours()));
        }
        sb.append("\n");
        sb.append(super.generate());
        return sb.toString();
    }
}
