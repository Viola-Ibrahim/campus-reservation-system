package test.java.com.campus.waitlist;

import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistEntryTest {
    private final TimeSlot slot = new TimeSlot(
            LocalDateTime.of(2026, 12, 18, 10, 0),
            LocalDateTime.of(2026, 12, 18, 11, 0));

    @Test void createsEntryInWaitingState() {
        WaitlistEntry entry = new WaitlistEntry("WL-1", "S1", "R1", slot,
                LocalDateTime.of(2026, 12, 17, 8, 0));
        assertEquals("WL-1", entry.getId());
        assertEquals("S1", entry.getUserId());
        assertEquals(WaitlistEntry.Status.WAITING, entry.getStatus());
    }

    @Test void rejectsMissingRequiredDetails() {
        assertThrows(IllegalArgumentException.class, () ->
                new WaitlistEntry(" ", "S1", "R1", slot, LocalDateTime.now()));
        assertThrows(IllegalArgumentException.class, () ->
                new WaitlistEntry("WL-2", "S1", "R1", null, LocalDateTime.now()));
    }

    @Test void statusCanMoveToNotifiedAndBooked() {
        WaitlistEntry entry = new WaitlistEntry("WL-3", "S1", "R1", slot, LocalDateTime.now());
        entry.setStatus(WaitlistEntry.Status.NOTIFIED);
        assertEquals(WaitlistEntry.Status.NOTIFIED, entry.getStatus());
        entry.setStatus(WaitlistEntry.Status.BOOKED);
        assertEquals(WaitlistEntry.Status.BOOKED, entry.getStatus());
    }
}
