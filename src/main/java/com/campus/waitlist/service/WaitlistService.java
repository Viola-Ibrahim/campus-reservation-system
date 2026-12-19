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
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Member 5 - FIFO waitlists. Acts as an OBSERVER of Member 4's lifecycle transitions
 * ({@link LifecycleTransitionListener}) and as the publisher of notifications through
 * {@link NotificationService}.
 *
 * <p>Rules: one active entry per user/resource/slot; the oldest eligible WAITING entry gets the
 * offer when a slot is released; an unused offer can be declined or can expire, after which it
 * moves on to the next person in line. A notification never books the slot by itself.
 */
public class WaitlistService implements LifecycleTransitionListener {
    private final WaitlistRepository waitlist;
    private final NotificationService notifications;
    private final Clock clock;
    private final WaitlistRules rules;
    private final AtomicLong nextId = new AtomicLong(1);

    public WaitlistService(WaitlistRepository waitlist, NotificationService notifications) {
        this(waitlist, notifications, Clock.systemDefaultZone());
    }

    public WaitlistService(WaitlistRepository waitlist, NotificationService notifications, Clock clock) {
        this(waitlist, notifications, clock, WaitlistRules.NONE);
    }

    public WaitlistService(WaitlistRepository waitlist, NotificationService notifications,
                           Clock clock, WaitlistRules rules) {
        this.waitlist = Objects.requireNonNull(waitlist);
        this.notifications = Objects.requireNonNull(notifications);
        this.clock = Objects.requireNonNull(clock);
        this.rules = Objects.requireNonNull(rules);
    }

    // Register once in the application's composition root; Member 4 attaches it to all lifecycle contexts.
    public void connectTo(ApprovalWorkflowService approvals) {
        approvals.addTransitionListener(this);
    }

    /**
     * Adds the user to the back of the queue.
     * @throws IllegalArgumentException if the details or the slot are invalid or the slot is in the past
     * @throws IllegalStateException    if the user is already waiting for this slot, or a rule
     *                                  (e.g. "the slot is free, book it directly") forbids joining
     */
    public synchronized WaitlistEntry join(String userId, String resourceId, TimeSlot slot) {
        LocalDateTime now = LocalDateTime.now(clock);
        WaitlistEntry entry = new WaitlistEntry("WL-" + nextId.get(), userId,
                resourceId, slot, now);                       // validates the arguments
        if (slot.getStart().isBefore(now)) {
            throw new IllegalArgumentException("Cannot join the waitlist for a time slot in the past");
        }
        for (WaitlistEntry existing : waitlist.findAll()) {
            if (existing.getStatus().isActive()
                    && existing.getUserId().equals(userId)
                    && existing.getResourceId().equals(resourceId)
                    && existing.getSlot().equals(slot)) {
                throw new IllegalStateException("You are already on the waitlist for this slot ("
                        + existing.getId() + ")");
            }
        }
        Optional<String> blocked = rules.checkJoinable(userId, resourceId, slot);
        if (blocked.isPresent()) throw new IllegalStateException(blocked.get());

        nextId.incrementAndGet();
        waitlist.add(entry);
        return entry;
    }

    public List<WaitlistEntry> getEntries() { return waitlist.findAll(); }

    /** 1-based FIFO position while WAITING, 0 while holding an offer (NOTIFIED), otherwise -1. */
    public synchronized int positionOf(String entryId) {
        Optional<WaitlistEntry> selected = waitlist.findById(entryId);
        if (!selected.isPresent()) return -1;
        WaitlistEntry entry = selected.get();
        List<WaitlistEntry> queue = waitlist.findWaiting(entry.getResourceId(), entry.getSlot());
        for (int i = 0; i < queue.size(); i++) {
            if (queue.get(i).getId().equals(entryId)) return i + 1;
        }
        return entry.getStatus() == WaitlistEntry.Status.NOTIFIED ? 0 : -1;
    }

    public synchronized boolean markBooked(String entryId) {
        Optional<WaitlistEntry> entry = waitlist.findById(entryId);
        if (!entry.isPresent() || entry.get().getStatus() != WaitlistEntry.Status.NOTIFIED) return false;
        entry.get().setStatus(WaitlistEntry.Status.BOOKED);
        return true;
    }

    /**
     * The owner leaves the queue (WAITING) or declines an offer (NOTIFIED). A declined offer is
     * passed straight on to the next person in line.
     * @return true if the entry was active and owned by {@code userId}
     */
    public synchronized boolean cancel(String entryId, String userId) {
        Optional<WaitlistEntry> found = waitlist.findById(entryId);
        if (!found.isPresent()) return false;
        WaitlistEntry entry = found.get();
        if (!entry.getUserId().equals(userId) || !entry.getStatus().isActive()) return false;
        boolean hadOffer = entry.getStatus() == WaitlistEntry.Status.NOTIFIED;
        entry.setStatus(WaitlistEntry.Status.CANCELLED);
        if (hadOffer) offerSlot(entry.getResourceId(), entry.getSlot());
        return true;
    }

    /**
     * Expires every offer that has been waiting longer than {@code holdTime} and passes each slot
     * to the next person in line. Call it periodically (the GUI offers a button for it).
     * @return the entries that expired
     */
    public synchronized List<WaitlistEntry> expireStaleOffers(Duration holdTime) {
        Objects.requireNonNull(holdTime, "holdTime");
        if (holdTime.isNegative()) throw new IllegalArgumentException("holdTime must not be negative");
        LocalDateTime now = LocalDateTime.now(clock);
        List<WaitlistEntry> expired = new ArrayList<>();
        for (WaitlistEntry entry : waitlist.findAll()) {
            LocalDateTime sent = entry.getNotifiedAt();
            if (entry.getStatus() == WaitlistEntry.Status.NOTIFIED && sent != null
                    && !sent.plus(holdTime).isAfter(now)) {
                entry.setStatus(WaitlistEntry.Status.EXPIRED);
                notifications.send(entry.getUserId(), "Your offer for " + entry.getResourceId() + " at "
                        + entry.getSlot() + " expired because it was not booked in time.");
                expired.add(entry);
            }
        }
        for (WaitlistEntry entry : expired) offerSlot(entry.getResourceId(), entry.getSlot());
        return expired;
    }

    @Override public synchronized void onTransition(Reservation reservation, LifecycleEvent event) {
        LifecycleStatus oldStatus = event.getFromStatus();
        LifecycleStatus newStatus = event.getToStatus();
        if (oldStatus == null || newStatus == null
                || !oldStatus.occupiesSlot() || newStatus.occupiesSlot()) return;
        offerSlot(reservation.getResourceId(), reservation.getSlot());
    }

    /** Offers a released slot to the oldest eligible WAITING user, unless it is taken or already offered. */
    private void offerSlot(String resourceId, TimeSlot slot) {
        for (WaitlistEntry other : waitlist.findAll()) {
            if (other.getStatus() == WaitlistEntry.Status.NOTIFIED
                    && other.getResourceId().equals(resourceId) && other.getSlot().equals(slot)) {
                return;                                   // somebody is already holding the offer
            }
        }
        if (!rules.isSlotFree(resourceId, slot)) return;  // another booking took the slot meanwhile

        for (WaitlistEntry candidate : waitlist.findWaiting(resourceId, slot)) {
            if (rules.ineligibleReason(candidate.getUserId(), resourceId, slot).isPresent()) {
                continue;                                 // keeps its place in line, just skipped now
            }
            candidate.markNotified(LocalDateTime.now(clock));
            notifications.send(candidate.getUserId(), "A slot is available for "
                    + resourceId + " at " + slot
                    + ". Please book it through the normal reservation process.");
            return;
        }
    }
}
