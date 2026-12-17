package main.java.com.campus.waitlist.repository;

import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import java.util.List;
import java.util.Optional;

public interface WaitlistRepository {
    void add(WaitlistEntry entry);
    Optional<WaitlistEntry> findById(String id);
    List<WaitlistEntry> findAll();
    List<WaitlistEntry> findWaiting(String resourceId, TimeSlot slot);
}
