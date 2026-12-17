package test.java.com.campus.waitlist;

import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import main.java.com.campus.waitlist.repository.InMemoryWaitlistRepository;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class WaitlistRepositoryTest {
    private TimeSlot slot(int start, int end) {
        return new TimeSlot(LocalDateTime.of(2026,12,18,start,0),
                LocalDateTime.of(2026,12,18,end,0));
    }
    private WaitlistEntry entry(String id, String user, String resource, TimeSlot slot, int minute) {
        return new WaitlistEntry(id,user,resource,slot,LocalDateTime.of(2026,12,17,8,minute));
    }

    @Test void findsEntriesByIdAndReturnsAllEntries() {
        InMemoryWaitlistRepository repo = new InMemoryWaitlistRepository();
        WaitlistEntry first = entry("WL-1","S1","R1",slot(10,11),0);
        repo.add(first);
        assertSame(first, repo.findById("WL-1").orElse(null));
        assertEquals(1, repo.findAll().size());
        assertFalse(repo.findById("missing").isPresent());
    }

    @Test void returnsOnlyWaitingEntriesForSameResourceAndSlotInFifoOrder() {
        InMemoryWaitlistRepository repo = new InMemoryWaitlistRepository();
        WaitlistEntry later = entry("WL-2","S2","R1",slot(10,11),10);
        WaitlistEntry first = entry("WL-1","S1","R1",slot(10,11),0);
        WaitlistEntry otherResource = entry("WL-3","S3","R2",slot(10,11),1);
        WaitlistEntry otherTime = entry("WL-4","S4","R1",slot(11,12),2);
        WaitlistEntry alreadyNotified = entry("WL-5","S5","R1",slot(10,11),3);
        alreadyNotified.setStatus(WaitlistEntry.Status.NOTIFIED);
        repo.add(later); repo.add(first); repo.add(otherResource); repo.add(otherTime); repo.add(alreadyNotified);

        List<WaitlistEntry> result = repo.findWaiting("R1", slot(10,11));
        assertEquals(2, result.size());
        assertEquals("WL-1", result.get(0).getId());
        assertEquals("WL-2", result.get(1).getId());
    }
}
