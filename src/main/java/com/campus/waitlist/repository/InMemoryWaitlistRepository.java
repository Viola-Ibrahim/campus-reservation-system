package main.java.com.campus.waitlist.repository;

import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryWaitlistRepository implements WaitlistRepository {
    private final Map<String, WaitlistEntry> entries = new LinkedHashMap<>();

    @Override public synchronized void add(WaitlistEntry entry) {
        entries.put(entry.getId(), entry);
    }
    @Override public synchronized Optional<WaitlistEntry> findById(String id) {
        return Optional.ofNullable(entries.get(id));
    }
    @Override public synchronized List<WaitlistEntry> findAll() {
        return new ArrayList<>(entries.values());
    }
    @Override public synchronized List<WaitlistEntry> findWaiting(String resourceId, TimeSlot slot) {
        List<WaitlistEntry> result = new ArrayList<>();
        for (WaitlistEntry entry : entries.values()) {
            if (entry.getStatus() == WaitlistEntry.Status.WAITING
                    && entry.getResourceId().equals(resourceId)
                    && entry.getSlot().equals(slot)) result.add(entry);
        }
        result.sort(Comparator.comparing(WaitlistEntry::getJoinedAt)
                .thenComparing(WaitlistEntry::getId));
        return result;
    }
}
