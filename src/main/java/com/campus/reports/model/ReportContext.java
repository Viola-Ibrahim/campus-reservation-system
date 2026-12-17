package main.java.com.campus.reports.model;

import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Immutable data snapshot fed into {@code UtilizationReport} and its Decorators.
 * Computes exact per-resource utilization metrics and resolves true lifecycle statuses
 * (distinguishing REJECTED vs CANCELLED vs NO_SHOW when Member 4's service is wired in).
 */
public final class ReportContext {

    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final String generatedBy;
    private final LocalDateTime generatedAt;
    private final List<ResourceView> resources;
    private final List<Reservation> reservationsInRange;
    private final Map<String, LifecycleStatus> lifecycleStatuses;
    private final Function<String, String> userNameResolver;
    private final List<ResourceUtilizationMetric> metrics;

    public ReportContext(LocalDate fromDate, LocalDate toDate, String generatedBy, LocalDateTime generatedAt,
                         List<ResourceView> resources, List<Reservation> allReservations,
                         ApprovalWorkflowService approvalService,
                         Function<String, String> userNameResolver) {
        this.fromDate = Objects.requireNonNull(fromDate, "fromDate");
        this.toDate = Objects.requireNonNull(toDate, "toDate");
        if (toDate.isBefore(fromDate)) {
            throw new IllegalArgumentException("toDate must not be before fromDate");
        }
        this.generatedBy = (generatedBy == null || generatedBy.trim().isEmpty()) ? "Campus Admin" : generatedBy.trim();
        this.generatedAt = generatedAt == null ? LocalDateTime.now() : generatedAt;
        this.resources = Collections.unmodifiableList(new ArrayList<>(resources == null ? Collections.emptyList() : resources));
        this.userNameResolver = userNameResolver != null ? userNameResolver : id -> id;

        Map<String, LifecycleStatus> statusMap = new LinkedHashMap<>();
        if (approvalService != null) {
            statusMap.putAll(approvalService.getAllStatuses());
        }
        this.lifecycleStatuses = Collections.unmodifiableMap(statusMap);

        List<Reservation> filtered = new ArrayList<>();
        if (allReservations != null) {
            for (Reservation r : allReservations) {
                LocalDate startDay = r.getSlot().getStart().toLocalDate();
                if (!startDay.isBefore(fromDate) && !startDay.isAfter(toDate)) {
                    filtered.add(r);
                }
            }
        }
        this.reservationsInRange = Collections.unmodifiableList(filtered);
        this.metrics = Collections.unmodifiableList(computeMetrics());
    }

    public LocalDate getFromDate() { return fromDate; }
    public LocalDate getToDate() { return toDate; }
    public String getGeneratedBy() { return generatedBy; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
    public List<ResourceView> getResources() { return resources; }
    public List<Reservation> getReservationsInRange() { return reservationsInRange; }
    public List<ResourceUtilizationMetric> getMetrics() { return metrics; }

    public long getDayCount() {
        return ChronoUnit.DAYS.between(fromDate, toDate) + 1;
    }

    public String resolveUserName(String userId) {
        return userNameResolver.apply(userId);
    }

    public LifecycleStatus statusOf(Reservation r) {
        LifecycleStatus tracked = lifecycleStatuses.get(r.getId());
        if (tracked != null) return tracked;
        return LifecycleStatus.fromReservationStatus(r.getStatus());
    }

    private List<ResourceUtilizationMetric> computeMetrics() {
        long days = getDayCount();
        Map<String, List<Reservation>> byResource = new LinkedHashMap<>();
        for (ResourceView res : resources) {
            byResource.put(res.getId(), new ArrayList<>());
        }
        for (Reservation r : reservationsInRange) {
            byResource.computeIfAbsent(r.getResourceId(), k -> new ArrayList<>()).add(r);
        }

        List<ResourceUtilizationMetric> out = new ArrayList<>();
        for (ResourceView res : resources) {
            double dailyHours = computeDailyOperatingHours(res);
            double availableHours = dailyHours * days;
            List<Reservation> resBookings = byResource.getOrDefault(res.getId(), Collections.emptyList());

            double bookedHours = 0.0;
            int activeOrCompleted = 0;
            int cancelled = 0;
            int noShow = 0;
            int rejected = 0;

            for (Reservation r : resBookings) {
                LifecycleStatus st = statusOf(r);
                if (st == LifecycleStatus.REJECTED) {
                    rejected++;
                } else if (st == LifecycleStatus.CANCELLED || r.getStatus() == ReservationStatus.CANCELLED) {
                    cancelled++;
                } else if (st == LifecycleStatus.NO_SHOW || r.getStatus() == ReservationStatus.NO_SHOW) {
                    noShow++;
                } else {
                    activeOrCompleted++;
                    bookedHours += r.getSlot().getDuration().toMinutes() / 60.0;
                }
            }

            out.add(new ResourceUtilizationMetric(
                    res.getId(), res.getName(), availableHours, bookedHours,
                    resBookings.size(), activeOrCompleted, cancelled, noShow, rejected));
        }

        out.sort(Comparator.comparingDouble(ResourceUtilizationMetric::getUtilizationPercent).reversed()
                .thenComparing(ResourceUtilizationMetric::getResourceName));
        return out;
    }

    private static double computeDailyOperatingHours(ResourceView res) {
        LocalTime start = res.getOperatingStart();
        LocalTime end = res.getOperatingEnd();
        if (start == null || end == null) return 12.0;
        if (LocalTime.MIDNIGHT.equals(end)) {
            if (LocalTime.MIDNIGHT.equals(start)) return 24.0;
            return (24 * 60 - (start.getHour() * 60 + start.getMinute())) / 60.0;
        }
        long mins = Duration.between(start, end).toMinutes();
        return mins > 0 ? mins / 60.0 : 12.0;
    }
}
