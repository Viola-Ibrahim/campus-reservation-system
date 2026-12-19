package test.java.com.campus.waitlist;

import main.java.com.campus.approvals.service.ApprovalWorkflowService;
import main.java.com.campus.reservations.model.Reservation;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import main.java.com.campus.waitlist.repository.InMemoryWaitlistRepository;
import main.java.com.campus.waitlist.service.NotificationService;
import main.java.com.campus.waitlist.service.WaitlistRules;
import main.java.com.campus.waitlist.service.WaitlistService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import test.java.com.campus.reservations.TestEnv;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.slot;

/** Member 5: queue rules (duplicates, leaving, declining, expiry, eligibility, availability). */
class WaitlistQueueRulesTest {
    private MutableClock clock;
    private TestEnv env;
    private ApprovalWorkflowService approvals;
    private NotificationService notifications;
    private List<Notification> sent;
    private WaitlistService waitlists;

    // switches the tests flip to simulate Member 1 / Member 3 answers
    private String ineligibleUser;
    private boolean slotFree;

    @BeforeEach void setUp() {
        clock = new MutableClock("2026-12-17T08:00:00Z");
        env = new TestEnv();
        approvals = new ApprovalWorkflowService(env.repo, env.provider, clock);
        notifications = new NotificationService(clock);
        sent = new ArrayList<>();
        notifications.addObserver(sent::add);
        ineligibleUser = null;
        slotFree = true;
        waitlists = new WaitlistService(new InMemoryWaitlistRepository(), notifications, clock, new WaitlistRules() {
            @Override public boolean isSlotFree(String resourceId, TimeSlot s) { return slotFree; }
            @Override public Optional<String> ineligibleReason(String userId, String resourceId, TimeSlot s) {
                return userId.equals(ineligibleUser) ? Optional.of("not trained") : Optional.empty();
            }
        });
        waitlists.connectTo(approvals);
    }

    /** A confirmed booking of R1 10-11 owned by student s1, known to the lifecycle. */
    private Reservation bookedRoom(String id) {
        Reservation r = env.seed(id, env.student, env.roomA, slot(10, 11), ReservationStatus.CONFIRMED);
        approvals.submitForApproval(id, env.student);
        return r;
    }

    private void release(Reservation r) { approvals.cancel(r.getId(), env.student, "release"); }

    // ---------- joining ----------

    @Test @DisplayName("the same user cannot join the same slot twice")
    void duplicateJoinRejected() {
        waitlists.join("s2", "R1", slot(10, 11));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> waitlists.join("s2", "R1", slot(10, 11)));
        assertTrue(ex.getMessage().contains("already"));
        assertEquals(1, waitlists.getEntries().size());
    }

    @Test @DisplayName("the same user may wait for a different slot or resource")
    void sameUserDifferentSlotAllowed() {
        waitlists.join("s2", "R1", slot(10, 11));
        waitlists.join("s2", "R1", slot(11, 12));
        waitlists.join("s2", "R2", slot(10, 11));
        assertEquals(3, waitlists.getEntries().size());
    }

    @Test @DisplayName("a slot that already started cannot be waitlisted")
    void pastSlotRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> waitlists.join("s2", "R1", new TimeSlot(
                        TestEnv.DAY.minusDays(3).atTime(10, 0), TestEnv.DAY.minusDays(3).atTime(11, 0))));
    }

    @Test @DisplayName("a join rule (e.g. 'slot is free') can refuse the request")
    void joinRuleCanRefuse() {
        WaitlistService strict = new WaitlistService(new InMemoryWaitlistRepository(), notifications, clock,
                new WaitlistRules() {
                    @Override public Optional<String> checkJoinable(String u, String r, TimeSlot s) {
                        return Optional.of("slot is free");
                    }
                });
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> strict.join("s2", "R1", slot(10, 11)));
        assertEquals("slot is free", ex.getMessage());
        assertTrue(strict.getEntries().isEmpty());
    }

    @Test @DisplayName("a refused join does not burn an entry id")
    void refusedJoinKeepsIdsSequential() {
        waitlists.join("s2", "R1", slot(10, 11));
        assertThrows(IllegalStateException.class, () -> waitlists.join("s2", "R1", slot(10, 11)));
        assertEquals("WL-2", waitlists.join("s3", "R1", slot(10, 11)).getId());
    }

    // ---------- leaving / declining ----------

    @Test @DisplayName("leaving the queue moves everyone behind one place forward and allows re-joining")
    void leavingUpdatesPositions() {
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        WaitlistEntry b = waitlists.join("s3", "R1", slot(10, 11));
        assertEquals(2, waitlists.positionOf(b.getId()));

        assertTrue(waitlists.cancel(a.getId(), "s2"));
        assertEquals(WaitlistEntry.Status.CANCELLED, a.getStatus());
        assertEquals(1, waitlists.positionOf(b.getId()));
        assertEquals(-1, waitlists.positionOf(a.getId()));
        assertDoesNotThrow(() -> waitlists.join("s2", "R1", slot(10, 11)));
    }

    @Test @DisplayName("only the owner can cancel, and only while the entry is active")
    void cancelChecksOwnerAndState() {
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        assertFalse(waitlists.cancel(a.getId(), "s3"));
        assertFalse(waitlists.cancel("missing", "s2"));
        assertTrue(waitlists.cancel(a.getId(), "s2"));
        assertFalse(waitlists.cancel(a.getId(), "s2"));
    }

    @Test @DisplayName("declining an offer passes it straight to the next person in line")
    void decliningPassesOfferOn() {
        Reservation booking = bookedRoom("RES-DECLINE");
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        WaitlistEntry b = waitlists.join("s3", "R1", slot(10, 11));
        release(booking);
        assertEquals(WaitlistEntry.Status.NOTIFIED, a.getStatus());
        assertEquals(WaitlistEntry.Status.WAITING, b.getStatus());

        assertTrue(waitlists.cancel(a.getId(), "s2"));

        assertEquals(WaitlistEntry.Status.NOTIFIED, b.getStatus());
        assertEquals(2, sent.size());
        assertEquals("s3", sent.get(1).getUserId());
    }

    // ---------- expiry ----------

    @Test @DisplayName("an unused offer expires after the hold time and moves to the next user")
    void staleOfferExpires() {
        Reservation booking = bookedRoom("RES-EXPIRE");
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        WaitlistEntry b = waitlists.join("s3", "R1", slot(10, 11));
        release(booking);
        sent.clear();

        clock.advance(Duration.ofMinutes(29));
        assertTrue(waitlists.expireStaleOffers(Duration.ofMinutes(30)).isEmpty());
        assertEquals(WaitlistEntry.Status.NOTIFIED, a.getStatus());

        clock.advance(Duration.ofMinutes(2));
        List<WaitlistEntry> expired = waitlists.expireStaleOffers(Duration.ofMinutes(30));

        assertEquals(1, expired.size());
        assertEquals(WaitlistEntry.Status.EXPIRED, a.getStatus());
        assertEquals(WaitlistEntry.Status.NOTIFIED, b.getStatus());
        assertEquals(2, sent.size());                       // "your offer expired" + the new offer
        assertEquals("s2", sent.get(0).getUserId());
        assertEquals("s3", sent.get(1).getUserId());
    }

    @Test @DisplayName("a booked offer never expires, and WAITING entries are left alone")
    void bookedOrWaitingEntriesDoNotExpire() {
        Reservation booking = bookedRoom("RES-NOEXP");
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        WaitlistEntry b = waitlists.join("s3", "R1", slot(10, 11));
        release(booking);
        assertTrue(waitlists.markBooked(a.getId()));

        clock.advance(Duration.ofHours(5));
        assertTrue(waitlists.expireStaleOffers(Duration.ofMinutes(30)).isEmpty());
        assertEquals(WaitlistEntry.Status.BOOKED, a.getStatus());
        assertEquals(WaitlistEntry.Status.WAITING, b.getStatus());
    }

    @Test @DisplayName("negative hold time is rejected")
    void negativeHoldRejected() {
        assertThrows(IllegalArgumentException.class, () -> waitlists.expireStaleOffers(Duration.ofMinutes(-1)));
    }

    // ---------- eligibility & availability ----------

    @Test @DisplayName("an ineligible user is skipped but keeps their place in line")
    void ineligibleUserSkipped() {
        Reservation booking = bookedRoom("RES-INELIG");
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        WaitlistEntry b = waitlists.join("s3", "R1", slot(10, 11));
        ineligibleUser = "s2";

        release(booking);

        assertEquals(WaitlistEntry.Status.WAITING, a.getStatus());
        assertEquals(1, waitlists.positionOf(a.getId()));
        assertEquals(WaitlistEntry.Status.NOTIFIED, b.getStatus());
        assertEquals("s3", sent.get(0).getUserId());
    }

    @Test @DisplayName("nobody is notified when another booking already took the slot")
    void noOfferWhenSlotTaken() {
        Reservation booking = bookedRoom("RES-TAKEN");
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        slotFree = false;

        release(booking);

        assertTrue(sent.isEmpty());
        assertEquals(WaitlistEntry.Status.WAITING, a.getStatus());
    }

    @Test @DisplayName("only one offer is held per slot, even if the slot is released twice")
    void oneOfferPerSlot() {
        Reservation booking = bookedRoom("RES-ONE");
        waitlists.join("s2", "R1", slot(10, 11));
        WaitlistEntry b = waitlists.join("s3", "R1", slot(10, 11));
        release(booking);
        assertEquals(1, sent.size());

        // a second release event for the very same slot must not offer it to the next person as well
        waitlists.onTransition(booking, new main.java.com.campus.approvals.model.LifecycleEvent(
                java.time.LocalDateTime.now(clock),
                main.java.com.campus.approvals.model.LifecycleStatus.CONFIRMED,
                main.java.com.campus.approvals.model.LifecycleStatus.NO_SHOW, "x", "NO_SHOW", ""));

        assertEquals(1, sent.size());
        assertEquals(WaitlistEntry.Status.WAITING, b.getStatus());
    }

    // ---------- entry state & observers ----------

    @Test @DisplayName("finished entries cannot be put back into the queue")
    void terminalStatusIsFinal() {
        WaitlistEntry e = waitlists.join("s2", "R1", slot(10, 11));
        e.markNotified(java.time.LocalDateTime.now(clock));
        assertNotNull(e.getNotifiedAt());
        e.setStatus(WaitlistEntry.Status.BOOKED);
        assertThrows(IllegalStateException.class, () -> e.setStatus(WaitlistEntry.Status.WAITING));
        assertDoesNotThrow(() -> e.setStatus(WaitlistEntry.Status.BOOKED));   // same status is a no-op
    }

    @Test @DisplayName("a crashing observer neither blocks other observers nor breaks the cancellation")
    void failingObserverIsIsolated() {
        Reservation booking = bookedRoom("RES-BOOM");
        WaitlistEntry a = waitlists.join("s2", "R1", slot(10, 11));
        List<Notification> afterCrash = new ArrayList<>();
        notifications.addObserver(n -> { throw new IllegalStateException("observer boom"); });
        notifications.addObserver(afterCrash::add);

        main.java.com.campus.approvals.model.TransitionResult result =
                approvals.cancel(booking.getId(), env.student, "release");

        assertTrue(result.isSuccess());
        assertEquals(ReservationStatus.CANCELLED, booking.getStatus());
        assertEquals(WaitlistEntry.Status.NOTIFIED, a.getStatus());
        assertEquals(1, afterCrash.size());
    }
}
