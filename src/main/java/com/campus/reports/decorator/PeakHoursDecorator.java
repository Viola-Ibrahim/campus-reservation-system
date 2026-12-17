package main.java.com.campus.reports.decorator;

import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.reports.model.ReportContext;
import main.java.com.campus.reservations.model.Reservation;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;

/**
 * DECORATOR pattern — Concrete Decorator 2: Peak Hours & Demand Distribution.
 * Appends an hourly demand chart showing the busiest hours of the day across active/confirmed bookings.
 */
public class PeakHoursDecorator extends ReportDecorator {

    public PeakHoursDecorator(UtilizationReport wrappedReport) {
        super(wrappedReport);
    }

    @Override
    public String generate() {
        String base = super.generate();
        ReportContext ctx = getContext();

        Map<Integer, Integer> hourCounts = new TreeMap<>();
        for (Reservation r : ctx.getReservationsInRange()) {
            LifecycleStatus st = ctx.statusOf(r);
            if (!st.occupiesSlot()) continue;
            LocalDateTime cursor = r.getSlot().getStart();
            LocalDateTime end = r.getSlot().getEnd();
            while (cursor.isBefore(end)) {
                hourCounts.merge(cursor.getHour(), 1, Integer::sum);
                cursor = cursor.plusHours(1);
            }
        }

        StringBuilder sb = new StringBuilder(base);
        sb.append("\n[PEAK HOURS & DEMAND DISTRIBUTION]\n");
        if (hourCounts.isEmpty()) {
            sb.append("  No active bookings in this reporting period.\n");
            return sb.toString();
        }

        int peakHour = -1;
        int peakCount = -1;
        for (Map.Entry<Integer, Integer> e : hourCounts.entrySet()) {
            if (e.getValue() > peakCount) {
                peakCount = e.getValue();
                peakHour = e.getKey();
            }
        }
        sb.append(String.format("  Busiest Hour: %02d:00-%02d:00 (%d active booking slot(s))%n",
                peakHour, (peakHour + 1) % 24, peakCount));

        for (Map.Entry<Integer, Integer> e : hourCounts.entrySet()) {
            StringBuilder bar = new StringBuilder();
            for (int i = 0; i < e.getValue(); i++) bar.append("#");
            sb.append(String.format("    %02d:00-%02d:00 | %-15s (%d)%n",
                    e.getKey(), (e.getKey() + 1) % 24, bar, e.getValue()));
        }
        return sb.toString();
    }
}
