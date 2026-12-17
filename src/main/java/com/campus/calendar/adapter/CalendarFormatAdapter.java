package main.java.com.campus.calendar.adapter;

import main.java.com.campus.calendar.model.CalendarEvent;

import java.util.List;

/**
 * ADAPTER pattern — Target Interface.
 * Defines the uniform calendar import/export interface expected by {@code CalendarSyncService}
 * and the GUI, regardless of the underlying external calendar format (iCal, CSV, etc.).
 */
public interface CalendarFormatAdapter {

    String getFormatKey();

    String getDisplayName();

    String getFileExtension();

    String exportEvents(List<CalendarEvent> events);

    List<CalendarEvent> importEvents(String rawContent);
}
