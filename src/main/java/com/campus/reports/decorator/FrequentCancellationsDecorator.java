package main.java.com.campus.reports.decorator;

import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.reports.model.ReportContext;
import main.java.com.campus.reports.model.ResourceUtilizationMetric;
import main.java.com.campus.reservations.model.Reservation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DECORATOR pattern — Concrete Decorator 1: Frequent Cancellations & No-Show Analysis.
 * Appends cancellation/no-show rates, flagged resources, and users with repeat cancellations/no-shows.
 */
public class FrequentCancellationsDecorator extends ReportDecorator {

    private final int frequentThreshold;

    public FrequentCancellationsDecorator(UtilizationReport wrappedReport) {
        this(wrappedReport, 2);
    }

    public FrequentCancellationsDecorator(UtilizationReport wrappedReport, int frequentThreshold) {
        super(wrappedReport);
        this.frequentThreshold = Math.max(1, frequentThreshold);
    }

    @Override
    public String generate() {
        String base = super.generate();
        ReportContext ctx = getContext();

        int total = ctx.getReservationsInRange().size();
        int cancelled = 0;
        int noShow = 0;
        int rejected = 0;
        Map<String, Integer> userLostCounts = new LinkedHashMap<>();

        for (Reservation r : ctx.getReservationsInRange()) {
            LifecycleStatus st = ctx.statusOf(r);
            if (st == LifecycleStatus.CANCELLED) {
                cancelled++;
                userLostCounts.merge(r.getUserId(), 1, Integer::sum);
            } else if (st == LifecycleStatus.NO_SHOW) {
                noShow++;
                userLostCounts.merge(r.getUserId(), 1, Integer::sum);
            } else if (st == LifecycleStatus.REJECTED) {
                rejected++;
            }
        }

        double lostRate = total == 0 ? 0.0 : ((double) (cancelled + noShow) / total) * 100.0;

        StringBuilder sb = new StringBuilder(base);
        sb.append("\n[FREQUENT CANCELLATIONS & NO-SHOW ANALYSIS]\n");
        sb.append(String.format("  Total Reservations: %d | Cancelled: %d | No-Shows: %d | Rejected: %d | Cancel+NoShow Rate: %.1f%%%n",
                total, cancelled, noShow, rejected, lostRate));

        // Resources ordered by cancellations + no-shows
        List<ResourceUtilizationMetric> problemResources = new ArrayList<>();
        for (ResourceUtilizationMetric m : getMetrics()) {
            if (m.getLostBookingsCount() > 0) {
                problemResources.add(m);
            }
        }
        problemResources.sort(Comparator.comparingInt(ResourceUtilizationMetric::getLostBookingsCount).reversed()
                .thenComparingDouble(ResourceUtilizationMetric::getCancellationRatePercent).reversed());

        sb.append("  Resources with Cancellations / No-Shows:\n");
        if (problemResources.isEmpty()) {
            sb.append("    None recorded in this period.\n");
        } else {
            for (ResourceUtilizationMetric m : problemResources) {
                String flag = m.getLostBookingsCount() >= frequentThreshold ? " [FREQUENT]" : "";
                sb.append(String.format("    - %s (%s): %d cancelled, %d no-show (%.1f%% of %d bookings)%s%n",
                        m.getResourceName(), m.getResourceId(),
                        m.getCancelledCount(), m.getNoShowCount(),
                        m.getCancellationRatePercent(), m.getTotalBookings(), flag));
            }
        }

        // Users ordered by cancellations + no-shows
        List<Map.Entry<String, Integer>> userEntries = new ArrayList<>(userLostCounts.entrySet());
        userEntries.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        sb.append("  Users with Cancellations / No-Shows:\n");
        if (userEntries.isEmpty()) {
            sb.append("    None recorded in this period.\n");
        } else {
            for (Map.Entry<String, Integer> e : userEntries) {
                String flag = e.getValue() >= frequentThreshold ? " [FLAGGED - FREQUENT]" : "";
                sb.append(String.format("    - %s: %d cancelled/no-show reservation(s)%s%n",
                        ctx.resolveUserName(e.getKey()), e.getValue(), flag));
            }
        }
        return sb.toString();
    }
}
