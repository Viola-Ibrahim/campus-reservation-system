package test.java.com.campus.member6;

import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reports.decorator.BasicUtilizationReport;
import main.java.com.campus.reports.decorator.ExecutiveSummaryDecorator;
import main.java.com.campus.reports.decorator.FrequentCancellationsDecorator;
import main.java.com.campus.reports.decorator.HeaderFooterDecorator;
import main.java.com.campus.reports.decorator.PeakHoursDecorator;
import main.java.com.campus.reports.decorator.UtilizationReport;
import main.java.com.campus.reports.model.ReportContext;
import main.java.com.campus.reports.model.ReportOptions;
import main.java.com.campus.reports.model.ResourceUtilizationMetric;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class UtilizationReportDecoratorTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    @Test
    @DisplayName("BasicUtilizationReport calculates exact booked hours, utilization %, and status counts")
    void basicUtilizationMetrics() {
        CampusSystemFacade facade = CampusSystemFacade.createWithDemoData(CLOCK);
        LocalDate d = facade.getDefaultDemoDate();

        UtilizationReport basic = facade.generateUtilizationReport(d, d, ReportOptions.basicOnly());
        String output = basic.generate();

        assertTrue(output.contains("[RESOURCE UTILIZATION BREAKDOWN]"));
        assertFalse(output.contains("[FREQUENT CANCELLATIONS"));
        assertFalse(output.contains("[PEAK HOURS"));
        assertFalse(output.contains("[EXECUTIVE KPI SUMMARY]"));

        // L-101 has 2 active bookings (10-12 TA pending + 14-16 Admin confirmed) = 4.0h out of 8.0h (09-17) => 50.0%
        ResourceUtilizationMetric labMetric = basic.getMetrics().stream()
                .filter(m -> m.getResourceId().equals("L-101"))
                .findFirst().orElseThrow(AssertionError::new);
        assertEquals(4.0, labMetric.getBookedHours(), 0.01);
        assertEquals(8.0, labMetric.getAvailableHours(), 0.01);
        assertEquals(50.0, labMetric.getUtilizationPercent(), 0.01);
        assertEquals(2, labMetric.getActiveOrCompletedCount());

        // R-101 has 1 checked-in booking (09-11 = 2h) and 1 no-show (14-16)
        ResourceUtilizationMetric roomAMetric = basic.getMetrics().stream()
                .filter(m -> m.getResourceId().equals("R-101"))
                .findFirst().orElseThrow(AssertionError::new);
        assertEquals(2.0, roomAMetric.getBookedHours(), 0.01);
        assertEquals(1, roomAMetric.getNoShowCount());
    }

    @Test
    @DisplayName("Concrete Decorators dynamically attach sections in any runtime combination")
    void decoratorStackingCombinations() {
        CampusSystemFacade facade = CampusSystemFacade.createWithDemoData(CLOCK);
        LocalDate d = facade.getDefaultDemoDate();
        ReportContext ctx = facade.getReportService().buildContext(d, d, "Admin (ADMIN)");

        // Wrap only FrequentCancellationsDecorator around BasicUtilizationReport
        UtilizationReport cancelOnly = new FrequentCancellationsDecorator(new BasicUtilizationReport(ctx));
        String cancelText = cancelOnly.generate();
        assertTrue(cancelText.contains("[RESOURCE UTILIZATION BREAKDOWN]"));
        assertTrue(cancelText.contains("[FREQUENT CANCELLATIONS & NO-SHOW ANALYSIS]"));
        assertTrue(cancelText.contains("[FLAGGED - FREQUENT]")); // Ahmed has 2 cancelled bookings
        assertFalse(cancelText.contains("[PEAK HOURS"));

        // Wrap all 4 Decorators dynamically
        UtilizationReport full = new HeaderFooterDecorator(
                new ExecutiveSummaryDecorator(
                        new PeakHoursDecorator(
                                new FrequentCancellationsDecorator(
                                        new BasicUtilizationReport(ctx)))));
        String fullText = full.generate();
        assertTrue(fullText.contains("CAMPUS FACILITY & EQUIPMENT UTILIZATION REPORT"));
        assertTrue(fullText.contains("[EXECUTIVE KPI SUMMARY]"));
        assertTrue(fullText.contains("[RESOURCE UTILIZATION BREAKDOWN]"));
        assertTrue(fullText.contains("[FREQUENT CANCELLATIONS & NO-SHOW ANALYSIS]"));
        assertTrue(fullText.contains("[PEAK HOURS & DEMAND DISTRIBUTION]"));
        assertTrue(fullText.contains("END OF REPORT"));
    }

    @Test
    @DisplayName("ReportContext rejects inverted date range (toDate before fromDate)")
    void invalidDateRangeRejected() {
        CampusSystemFacade facade = CampusSystemFacade.createWithDemoData(CLOCK);
        LocalDate d = facade.getDefaultDemoDate();
        assertThrows(IllegalArgumentException.class,
                () -> facade.generateUtilizationReport(d.plusDays(2), d, ReportOptions.full()));
    }
}
