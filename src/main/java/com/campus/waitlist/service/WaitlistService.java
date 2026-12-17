package main.java.com.campus.waitlist.service;

import main.java.com.campus.approvals.model.LifecycleEvent;
import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.LifecycleTransitionListener;
import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import main.java.com.campus.waitlist.repository.WaitlistRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

public class WaitlistService implements LifecycleTransitionListener {
    private final WaitlistRepository waitlist;
    private final NotificationService notifications;
    private final Clock clock;
    private final AtomicLong nextId = new AtomicLong(1);

    public WaitlistService(WaitlistRepository waitlist, NotificationService notifications) {
        this(waitlist, notifications, Clock.systemDefaultZone());
    }

    public WaitlistService(WaitlistRepository waitlist, NotificationService notifications, Clock clock) {
        this.waitlist = Objects.requireNonNull(waitlist);
        this.notifications = Objects.requireNonNull(notifications);
        this.clock = Objects.requireNonNull(clock);
    }

    // Register once in the application's composition root; Member 4 attaches it to all lifecycle contexts.
    public void connectTo(ApprovalWorkflowService approvals) {
        approvals.addTransitionListener(this);
    }

    public WaitlistEntry join(String userId, String resourceId, TimeSlot slot) {
        WaitlistEntry entry = new WaitlistEntry("WL-" + nextId.getAndIncrement(), userId,
                resourceId, slot, LocalDateTime.now(clock));
        waitlist.add(entry);
        return entry;
    }

    public List<WaitlistEntry> getEntries() { return waitlist.findAll(); }

    public int positionOf(String entryId) {
        Optional<WaitlistEntry> selected = waitlist.findById(entryId);
        if (!selected.isPresent()) return -1;
        WaitlistEntry entry = selected.get();
        List<WaitlistEntry> queue = waitlist.findWaiting(entry.getResourceId(), entry.getSlot());
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).getId().equals(entryId)) return i + 1;
        }
        return entry.getStatus() == WaitlistEntry.Status.NOTIFIED ? 0 : -1;
    }

    public boolean markBooked(String entryId) {
        Optional<WaitlistEntry> entry = waitlist.findById(entryId);
        if (!entry.isPresent() || entry.get().getStatus() != WaitlistEntry.Status.NOTIFIED) return false;
        entry.get().setStatus(WaitlistEntry.Status.BOOKED);
        return true;
    }

    @Override public void onTransition(Reservation reservation, LifecycleEvent event) {
        LifecycleStatus oldStatus = event.getFromStatus();
        LifecycleStatus newStatus = event.getToStatus();
        if (oldStatus == null || newStatus == null
                || !oldStatus.occupiesSlot() || newStatus.occupiesSlot()) return;

        TimeSlot releasedSlot = reservation.getSlot();
        List<WaitlistEntry> queue = waitlist.findWaiting(reservation.getResourceId(), releasedSlot);
        if (queue.isEmpty()) return;

        WaitlistEntry next = queue.get(0);
        next.setStatus(WaitlistEntry.Status.NOTIFIED);
        notifications.send(next.getUserId(), "A slot is available for "
                + reservation.getResourceId() + " at " + releasedSlot
                + ". Please book it through the normal reservation process.");
    }
}
