package test.java.com.campus.reservations;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.SessionManager;
import main.java.com.campus.accounts.User;
import main.java.com.campus.reservations.command.ReservationChanges;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.SearchCriteria;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static test.java.com.campus.reservations.TestEnv.*;

/** End-to-end through the facade with Member 1's real SessionManager users and policies. */
class ReservationServiceIntegrationTest {

    private TestEnv env;
    private ReservationService service;

    @BeforeEach
    void setUp() {
        env = new TestEnv();
        service = env.newService();
    }

    private static User login(String id, String password) {
        SessionManager session = SessionManager.getInstance();
        assertTrue(session.login(id, password));
        return session.getCurrentUser();
    }

    @Test @DisplayName("search -> book -> the booked room disappears from the next search")
    void searchBookSearch() {
        User student = login("s1", "1234");
        SearchCriteria wanted = new SearchCriteria(5, null, true, slot(10, 11));
        List<ResourceView> before = service.search(wanted);
        assertEquals("R1", before.get(0).getId());

        OperationResult booked = service.book(student, "R1", slot(10, 11), "Study", "", 5);
        assertTrue(booked.isSuccess());
        assertEquals(ReservationStatus.CONFIRMED, booked.getReservation().getStatus());
        assertEquals("s1", booked.getReservation().getUserId());

        for (ResourceView r : service.search(wanted)) {
            assertFalse(r.getId().equals("R1"));
        }
        SessionManager.getInstance().logout();
    }

    @Test @DisplayName("approval-required resources start as PENDING, others as CONFIRMED")
    void initialStatus() {
        User faculty = login("f1", "1234");
        assertEquals(ReservationStatus.PENDING,
                service.book(faculty, "L1", slot(10, 11), "Experiment", "", 3).getReservation().getStatus());
        assertEquals(ReservationStatus.CONFIRMED,
                service.book(faculty, "R1", slot(10, 11), "Meeting", "", 3).getReservation().getStatus());
        SessionManager.getInstance().logout();
    }

    @Test @DisplayName("Member 1 rules surface as readable rejection messages")
    void policyMessages() {
        User student = login("s1", "1234");
        assertTrue(service.book(student, "R1", slot(10, 13), "", "", 1).getMessage().contains("2 hours"));
        assertTrue(service.book(student, "L1", slot(10, 11), "", "", 1).getMessage().contains("LAB_SAFETY"));
        SessionManager.getInstance().logout();
    }

    @Test @DisplayName("builder validation errors become failed results (no exceptions leak to the GUI)")
    void builderErrorsAreResults() {
        User faculty = login("f1", "1234");
        OperationResult tooMany = service.book(faculty, "R1", slot(10, 11), "", "", 11);
        assertFalse(tooMany.isSuccess());
        assertTrue(tooMany.getMessage().contains("exceeds"));
        assertFalse(service.book(faculty, "R1", slot(11, 10), "", "", 1).isSuccess());
        assertFalse(service.book(faculty, "R1", null, "", "", 1).isSuccess());
        assertFalse(service.book(faculty, "R1", slot(10, 11), "", "", -2).isSuccess());
        assertTrue(service.getRepository().findAll().isEmpty());
        SessionManager.getInstance().logout();
    }

    @Test @DisplayName("nobody logged in / unknown resource / null arguments")
    void guards() {
        SessionManager.getInstance().logout();
        User nobody = SessionManager.getInstance().getCurrentUser();
        assertNull(nobody);
        assertEquals("No user is logged in", service.book(nobody, "R1", slot(10, 11), "", "", 1).getMessage());
        assertFalse(service.cancel(nobody, "X").isSuccess());
        assertFalse(service.modify(nobody, "X", ReservationChanges.none()).isSuccess());
        assertFalse(service.undo(nobody).isSuccess());
        assertTrue(service.history(nobody).isEmpty());

        assertFalse(service.book(env.student, "NOPE", slot(10, 11), "", "", 1).isSuccess());
        assertFalse(service.cancel(env.student, null).isSuccess());
        assertFalse(service.modify(env.student, "X", null).isSuccess());
    }

    @Test @DisplayName("full scenario: book, modify, cancel, then undo everything back to nothing")
    void fullScenario() {
        String id = service.book(env.student, "R1", slot(10, 11), "Study", "", 3).getReservation().getId();
        assertTrue(service.modify(env.student, id, ReservationChanges.none().withSlot(slot(15, 16)).withPurpose("Exam")).isSuccess());
        assertTrue(service.cancel(env.student, id).isSuccess());
        assertEquals(3, service.history(env.student).size());

        assertTrue(service.undo(env.student).isSuccess());
        assertEquals(ReservationStatus.CONFIRMED, service.statusOf(id).get());
        assertTrue(service.undo(env.student).isSuccess());
        assertEquals(slot(10, 11), service.getRepository().findById(id).get().getSlot());
        assertEquals("Study", service.getRepository().findById(id).get().getPurpose());
        assertTrue(service.undo(env.student).isSuccess());
        assertFalse(service.getRepository().findById(id).isPresent());
        assertFalse(service.undo(env.student).isSuccess());
    }

    @Test @DisplayName("undo history is per user: one user can never undo another user's action")
    void undoIsolation() {
        String studentRes = service.book(env.student, "R1", slot(10, 11), "", "", 1).getReservation().getId();
        String taRes = service.book(env.ta, "R1", slot(12, 13), "", "", 1).getReservation().getId();
        assertTrue(service.undo(env.student).isSuccess());
        assertFalse(service.getRepository().findById(studentRes).isPresent());
        assertTrue(service.getRepository().findById(taRes).isPresent());
        assertFalse(service.undo(env.student2).isSuccess());
    }

    @Test @DisplayName("ids are unique and sequential")
    void ids() {
        assertEquals("RES-0001", service.book(env.faculty, "R1", slot(8, 9), "", "", 1).getReservation().getId());
        assertEquals("RES-0002", service.book(env.faculty, "R1", slot(9, 10), "", "", 1).getReservation().getId());
    }

    @Test @DisplayName("concurrency: many threads race for the same slot, exactly one wins (200 rounds)")
    void noDoubleBooking() throws Exception {
        final int threads = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        for (int round = 0; round < 200; round++) {
            final ReservationService fresh = env.newService();
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                final User user = new User("u" + i, "User" + i, "pw", Role.FACULTY);
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return fresh.book(user, "R1", slot(10, 11), "race", "", 1).isSuccess();
                }));
            }
            ready.await();
            go.countDown();
            int wins = 0;
            for (Future<Boolean> f : futures) {
                if (f.get(10, TimeUnit.SECONDS)) wins++;
            }
            assertEquals(1, wins, "round " + round);
            assertEquals(1, fresh.getRepository().findActiveByResource("R1").size());
        }
        pool.shutdown();
    }

    @Test @DisplayName("concurrency: racing book + cancel + undo keep the repository consistent")
    void raceBookCancelUndo() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final User user = new User("w" + i, "W" + i, "pw", Role.FACULTY);
            futures.add(pool.submit(() -> {
                for (int round = 0; round < 30; round++) {
                    OperationResult r = service.book(user, "R1", slot(10, 11), "x", "", 1);
                    if (r.isSuccess()) {
                        service.cancel(user, r.getReservation().getId());
                        service.undo(user);
                        service.undo(user);
                    }
                }
            }));
        }
        for (Future<?> f : futures) f.get(30, TimeUnit.SECONDS);
        pool.shutdown();
        assertTrue(service.getRepository().findActiveByResource("R1").size() <= 1);
    }
}
