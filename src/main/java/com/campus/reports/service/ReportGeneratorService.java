package main.java.com.campus.reports.service;

import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.reports.decorator.BasicUtilizationReport;
import main.java.com.campus.reports.decorator.ExecutiveSummaryDecorator;
import main.java.com.campus.reports.decorator.FrequentCancellationsDecorator;
import main.java.com.campus.reports.decorator.HeaderFooterDecorator;
import main.java.com.campus.reports.decorator.PeakHoursDecorator;
import main.java.com.campus.reports.decorator.UtilizationReport;
import main.java.com.campus.reports.model.ReportContext;
import main.java.com.campus.reports.model.ReportOptions;
import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.repository.ReservationRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Objects;
import java.util.function.Function;

/**
 * Composes {@link UtilizationReport} Decorator stacks dynamically at runtime based on {@link ReportOptions}.
 */
public class ReportGeneratorService {

    private final ResourceProvider resourceProvider;
    private final ReservationRepository reservationRepository;
    private final ApprovalWorkflowService approvalService;
    private final Function<String, String> userNameResolver;
    private final Clock clock;

    public ReportGeneratorService(ResourceProvider resourceProvider,
                                  ReservationRepository reservationRepository,
                                  ApprovalWorkflowService approvalService,
                                  Function<String, String> userNameResolver,
                                  Clock clock) {
        this.resourceProvider = Objects.requireNonNull(resourceProvider, "resourceProvider");
        this.reservationRepository = Objects.requireNonNull(reservationRepository, "reservationRepository");
        this.approvalService = approvalService;
        this.userNameResolver = userNameResolver != null ? userNameResolver : id -> id;
        this.clock = clock != null ? clock : Clock.systemDefaultZone();
    }

    public ReportContext buildContext(LocalDate fromDate, LocalDate toDate, String generatedBy) {
        return new ReportContext(
                fromDate,
                toDate,
                generatedBy,
                LocalDateTime.now(clock),
                new ArrayList<>(resourceProvider.findAll()),
                reservationRepository.findAll(),
                approvalService,
                userNameResolver);
    }

    /** Dynamically wraps {@link BasicUtilizationReport} with the selected Decorators. */
    public UtilizationReport buildReport(LocalDate fromDate, LocalDate toDate, String generatedBy,
                                         ReportOptions options) {
        ReportContext ctx = buildContext(fromDate, toDate, generatedBy);
        ReportOptions opts = options == null ? ReportOptions.full() : options;

        UtilizationReport report = new BasicUtilizationReport(ctx);
        if (opts.isIncludeFrequentCancellations()) {
            report = new FrequentCancellationsDecorator(report);
        }
        if (opts.isIncludePeakHours()) {
            report = new PeakHoursDecorator(report);
        }
        if (opts.isIncludeExecutiveSummary()) {
            report = new ExecutiveSummaryDecorator(report);
        }
        if (opts.isIncludeHeaderFooter()) {
            report = new HeaderFooterDecorator(report);
        }
        return report;
    }

    public void exportReportToFile(UtilizationReport report, Path filePath) throws IOException {
        Objects.requireNonNull(report, "report");
        Files.write(filePath, report.generate().getBytes(StandardCharsets.UTF_8));
    }
}
