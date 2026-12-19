package test.java.com.campus.waitlist;

import main.java.com.campus.approvals.model.LifecycleStatus;
import main.java.com.campus.approvals.model.TransitionResult;
import main.java.com.campus.facade.CampusSystemFacade;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.model.WaitlistEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Member 5 end-to-end through the real composition root (CampusSystemFacade with demo data):
 * Member 1 policies, Member 3 availability, Member 4 lifecycle and Member 5 waitlist together.
 * Demo data: L-101 14-16 is held by RES-0007 (admin), with WL-2 (TA Sara) and WL-3 (Dr. Omar) waiting.
 */
class FacadeWaitlistFlowTest {
    private MutableClock clock;
    private CampusSystemFacade facade;
    private LocalDate day;

    @BeforeEach void setUp() {
        clock = new MutableClock("2026-12-17T08:00:00Z");
        facade = CampusSystemFacade.createWithDemoData(clock);
        day = facade.getDefaultDemoDate();
    }

    private TimeSlot slot(int from, int to) { return new TimeSlot(day.atTime(from, 0), day.atTime(to, 0)); }

    private WaitlistEntry entry(String id) {
        return facade.getAllWaitlistEntries().stream().filter(e -> e.getId().equals(id))
                .findFirst().orElseThrow(AssertionError::new);
    }

    private void adminReleasesLab() {
        assertTrue(facade.login("a1", "admin"));
        assertTrue(facade.cancelViaLifecycle("RES-0007", "release").isSuccess());
    }

    @Test @DisplayName("joining a slot nobody holds is refused: book it directly")
    void cannotWaitForFreeSlot() {
        assertTrue(facade.login("s1", "1234"));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> facade.joinWaitlist("R-102", slot(16, 17)));
        assertTrue(ex.getMessage().contains("book it directly"));
    }

    @Test @DisplayName("joining the same slot twice is refused")
    void cannotJoinTwice() {
        assertTrue(facade.login("t1", "1234"));
        assertThrows(IllegalStateException.class, () -> facade.joinWaitlist("L-101", slot(14, 16)));
    }

    @Test @DisplayName("a user can join a slot that is really taken and sits behind the others")
    void joinTakenSlot() {
        assertTrue(facade.login("s1", "1234"));
        WaitlistEntry e = facade.joinWaitlist("L-101", slot(14, 16));
        assertEquals(3, facade.getWaitlistPosition(e.getId()));
    }

    @Test @DisplayName("declining an offer passes it on to the next user in FIFO order")
    void decliningMovesOfferToNext() {
        adminReleasesLab();
        assertEquals(WaitlistEntry.Status.NOTIFIED, entry("WL-2").getStatus());
        assertEquals(WaitlistEntry.Status.WAITING, entry("WL-3").getStatus());

        assertTrue(facade.login("t1", "1234"));
        assertTrue(facade.leaveWaitlist("WL-2"));

        assertEquals(WaitlistEntry.Status.CANCELLED, entry("WL-2").getStatus());
        assertEquals(WaitlistEntry.Status.NOTIFIED, entry("WL-3").getStatus());
        assertTrue(facade.login("f1", "1234"));
        List<Notification> mine = facade.getNotificationsForCurrentUser();
        assertEquals(1, mine.size());
        assertTrue(mine.get(0).getMessage().contains("L-101"));
    }

    @Test @DisplayName("a user cannot cancel somebody else's entry, but an admin can")
    void leaveChecksOwnership() {
        assertTrue(facade.login("s1", "1234"));
        assertFalse(facade.leaveWaitlist("WL-2"));
        assertEquals(WaitlistEntry.Status.WAITING, entry("WL-2").getStatus());

        assertTrue(facade.login("a1", "admin"));
        assertTrue(facade.leaveWaitlist("WL-2"));
        assertEquals(WaitlistEntry.Status.CANCELLED, entry("WL-2").getStatus());
    }

    @Test @DisplayName("an untouched offer expires and moves to the next user")
    void staleOfferMovesOn() {
        adminReleasesLab();
        clock.advance(Duration.ofMinutes(31));

        List<WaitlistEntry> expired = facade.expireStaleWaitlistOffers(Duration.ofMinutes(30));

        // WL-1 (R-101, seeded no-show offer) is just as stale as the new WL-2 offer
        assertEquals(2, expired.size());
        assertEquals(WaitlistEntry.Status.EXPIRED, entry("WL-1").getStatus());
        assertEquals(WaitlistEntry.Status.EXPIRED, entry("WL-2").getStatus());
        assertEquals(WaitlistEntry.Status.NOTIFIED, entry("WL-3").getStatus());
    }

    @Test @DisplayName("a waiting student without lab training is skipped when the lab slot reopens")
    void untrainedStudentIsSkipped() {
        assertTrue(facade.login("s1", "1234"));
        WaitlistEntry student = facade.joinWaitlist("L-101", slot(14, 16));
        adminReleasesLab();                                   // offer -> t1
        assertTrue(facade.login("t1", "1234"));
        assertTrue(facade.leaveWaitlist("WL-2"));             // offer -> f1
        assertTrue(facade.login("f1", "1234"));
        assertTrue(facade.leaveWaitlist("WL-3"));             // next is s1, but the lab needs training

        assertEquals(WaitlistEntry.Status.WAITING, student.getStatus());
        assertTrue(facade.getAllNotifications().stream().noneMatch(n -> n.getUserId().equals("s1")));
    }

    @Test @DisplayName("auto-release frees an unclaimed confirmed booking and notifies the waitlist")
    void autoReleaseNotifiesWaitlist() {
        clock.advance(Duration.between(java.time.LocalDateTime.now(clock), day.atTime(16, 30)));

        assertTrue(facade.login("s1", "1234"));
        List<TransitionResult> denied = facade.autoReleaseOverdueReservations(Duration.ofMinutes(15));
        assertFalse(denied.isEmpty());
        assertTrue(denied.stream().noneMatch(TransitionResult::isSuccess));
        assertEquals(LifecycleStatus.CONFIRMED, facade.getLifecycleStatus("RES-0007"));

        assertTrue(facade.login("st1", "1234"));
        List<TransitionResult> released = facade.autoReleaseOverdueReservations(Duration.ofMinutes(15));

        assertTrue(released.stream().allMatch(TransitionResult::isSuccess));
        assertEquals(LifecycleStatus.NO_SHOW, facade.getLifecycleStatus("RES-0007"));
        assertEquals(LifecycleStatus.CHECKED_IN, facade.getLifecycleStatus("RES-0001"));
        assertEquals(WaitlistEntry.Status.NOTIFIED, entry("WL-2").getStatus());
    }

    @Test @DisplayName("cancelling through the Undo-able command also notifies the waitlist exactly once")
    void commandCancelNotifiesOnce() {
        assertTrue(facade.login("s1", "1234"));
        assertTrue(facade.createReservation("R-102", slot(16, 17), "Study", "", 2).isApproved());
        String id = facade.getCurrentUserReservations().stream()
                .filter(r -> r.getResourceId().equals("R-102") && r.getSlot().equals(slot(16, 17)))
                .findFirst().orElseThrow(AssertionError::new).getId();
        assertTrue(facade.login("t1", "1234"));
        WaitlistEntry wait = facade.joinWaitlist("R-102", slot(16, 17));
        int before = facade.getAllNotifications().size();

        assertTrue(facade.login("s1", "1234"));
        assertTrue(facade.cancelViaCommand(id).isSuccess());

        assertEquals(WaitlistEntry.Status.NOTIFIED, wait.getStatus());
        assertEquals(before + 1, facade.getAllNotifications().size());
    }
}
