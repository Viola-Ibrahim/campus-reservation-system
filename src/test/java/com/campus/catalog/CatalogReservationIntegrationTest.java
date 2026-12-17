package test.java.com.campus.catalog;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.PolicyFactory;
import main.java.com.campus.catalog.service.CampusCatalogSeeder;
import main.java.com.campus.catalog.service.ResourceCatalogService;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.ReservationStatus;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.service.InitialStatusResolver;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.SearchCriteria;
import main.java.com.campus.reservations.service.SequentialIdGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies live integration across Member 1 (Accounts/Policies), Member 2 (Real Composite + Factory Catalog),
 * and Member 3 (ReservationService + Search + ConflictChecker) with ZERO stubs.
 */
class CatalogReservationIntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);

    private static TimeSlot slot(int startHour, int endHour) {
        return new TimeSlot(DAY.atTime(startHour, 0), DAY.atTime(endHour, 0));
    }

    @Test
    @DisplayName("Member 3 searches child Equipment in Composite tree, enforces Lab defaults, and respects cascading maintenance")
    void fullCrossMemberIntegration() {
        User admin = new User("a1", "Admin", "admin", Role.ADMIN);
        User student = new User("s1", "Ahmed", "1234", Role.STUDENT);
        User faculty = new User("f1", "Dr. Omar", "1234", Role.FACULTY);
        faculty.addTraining("LAB_SAFETY");

        ResourceCatalogService catalog = CampusCatalogSeeder.createSeededCatalog(admin);
        ReservationService reservations = new ReservationService(
                catalog, new InMemoryReservationRepository(), CLOCK,
                PolicyFactory::forRole, InitialStatusResolver.DEFAULT, new SequentialIdGenerator());

        // 1. Search by child Equipment category ("Microscope" is an Equipment leaf inside Lab L-101)
        List<ResourceView> microscopeRooms = reservations.search(
                new SearchCriteria(10, Collections.singleton("Microscope"), true, slot(10, 11)));
        assertEquals(1, microscopeRooms.size());
        assertEquals("L-101", microscopeRooms.get(0).getId());

        // 2. StudyRoom (created by StudyRoomFactory) books immediately as CONFIRMED
        OperationResult studyBook = reservations.book(student, "R-101", slot(10, 11), "Group study", "", 5);
        assertTrue(studyBook.isSuccess());
        assertEquals(ReservationStatus.CONFIRMED, studyBook.getReservation().getStatus());

        // 3. Laboratory (created by LaboratoryFactory) rejects untrained student, accepts trained faculty as PENDING
        OperationResult untrainedLab = reservations.book(student, "L-101", slot(10, 11), "Lab work", "", 2);
        assertFalse(untrainedLab.isSuccess());
        assertTrue(untrainedLab.getMessage().contains("LAB_SAFETY"));

        OperationResult trainedLab = reservations.book(faculty, "L-101", slot(10, 11), "Chem class", "", 15);
        assertTrue(trainedLab.isSuccess());
        assertEquals(ReservationStatus.PENDING, trainedLab.getReservation().getStatus());

        // 4. Standalone shared equipment (EQ-SH-01) is bookable directly; fixed in-room projector (EQ-101-P) is not
        assertTrue(reservations.book(student, "EQ-SH-01", slot(12, 13), "Presentation", "", 1).isSuccess());
        assertFalse(reservations.book(student, "EQ-101-P", slot(12, 13), "Fixed gear", "", 1).isSuccess());

        // 5. Building-wide maintenance cascades into ConflictChecker and blocks bookings for every room inside
        assertTrue(catalog.addMaintenanceWindow(admin, "B-ENG", slot(14, 16)).isSuccess());
        OperationResult blocked = reservations.book(faculty, "R-101", slot(14, 15), "Meeting", "", 4);
        assertFalse(blocked.isSuccess());
        assertTrue(blocked.getMessage().toLowerCase().contains("maintenance"));

        // Search during maintenance excludes Engineering Building rooms automatically
        List<ResourceView> freeDuringMaint = reservations.search(
                new SearchCriteria(4, null, null, slot(14, 15)));
        assertTrue(freeDuringMaint.stream().noneMatch(r -> r.getId().equals("R-101") || r.getId().equals("R-102")));
    }
}
