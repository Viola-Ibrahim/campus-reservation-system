package main.java.com.campus.reports.decorator;

import main.java.com.campus.reports.model.ReportContext;
import main.java.com.campus.reports.model.ResourceUtilizationMetric;

import java.util.List;
import java.util.Objects;

/**
 * DECORATOR pattern — Abstract Decorator.
 * Implements {@link UtilizationReport} and holds a reference to the wrapped {@link UtilizationReport}
 * so extra report sections can be attached dynamically in any combination without subclass explosion.
 */
public abstract class ReportDecorator implements UtilizationReport {

    protected final UtilizationReport wrappedReport;

    protected ReportDecorator(UtilizationReport wrappedReport) {
        this.wrappedReport = Objects.requireNonNull(wrappedReport, "wrappedReport");
    }

    @Override
    public String getTitle() {
        return wrappedReport.getTitle();
    }

    @Override
    public ReportContext getContext() {
        return wrappedReport.getContext();
    }

    @Override
    public List<ResourceUtilizationMetric> getMetrics() {
        return wrappedReport.getMetrics();
    }

    @Override
    public String generate() {
        return wrappedReport.generate();
    }
}
