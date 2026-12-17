package main.java.com.campus.reports.model;

/** Toggle flags allowing the GUI or client to compose any combination of report Decorators at runtime. */
public final class ReportOptions {

    private boolean includeHeaderFooter = true;
    private boolean includeExecutiveSummary = true;
    private boolean includeFrequentCancellations = true;
    private boolean includePeakHours = true;

    public static ReportOptions basicOnly() {
        return new ReportOptions()
                .withHeaderFooter(false)
                .withExecutiveSummary(false)
                .withFrequentCancellations(false)
                .withPeakHours(false);
    }

    public static ReportOptions full() {
        return new ReportOptions();
    }

    public ReportOptions withHeaderFooter(boolean value) { this.includeHeaderFooter = value; return this; }
    public ReportOptions withExecutiveSummary(boolean value) { this.includeExecutiveSummary = value; return this; }
    public ReportOptions withFrequentCancellations(boolean value) { this.includeFrequentCancellations = value; return this; }
    public ReportOptions withPeakHours(boolean value) { this.includePeakHours = value; return this; }

    public boolean isIncludeHeaderFooter() { return includeHeaderFooter; }
    public boolean isIncludeExecutiveSummary() { return includeExecutiveSummary; }
    public boolean isIncludeFrequentCancellations() { return includeFrequentCancellations; }
    public boolean isIncludePeakHours() { return includePeakHours; }
}
