package main.java.com.campus.calendar.demo;

import main.java.com.campus.calendar.model.CalendarEvent;
import main.java.com.campus.calendar.model.DailySchedule;
import main.java.com.campus.calendar.service.CalendarSyncService;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reports.decorator.UtilizationReport;
import main.java.com.campus.reports.model.ReportOptions;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Runnable end-to-end scenarios for Member 6 (Adapter + Decorator + Facade):
 * daily schedules, iCal/CSV export & mock import, and dynamically stacked utilization/cancellation reports.
 */
public final class CalendarReportsDemo {

    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    public static void main(String[] args) {
        CampusSystemFacade facade = CampusSystemFacade.createWithDemoData(FIXED_CLOCK);
        LocalDate demoDay = facade.getDefaultDemoDate();

        System.out.println("=== 1. Daily Schedule (Before Mock Import) ===");
        DailySchedule before = facade.getDailySchedule(demoDay, true);
        System.out.print(before.formatText());

        System.out.println("\n=== 2. Adapter Pattern: Export to iCalendar (.ics) ===");
        String ics = facade.exportDailySchedule("ICS", demoDay, false);
        System.out.println(ics);

        System.out.println("=== 3. Adapter Pattern: Export to CSV (.csv) ===");
        String csv = facade.exportDailySchedule("CSV", demoDay, false);
        System.out.println(csv);

        System.out.println("=== 4. Adapter Pattern: Import Mock .ics and .csv Events ===");
        List<CalendarEvent> fromIcs = facade.importMockCalendar("ICS", CalendarSyncService.sampleICalPayload(demoDay));
        List<CalendarEvent> fromCsv = facade.importMockCalendar("CSV", CalendarSyncService.sampleCsvPayload(demoDay));
        System.out.println("  Imported from ICS: " + fromIcs.size() + " event(s)");
        System.out.println("  Imported from CSV: " + fromCsv.size() + " event(s)");
        System.out.print(facade.getDailySchedule(demoDay, false).formatText());

        System.out.println("\n=== 5. Decorator Pattern: Basic Report Only ===");
        UtilizationReport basic = facade.generateUtilizationReport(demoDay, demoDay, ReportOptions.basicOnly());
        System.out.println(basic.generate());

        System.out.println("=== 6. Decorator Pattern: Full Decorated Report (Header + Summary + Cancellations + Peak Hours) ===");
        UtilizationReport full = facade.generateUtilizationReport(demoDay, demoDay, ReportOptions.full());
        System.out.println(full.generate());
    }
}
