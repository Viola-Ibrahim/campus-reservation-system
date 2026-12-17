package main.java.com.campus.reports.decorator;

import main.java.com.campus.reports.model.ReportContext;
import main.java.com.campus.reports.model.ResourceUtilizationMetric;

import java.util.List;

/**
 * DECORATOR pattern — Component Interface.
 * Defines the report generation operation shared by {@link BasicUtilizationReport}
 * and all Concrete {@link ReportDecorator} wrappers.
 */
public interface UtilizationReport {

    String getTitle();

    ReportContext getContext();

    List<ResourceUtilizationMetric> getMetrics();

    /** Generates the formatted report content (base table + any wrapped decorator sections). */
    String generate();
}
