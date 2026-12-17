package main.java.com.campus.reports.model;

/** Per-resource utilization and cancellation statistics for a reporting window. */
public final class ResourceUtilizationMetric {

    private final String resourceId;
    private final String resourceName;
    private final double availableHours;
    private final double bookedHours;
    private final int totalBookings;
    private final int activeOrCompletedCount;
    private final int cancelledCount;
    private final int noShowCount;
    private final int rejectedCount;

    public ResourceUtilizationMetric(String resourceId, String resourceName,
                                     double availableHours, double bookedHours,
                                     int totalBookings, int activeOrCompletedCount,
                                     int cancelledCount, int noShowCount, int rejectedCount) {
        this.resourceId = resourceId;
        this.resourceName = resourceName;
        this.availableHours = Math.max(0.0, availableHours);
        this.bookedHours = Math.max(0.0, bookedHours);
        this.totalBookings = totalBookings;
        this.activeOrCompletedCount = activeOrCompletedCount;
        this.cancelledCount = cancelledCount;
        this.noShowCount = noShowCount;
        this.rejectedCount = rejectedCount;
    }

    public String getResourceId() { return resourceId; }
    public String getResourceName() { return resourceName; }
    public double getAvailableHours() { return availableHours; }
    public double getBookedHours() { return bookedHours; }
    public int getTotalBookings() { return totalBookings; }
    public int getActiveOrCompletedCount() { return activeOrCompletedCount; }
    public int getCancelledCount() { return cancelledCount; }
    public int getNoShowCount() { return noShowCount; }
    public int getRejectedCount() { return rejectedCount; }

    public double getUtilizationPercent() {
        if (availableHours <= 0.0) return 0.0;
        return Math.min(100.0, (bookedHours / availableHours) * 100.0);
    }

    public int getLostBookingsCount() {
        return cancelledCount + noShowCount;
    }

    public double getCancellationRatePercent() {
        if (totalBookings <= 0) return 0.0;
        return ((double) (cancelledCount + noShowCount) / totalBookings) * 100.0;
    }
}
