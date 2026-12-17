package main.java.com.campus.reservations.command;

import main.java.com.campus.reservations.model.TimeSlot;

/** Immutable description of what a Modify should change. Null fields mean "leave as is". */
public final class ReservationChanges {

    private final TimeSlot slot;
    private final String purpose;
    private final String notes;
    private final Integer attendeesCount;

    private ReservationChanges(TimeSlot slot, String purpose, String notes, Integer attendeesCount) {
        this.slot = slot;
        this.purpose = purpose;
        this.notes = notes;
        this.attendeesCount = attendeesCount;
    }

    public static ReservationChanges none() { return new ReservationChanges(null, null, null, null); }

    public ReservationChanges withSlot(TimeSlot s) { return new ReservationChanges(s, purpose, notes, attendeesCount); }
    public ReservationChanges withPurpose(String p) { return new ReservationChanges(slot, p, notes, attendeesCount); }
    public ReservationChanges withNotes(String n) { return new ReservationChanges(slot, purpose, n, attendeesCount); }
    public ReservationChanges withAttendeesCount(int a) { return new ReservationChanges(slot, purpose, notes, a); }

    public TimeSlot getSlot() { return slot; }
    public String getPurpose() { return purpose; }
    public String getNotes() { return notes; }
    public Integer getAttendeesCount() { return attendeesCount; }

    public boolean isEmpty() {
        return slot == null && purpose == null && notes == null && attendeesCount == null;
    }
}
