package test.java.com.campus.catalog;

import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Building;
import main.java.com.campus.catalog.composite.CatalogComponent;
import main.java.com.campus.catalog.composite.Equipment;
import main.java.com.campus.catalog.composite.Floor;
import main.java.com.campus.catalog.composite.Laboratory;
import main.java.com.campus.catalog.composite.StudyRoom;
import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.reservations.model.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CompositeHierarchyTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 18);

    private static TimeSlot slot(int startHour, int endHour) {
        return new TimeSlot(DAY.atTime(startHour, 0), DAY.atTime(endHour, 0));
    }

    @Test
    @DisplayName("Building -> Floor -> Room -> Equipment builds tree, rolls up capacity, and locates nodes uniformly")
    void fullHierarchyRollupAndLookup() {
        Building building = new Building("B1", "Engineering", "Block A", "Engineering",
                LocalTime.of(8, 0), LocalTime.of(22, 0));
        Floor floor1 = new Floor("F1", "Ground Floor", 1, "Engineering");
        Floor floor2 = new Floor("F2", "Second Floor", 2, "Engineering");

        StudyRoom roomA = new StudyRoom("R1", "Room A", 10, true, "Library",
                LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.singleton("Whiteboard"),
                false, false, true);
        Laboratory lab1 = new Laboratory("L1", "Chem Lab", 25, true, "Chemistry",
                LocalTime.of(9, 0), LocalTime.of(17, 0), Collections.emptySet(),
                true, true, "BSL-2", "LAB_SAFETY");

        Equipment projector = new Equipment("EQ1", "Epson 4K Projector", "Projector", "SN-1",
                EquipmentCondition.NEW, 1, true, "IT",
                LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.emptySet(),
                false, false, false);
        Equipment sharedCamera = new Equipment("EQ2", "DSLR Camera", "Camera", "SN-2",
                EquipmentCondition.GOOD, 1, true, "Media",
                LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.emptySet(),
                false, false, true);

        roomA.addChild(projector);
        floor1.addChild(roomA);
        floor1.addChild(sharedCamera);
        floor2.addChild(lab1);
        building.addChild(floor1);
        building.addChild(floor2);

        // Seating capacity rolls up through Floor -> Building (ignoring equipment leaf units)
        assertEquals(10, floor1.getTotalCapacity());
        assertEquals(25, floor2.getTotalCapacity());
        assertEquals(35, building.getTotalCapacity());

        // Uniform recursive findById works at every depth
        assertTrue(building.findById("B1").isPresent());
        assertTrue(building.findById("F2").isPresent());
        assertTrue(building.findById("EQ1").isPresent());
        assertFalse(building.findById("UNKNOWN").isPresent());

        // Location path reflects full hierarchy
        assertEquals("Engineering > Ground Floor > Room A > Epson 4K Projector", projector.getLocationPath());

        // Child equipment name & category automatically feed into Room's getEquipment()
        assertTrue(roomA.getEquipment().contains("Whiteboard"));
        assertTrue(roomA.getEquipment().contains("Epson 4K Projector"));
        assertTrue(roomA.getEquipment().contains("Projector"));

        // Bookable collection returns Rooms + standalone Equipment (excludes fixed in-room projector)
        List<BookableResource> bookables = building.getAllBookableResources();
        assertEquals(3, bookables.size());
        assertTrue(bookables.contains(roomA));
        assertTrue(bookables.contains(lab1));
        assertTrue(bookables.contains(sharedCamera));
        assertFalse(bookables.contains(projector));

        // Uniform display prints full indented tree
        String tree = building.display(0);
        assertTrue(tree.contains("[BUILDING] Engineering"));
        assertTrue(tree.contains("[FLOOR 1] Ground Floor"));
        assertTrue(tree.contains("[STUDY_ROOM] Room A"));
        assertTrue(tree.contains("[EQUIPMENT] Epson 4K Projector"));
    }

    @Test
    @DisplayName("Maintenance window on Building or Floor cascades to every descendant Room and Equipment")
    void cascadingMaintenance() {
        Building building = new Building("B1", "Science", "Science", LocalTime.of(8, 0), LocalTime.of(20, 0));
        Floor floor = new Floor("F1", "First Floor", 1, "Science");
        StudyRoom room = new StudyRoom("R1", "Study 1", 6, true, "Science",
                LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.emptySet(), false, false, false);
        Equipment eq = new Equipment("EQ1", "Projector", "Projector", "P1", EquipmentCondition.GOOD,
                1, true, "IT", LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.emptySet(),
                false, false, false);

        room.addChild(eq);
        floor.addChild(room);
        building.addChild(floor);

        TimeSlot buildingMaint = slot(10, 12);
        building.addMaintenanceWindow(buildingMaint);

        assertTrue(building.isUnderMaintenance(slot(10, 11)));
        assertTrue(floor.isUnderMaintenance(slot(10, 11)));
        assertTrue(room.isUnderMaintenance(slot(10, 11)));
        assertTrue(eq.isUnderMaintenance(slot(11, 12)));
        assertFalse(room.isUnderMaintenance(slot(12, 13)));

        building.removeMaintenanceWindow(buildingMaint);
        assertFalse(room.isUnderMaintenance(slot(10, 11)));
    }

    @Test
    @DisplayName("Floor inherits operating hours from parent Building when not explicitly configured")
    void operatingHoursInheritance() {
        Building building = new Building("B1", "Library", "Library", LocalTime.of(7, 30), LocalTime.of(23, 0));
        Floor floor = new Floor("F1", "Floor 1", 1, "Library");
        building.addChild(floor);

        assertEquals(LocalTime.of(7, 30), floor.getOperatingStart());
        assertEquals(LocalTime.of(23, 0), floor.getOperatingEnd());
    }

    @Test
    @DisplayName("Hierarchy enforces valid parent-child rules and rejects cycles or invalid children")
    void hierarchyConstraints() {
        Building building = new Building("B1", "Main", "Campus", LocalTime.of(8, 0), LocalTime.of(20, 0));
        Floor floor = new Floor("F1", "Floor 1", 1, "Campus");
        StudyRoom room1 = new StudyRoom("R1", "Room 1", 5, true, "Campus",
                LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.emptySet(), false, false, false);
        StudyRoom room2 = new StudyRoom("R2", "Room 2", 5, true, "Campus",
                LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.emptySet(), false, false, false);

        // Room cannot contain another Room or a Floor
        assertThrows(IllegalArgumentException.class, () -> room1.addChild(room2));
        assertThrows(IllegalArgumentException.class, () -> room1.addChild(floor));
        // Floor cannot contain a Building
        assertThrows(IllegalArgumentException.class, () -> floor.addChild(building));
        // Self-nesting is rejected
        assertThrows(IllegalArgumentException.class, () -> building.addChild(building));
        // Leaf reports isComposite() == false
        CatalogComponent leaf = new Equipment("E1", "Mic", "Audio", "M1", EquipmentCondition.GOOD,
                1, true, "IT", LocalTime.of(8, 0), LocalTime.of(20, 0), Collections.emptySet(),
                false, false, true);
        assertFalse(leaf.isComposite());
        assertTrue(building.isComposite());
    }
}
