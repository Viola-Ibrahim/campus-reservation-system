package test.java.com.campus.catalog;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Building;
import main.java.com.campus.catalog.composite.Equipment;
import main.java.com.campus.catalog.composite.Floor;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.model.CatalogOperationResult;
import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.catalog.model.ResourceUpdate;
import main.java.com.campus.catalog.service.CampusCatalogSeeder;
import main.java.com.campus.catalog.service.ResourceCatalogService;
import main.java.com.campus.reservations.model.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class ResourceCatalogServiceTest {

    private final User admin = new User("a1", "Admin", "admin", Role.ADMIN);
    private final User student = new User("s1", "Ahmed", "1234", Role.STUDENT);
    private final User faculty = new User("f1", "Dr. Omar", "1234", Role.FACULTY);

    private static TimeSlot slot(int startHour, int endHour) {
        LocalDate day = LocalDate.of(2026, 12, 18);
        return new TimeSlot(day.atTime(startHour, 0), day.atTime(endHour, 0));
    }

    @Test
    @DisplayName("Only ADMIN users may add, edit, schedule maintenance, or remove catalog records")
    void adminAuthorizationEnforced() {
        ResourceCatalogService catalog = CampusCatalogSeeder.createSeededCatalog(admin);

        assertFalse(catalog.addBuilding(null,
                new Building("B9", "New", "Campus", LocalTime.of(8, 0), LocalTime.of(20, 0))).isSuccess());
        assertFalse(catalog.addBuilding(student,
                new Building("B9", "New", "Campus", LocalTime.of(8, 0), LocalTime.of(20, 0))).isSuccess());
        assertFalse(catalog.createAndAddResource(faculty, "F-ENG-1", ResourceType.STUDY_ROOM,
                ResourceSpec.of("R-9", "Unauthorized")).isSuccess());
        assertFalse(catalog.editComponent(student, "R-101", ResourceUpdate.create().withCapacity(50)).isSuccess());
        assertFalse(catalog.addMaintenanceWindow(faculty, "B-ENG", slot(10, 12)).isSuccess());
        assertFalse(catalog.removeComponent(student, "R-101").isSuccess());
    }

    @Test
    @DisplayName("Admin can add, edit, and remove buildings, floors, rooms, and equipment cleanly")
    void fullAdminCrudLifecycle() {
        ResourceCatalogService catalog = new ResourceCatalogService();

        assertTrue(catalog.addBuilding(admin,
                new Building("B1", "CS Building", "West Gate", "CIS", LocalTime.of(8, 0), LocalTime.of(21, 0))).isSuccess());
        assertTrue(catalog.addFloor(admin, "B1", new Floor("F1", "Floor 1", 1, "CIS")).isSuccess());
        assertTrue(catalog.createAndAddResource(admin, "F1", ResourceType.STUDY_ROOM,
                ResourceSpec.of("R1", "Room 101").capacity(8).accessible(false)).isSuccess());
        assertTrue(catalog.createAndAddResource(admin, "R1", ResourceType.EQUIPMENT,
                ResourceSpec.of("E1", "Smart Board").category("Board").standaloneBookable(false)).isSuccess());

        // Duplicate ID is rejected anywhere in the hierarchy
        CatalogOperationResult dup = catalog.createAndAddResource(admin, "F1", ResourceType.STUDY_ROOM,
                ResourceSpec.of("R1", "Duplicate Room"));
        assertFalse(dup.isSuccess());

        // Edit room capacity, accessibility, operating hours, features
        CatalogOperationResult editRoom = catalog.editComponent(admin, "R1", ResourceUpdate.create()
                .withName("Room 101 Renovated")
                .withCapacity(14)
                .withAccessible(true)
                .withOwnership("CIS Student Club")
                .withOperatingHours(LocalTime.of(9, 0), LocalTime.of(22, 0))
                .addFeature("AC")
                .removeFeature("Whiteboard"));
        assertTrue(editRoom.isSuccess());

        BookableResource room = catalog.findBookableById("R1").orElseThrow(AssertionError::new);
        assertEquals("Room 101 Renovated", room.getName());
        assertEquals(14, room.getCapacity());
        assertTrue(room.isAccessible());
        assertEquals("CIS Student Club", room.getOwnership());
        assertTrue(room.getEquipment().contains("AC"));
        assertTrue(room.getEquipment().contains("Smart Board"));
        assertFalse(room.getEquipment().contains("Whiteboard"));

        // Edit equipment condition and standalone status
        assertTrue(catalog.editComponent(admin, "E1", ResourceUpdate.create()
                .withCondition(EquipmentCondition.NEEDS_REPAIR)
                .withStandaloneBookable(true)).isSuccess());
        Equipment eq = (Equipment) catalog.findComponentById("E1").orElseThrow(AssertionError::new);
        assertEquals(EquipmentCondition.NEEDS_REPAIR, eq.getCondition());
        assertTrue(catalog.findById("E1").isPresent());

        // Removing Floor unindexes all descendant Rooms and Equipment
        assertTrue(catalog.removeComponent(admin, "F1").isSuccess());
        assertFalse(catalog.findComponentById("F1").isPresent());
        assertFalse(catalog.findComponentById("R1").isPresent());
        assertFalse(catalog.findComponentById("E1").isPresent());
        assertEquals(0, catalog.findAll().size());
    }

    @Test
    @DisplayName("Invalid edit fails atomically without partially mutating existing properties")
    void editValidationIsAtomic() {
        ResourceCatalogService catalog = CampusCatalogSeeder.createSeededCatalog(admin);
        BookableResource room = catalog.findBookableById("R-101").orElseThrow(AssertionError::new);
        String originalName = room.getName();
        int originalCap = room.getCapacity();

        CatalogOperationResult bad = catalog.editComponent(admin, "R-101", ResourceUpdate.create()
                .withName("Should Not Apply")
                .withCapacity(-5));
        assertFalse(bad.isSuccess());
        assertEquals(originalName, room.getName());
        assertEquals(originalCap, room.getCapacity());
    }

    @Test
    @DisplayName("Seeder populates realistic multi-building catalog with queries by type, ownership, and maintenance")
    void seederAndQueries() {
        ResourceCatalogService catalog = CampusCatalogSeeder.createSeededCatalog(admin);

        assertEquals(2, catalog.getBuildings().size());
        assertEquals(2, catalog.getStandaloneResources().size());
        // 2 StudyRooms + 1 MeetingSpace + 1 Lab + 2 standalone shared Equipment = 6 bookable resources
        assertEquals(6, catalog.findAll().size());
        // Total seating capacity = 10 + 4 + 60 + 20 = 94
        assertEquals(94, catalog.getTotalCampusCapacity());

        assertEquals(2, catalog.findByType(ResourceType.STUDY_ROOM).size());
        assertEquals(1, catalog.findByType(ResourceType.LABORATORY).size());
        assertEquals(1, catalog.findByType(ResourceType.MEETING_SPACE).size());
        assertEquals(2, catalog.findByType(ResourceType.EQUIPMENT).size());
        assertFalse(catalog.findByOwnership("Chemistry").isEmpty());

        // Building maintenance flags every bookable resource in that building
        assertTrue(catalog.addMaintenanceWindow(admin, "B-ENG", slot(15, 17)).isSuccess());
        assertEquals(3, catalog.findUnderMaintenance(slot(15, 16)).size());
        assertTrue(catalog.removeMaintenanceWindow(admin, "B-ENG", slot(15, 17)).isSuccess());
        assertEquals(0, catalog.findUnderMaintenance(slot(15, 16)).size());
    }
}
