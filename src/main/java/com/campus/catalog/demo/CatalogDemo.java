package main.java.com.campus.catalog.demo;

import main.java.com.campus.accounts.SessionManager;
import main.java.com.campus.accounts.User;
import main.java.com.campus.accounts.policy.PolicyFactory;
import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.catalog.model.ResourceUpdate;
import main.java.com.campus.catalog.service.CampusCatalogSeeder;
import main.java.com.campus.catalog.service.ResourceCatalogService;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.OperationResult;
import main.java.com.campus.reservations.model.TimeSlot;
import main.java.com.campus.reservations.repository.InMemoryReservationRepository;
import main.java.com.campus.reservations.service.InitialStatusResolver;
import main.java.com.campus.reservations.service.ReservationService;
import main.java.com.campus.reservations.service.SearchCriteria;
import main.java.com.campus.reservations.service.SequentialIdGenerator;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;

/**
 * Runnable end-to-end scenarios for Member 2 (Composite + Factory Method):
 * building the campus hierarchy, Factory Method creation defaults, admin-only edits,
 * cascading Composite maintenance, and live integration with Member 1 + Member 3.
 */
public final class CatalogDemo {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

    private static TimeSlot slot(int startHour, int endHour) {
        return new TimeSlot(DAY.atTime(startHour, 0), DAY.atTime(endHour, 0));
    }

    private static void title(String text) {
        System.out.println("\n=== " + text + " ===");
    }

    public static void main(String[] args) {
        SessionManager session = SessionManager.getInstance();
        session.login("a1", "admin");
        User admin = session.getCurrentUser();
        session.login("s1", "1234");
        User student = session.getCurrentUser();
        session.login("f1", "1234");
        User faculty = session.getCurrentUser();

        title("1. Seed Campus Hierarchy (Composite + Factory Method)");
        ResourceCatalogService catalog = CampusCatalogSeeder.createSeededCatalog(admin);
        System.out.println(catalog.displayCatalogTree());

        title("2. Admin-only Access Control");
        System.out.println("  Student tries to add room -> " + catalog.createAndAddResource(
                student, "F-ENG-1", ResourceType.STUDY_ROOM, ResourceSpec.of("R-999", "Unauthorized Room")));
        System.out.println("  Admin edits Study Room B  -> " + catalog.editComponent(
                admin, "R-102", ResourceUpdate.create()
                        .withCapacity(8)
                        .withAccessible(true)
                        .addFeature("Smart TV")));

        title("3. Factory Method Defaults (StudyRoom vs Laboratory vs Large MeetingSpace vs Equipment)");
        for (BookableResource r : catalog.findByType(ResourceType.STUDY_ROOM)) {
            System.out.println("  StudyRoom    : " + r + " | training=" + r.requiresTraining()
                    + ", approval=" + r.requiresApproval() + ", location=" + r.getLocationPath());
        }
        for (BookableResource r : catalog.findByType(ResourceType.LABORATORY)) {
            System.out.println("  Laboratory   : " + r + " | training=" + r.requiresTraining()
                    + ", approval=" + r.requiresApproval() + ", equipment=" + r.getEquipment());
        }
        for (BookableResource r : catalog.findByType(ResourceType.MEETING_SPACE)) {
            System.out.println("  MeetingSpace : " + r + " | approval=" + r.requiresApproval()
                    + ", equipment=" + r.getEquipment());
        }
        for (BookableResource r : catalog.findByType(ResourceType.EQUIPMENT)) {
            System.out.println("  Equipment    : " + r + " | standalone=" + r.isStandaloneBookable()
                    + ", training=" + r.requiresTraining());
        }

        title("4. Live Integration with Member 3 (ReservationService using real ResourceCatalogService)");
        ReservationService reservations = new ReservationService(
                catalog,
                new InMemoryReservationRepository(),
                Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC),
                PolicyFactory::forRole,
                InitialStatusResolver.DEFAULT,
                new SequentialIdGenerator());

        // Search rooms containing a Projector (discovered automatically from child Equipment leaves!)
        List<ResourceView> projectorRooms = reservations.search(
                new SearchCriteria(5, Collections.singleton("Projector"), true, slot(10, 11)));
        System.out.println("  Search (cap>=5, Projector, accessible, 10-11): " + projectorRooms);

        // Student books StudyRoom immediately (CONFIRMED) vs Chemistry Lab (rejected: needs LAB_SAFETY)
        OperationResult studyBooking = reservations.book(student, "R-101", slot(10, 11), "Exam prep", "", 4);
        System.out.println("  Student books Study Room A -> " + studyBooking);
        OperationResult studentLab = reservations.book(student, "L-101", slot(10, 11), "Experiment", "", 2);
        System.out.println("  Student books Chem Lab     -> " + studentLab);
        OperationResult facultyLab = reservations.book(faculty, "L-101", slot(10, 11), "Chem demo", "", 10);
        System.out.println("  Faculty books Chem Lab     -> " + facultyLab);

        // Student borrows standalone shared equipment
        OperationResult equipBooking = reservations.book(student, "EQ-SH-01", slot(11, 12), "Club talk", "", 1);
        System.out.println("  Student books Portable Projector -> " + equipBooking);

        title("5. Cascading Composite Maintenance (Floor maintenance blocks all Rooms inside)");
        System.out.println("  Schedule maintenance on Floor F-ENG-1 (14:00-16:00) -> "
                + catalog.addMaintenanceWindow(admin, "F-ENG-1", slot(14, 16)));
        OperationResult blockedByFloorMaint = reservations.book(
                faculty, "R-101", slot(14, 15), "Afternoon seminar", "", 5);
        System.out.println("  Faculty tries R-101 during floor maintenance -> " + blockedByFloorMaint);

        title("6. Update Equipment Condition & Add New Equipment via Factory");
        System.out.println("  Edit EQ-SH-01 condition -> " + catalog.editComponent(
                admin, "EQ-SH-01", ResourceUpdate.create().withCondition(EquipmentCondition.FAIR)));
        System.out.println("  Add Audio System to R-102 -> " + catalog.createAndAddResource(
                admin, "R-102", ResourceType.EQUIPMENT,
                ResourceSpec.of("EQ-102-A", "Bluetooth Speaker")
                        .category("Audio")
                        .operatingHours(LocalTime.of(8, 0), LocalTime.of(20, 0))
                        .standaloneBookable(false)));

        session.logout();
    }
}
