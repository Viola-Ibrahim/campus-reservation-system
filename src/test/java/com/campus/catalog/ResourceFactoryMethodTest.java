package test.java.com.campus.catalog;

import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Equipment;
import main.java.com.campus.catalog.composite.Laboratory;
import main.java.com.campus.catalog.composite.MeetingSpace;
import main.java.com.campus.catalog.composite.StudyRoom;
import main.java.com.campus.catalog.factory.EquipmentFactory;
import main.java.com.campus.catalog.factory.LaboratoryFactory;
import main.java.com.campus.catalog.factory.MeetingSpaceFactory;
import main.java.com.campus.catalog.factory.ResourceFactory;
import main.java.com.campus.catalog.factory.ResourceFactoryRegistry;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.factory.StudyRoomFactory;
import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.reservations.model.TimeSlot;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.*;

class ResourceFactoryMethodTest {

    @Test
    @DisplayName("StudyRoomFactory produces StudyRoom with immediate-booking defaults")
    void studyRoomDefaults() {
        ResourceFactory factory = new StudyRoomFactory();
        BookableResource res = factory.create(ResourceSpec.of("SR-1", "Quiet Room 1").quietZone(true));

        assertTrue(res instanceof StudyRoom);
        assertEquals(ResourceType.STUDY_ROOM, res.getResourceType());
        assertEquals(6, res.getCapacity());
        assertFalse(res.requiresTraining());
        assertFalse(res.requiresApproval());
        assertTrue(res.getEquipment().contains("Whiteboard"));
        assertTrue(((StudyRoom) res).isQuietZone());
        assertEquals(LocalTime.of(8, 0), res.getOperatingStart());
        assertEquals(LocalTime.of(22, 0), res.getOperatingEnd());
    }

    @Test
    @DisplayName("LaboratoryFactory produces Laboratory requiring LAB_SAFETY training and approval by default")
    void laboratoryDefaults() {
        ResourceFactory factory = new LaboratoryFactory();
        BookableResource res = factory.create(ResourceSpec.of("LAB-1", "Physics Lab")
                .capacity(24)
                .safetyLevel("LASER-CLASS-3"));

        assertTrue(res instanceof Laboratory);
        Laboratory lab = (Laboratory) res;
        assertEquals(ResourceType.LABORATORY, lab.getResourceType());
        assertEquals(24, lab.getCapacity());
        assertTrue(lab.requiresTraining());
        assertTrue(lab.requiresApproval());
        assertEquals("LASER-CLASS-3", lab.getSafetyLevel());
        assertEquals("LAB_SAFETY", lab.getRequiredTrainingName());
        assertEquals(LocalTime.of(9, 0), lab.getOperatingStart());
        assertEquals(LocalTime.of(17, 0), lab.getOperatingEnd());
    }

    @Test
    @DisplayName("MeetingSpaceFactory enables approval automatically for large halls (>= 50 seats)")
    void meetingSpaceDefaults() {
        ResourceFactory factory = new MeetingSpaceFactory();
        BookableResource small = factory.create(ResourceSpec.of("M-1", "Small Huddle").capacity(10));
        BookableResource hall = factory.create(ResourceSpec.of("M-2", "Main Auditorium").capacity(80));

        assertTrue(small instanceof MeetingSpace);
        assertFalse(small.requiresApproval());
        assertTrue(hall.requiresApproval());
        assertTrue(small.getEquipment().contains("Video Conferencing"));
    }

    @Test
    @DisplayName("EquipmentFactory produces Equipment leaf with condition, serial, and maintenance windows")
    void equipmentDefaultsAndMaintenance() {
        LocalDate day = LocalDate.of(2026, 12, 18);
        TimeSlot maint = new TimeSlot(day.atTime(12, 0), day.atTime(13, 0));

        ResourceFactory factory = new EquipmentFactory();
        BookableResource res = factory.create(ResourceSpec.of("EQ-1", "3D Printer")
                .category("Fabrication")
                .serialNumber("PRUSA-99")
                .condition(EquipmentCondition.NEW)
                .requiresTraining(true)
                .addMaintenanceWindow(maint));

        assertTrue(res instanceof Equipment);
        Equipment eq = (Equipment) res;
        assertFalse(eq.isComposite());
        assertEquals(1, eq.getCapacity());
        assertEquals("Fabrication", eq.getCategory());
        assertEquals("PRUSA-99", eq.getSerialNumber());
        assertEquals(EquipmentCondition.NEW, eq.getCondition());
        assertTrue(eq.isStandaloneBookable());
        assertTrue(eq.requiresTraining());
        assertTrue(eq.isUnderMaintenance(new TimeSlot(day.atTime(12, 30), day.atTime(13, 30))));
    }

    @Test
    @DisplayName("Factory rejects invalid specs (blank id/name, invalid operating hours, non-positive capacity)")
    void specValidation() {
        ResourceFactoryRegistry registry = new ResourceFactoryRegistry();
        assertThrows(IllegalArgumentException.class, () -> registry.create(ResourceType.STUDY_ROOM, null));
        assertThrows(IllegalArgumentException.class, () -> registry.create(ResourceType.STUDY_ROOM, ResourceSpec.of("", "A")));
        assertThrows(IllegalArgumentException.class, () -> registry.create(ResourceType.STUDY_ROOM, ResourceSpec.of("R1", " ")));
        assertThrows(IllegalArgumentException.class, () -> registry.create(ResourceType.STUDY_ROOM,
                ResourceSpec.of("R1", "Room").operatingHours(LocalTime.of(18, 0), LocalTime.of(10, 0))));
        assertThrows(IllegalArgumentException.class, () -> registry.create(ResourceType.STUDY_ROOM,
                ResourceSpec.of("R1", "Room").capacity(0)));
    }
}
