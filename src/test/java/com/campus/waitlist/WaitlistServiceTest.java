package test.java.com.campus.waitlist;

import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import main.java.com.campus.waitlist.repository.InMemoryWaitlistRepository;
import main.java.com.campus.waitlist.service.NotificationService;
import main.java.com.campus.waitlist.service.WaitlistService;
import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistServiceTest {
    private TimeSlot slot() {
        return new TimeSlot(java.time.LocalDateTime.of(2026,12,18,10,0),
                java.time.LocalDateTime.of(2026,12,18,11,0));
    }

    @Test void joiningCreatesWaitingEntriesAndPositions() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);
        WaitlistService service = new WaitlistService(
                new InMemoryWaitlistRepository(), new NotificationService(clock), clock);

        WaitlistEntry first = service.join("S1", "R1", slot());
        WaitlistEntry second = service.join("S2", "R1", slot());

        assertEquals(WaitlistEntry.Status.WAITING, first.getStatus());
        assertEquals(1, service.positionOf(first.getId()));
        assertEquals(2, service.positionOf(second.getId()));
        assertEquals(-1, service.positionOf("missing"));
    }

    @Test void onlyNotifiedEntryCanBeMarkedBooked() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);
        WaitlistService service = new WaitlistService(
                new InMemoryWaitlistRepository(), new NotificationService(clock), clock);
        WaitlistEntry entry = service.join("S1", "R1", slot());

        assertFalse(service.markBooked(entry.getId()));
        entry.setStatus(WaitlistEntry.Status.NOTIFIED);
        assertTrue(service.markBooked(entry.getId()));
        assertEquals(WaitlistEntry.Status.BOOKED, entry.getStatus());
        assertFalse(service.markBooked("missing"));
    }
}
