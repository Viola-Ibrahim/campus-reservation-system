package main.java.com.campus.catalog.service;

import main.java.com.campus.accounts.User;
import main.java.com.campus.catalog.composite.Building;
import main.java.com.campus.catalog.composite.Floor;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;

/**
 * Seeds a realistic campus catalog hierarchy (Buildings -> Floors -> Rooms -> Equipment + shared gear)
 * using {@link ResourceCatalogService}. Reusable by demos, integration tests, and Member 6's GUI.
 */
public final class CampusCatalogSeeder {

    private CampusCatalogSeeder() {}

    public static ResourceCatalogService createSeededCatalog(User admin) {
        ResourceCatalogService catalog = new ResourceCatalogService();
        seedInto(catalog, admin);
        return catalog;
    }

    public static void seedInto(ResourceCatalogService catalog, User admin) {
        // Building 1: Engineering Building
        Building engBuilding = new Building(
                "B-ENG", "Engineering Building", "North Campus, Block A",
                "Faculty of Engineering", LocalTime.of(8, 0), LocalTime.of(22, 0));
        catalog.addBuilding(admin, engBuilding);

        Floor engFloor1 = new Floor("F-ENG-1", "Engineering Ground Floor", 1, "Faculty of Engineering");
        Floor engFloor2 = new Floor("F-ENG-2", "Engineering Second Floor", 2, "Faculty of Engineering");
        catalog.addFloor(admin, "B-ENG", engFloor1);
        catalog.addFloor(admin, "B-ENG", engFloor2);

        // Study Rooms on Engineering Floor 1
        catalog.createAndAddResource(admin, "F-ENG-1", ResourceType.STUDY_ROOM,
                ResourceSpec.of("R-101", "Study Room A")
                        .capacity(10)
                        .accessible(true)
                        .ownership("Engineering Library")
                        .operatingHours(LocalTime.of(8, 0), LocalTime.of(20, 0))
                        .features("Whiteboard", "Power Outlets")
                        .quietZone(true));

        catalog.createAndAddResource(admin, "R-101", ResourceType.EQUIPMENT,
                ResourceSpec.of("EQ-101-P", "Epson 4K Projector")
                        .category("Projector")
                        .serialNumber("EPS-2026-01")
                        .condition(EquipmentCondition.NEW)
                        .ownership("Engineering IT")
                        .standaloneBookable(false));

        catalog.createAndAddResource(admin, "F-ENG-1", ResourceType.STUDY_ROOM,
                ResourceSpec.of("R-102", "Study Room B")
                        .capacity(4)
                        .accessible(false)
                        .ownership("Engineering Library")
                        .operatingHours(LocalTime.of(8, 0), LocalTime.of(20, 0))
                        .features("Whiteboard"));

        // Meeting Space on Engineering Floor 2
        catalog.createAndAddResource(admin, "F-ENG-2", ResourceType.MEETING_SPACE,
                ResourceSpec.of("M-201", "Faculty Seminar Hall")
                        .capacity(60)
                        .accessible(true)
                        .ownership("Dean's Office")
                        .operatingHours(LocalTime.of(8, 0), LocalTime.of(21, 0))
                        .features("Microphone", "Smart Screen")
                        .videoConferencing(true));

        catalog.createAndAddResource(admin, "M-201", ResourceType.EQUIPMENT,
                ResourceSpec.of("EQ-201-P", "Ceiling Laser Projector")
                        .category("Projector")
                        .serialNumber("SONY-L201")
                        .condition(EquipmentCondition.GOOD)
                        .ownership("Engineering IT")
                        .standaloneBookable(false));

        // Building 2: Science Building
        Building sciBuilding = new Building(
                "B-SCI", "Science Building", "East Campus, Block C",
                "Faculty of Science", LocalTime.of(8, 0), LocalTime.of(19, 0));
        catalog.addBuilding(admin, sciBuilding);

        Floor sciFloor1 = new Floor("F-SCI-1", "Science Labs Wing", 1, "Faculty of Science");
        catalog.addFloor(admin, "B-SCI", sciFloor1);

        // Laboratory on Science Floor 1 (Factory Method automatically sets requiresTraining & requiresApproval)
        catalog.createAndAddResource(admin, "F-SCI-1", ResourceType.LABORATORY,
                ResourceSpec.of("L-101", "Chemistry Lab 1")
                        .capacity(20)
                        .accessible(true)
                        .ownership("Chemistry Department")
                        .operatingHours(LocalTime.of(9, 0), LocalTime.of(17, 0))
                        .features("Emergency Shower", "Safety Goggles")
                        .safetyLevel("BSL-2"));

        catalog.createAndAddResource(admin, "L-101", ResourceType.EQUIPMENT,
                ResourceSpec.of("EQ-L101-M", "Digital Microscope Set")
                        .category("Microscope")
                        .serialNumber("MIC-CH-44")
                        .condition(EquipmentCondition.GOOD)
                        .ownership("Chemistry Department")
                        .standaloneBookable(false));

        catalog.createAndAddResource(admin, "L-101", ResourceType.EQUIPMENT,
                ResourceSpec.of("EQ-L101-F", "Chemical Fume Hood")
                        .category("Fume Hood")
                        .serialNumber("FH-CH-09")
                        .condition(EquipmentCondition.GOOD)
                        .ownership("Chemistry Department")
                        .standaloneBookable(false));

        // Standalone Shared Equipment (independently bookable campus assets)
        catalog.createAndAddStandaloneResource(admin, ResourceType.EQUIPMENT,
                ResourceSpec.of("EQ-SH-01", "Portable Cinema Projector")
                        .category("Projector")
                        .serialNumber("PORT-PRJ-100")
                        .condition(EquipmentCondition.NEW)
                        .ownership("IT & Media Services")
                        .operatingHours(LocalTime.of(8, 0), LocalTime.of(20, 0))
                        .features("HDMI", "Carry Case")
                        .standaloneBookable(true));

        catalog.createAndAddStandaloneResource(admin, ResourceType.EQUIPMENT,
                ResourceSpec.of("EQ-SH-02", "Robotics Sensor Kit")
                        .category("Robotics Kit")
                        .serialNumber("ROB-KIT-07")
                        .condition(EquipmentCondition.GOOD)
                        .ownership("Mechatronics Lab")
                        .operatingHours(LocalTime.of(9, 0), LocalTime.of(18, 0))
                        .requiresTraining(true)
                        .requiresApproval(true)
                        .standaloneBookable(true));
    }
}
