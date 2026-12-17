package main.java.com.campus.catalog.factory;

import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Parameter object describing a resource to be created by a {@link ResourceFactory}.
 * Optional fields stay null so each Concrete Factory can supply type-specific defaults.
 */
public final class ResourceSpec {

    private final String id;
    private final String name;
    private Integer capacity;
    private Boolean accessible;
    private String ownership;
    private LocalTime operatingStart;
    private LocalTime operatingEnd;
    private final Set<String> features = new LinkedHashSet<>();
    private final List<TimeSlot> maintenanceWindows = new ArrayList<>();
    private Boolean requiresTraining;
    private Boolean requiresApproval;

    // Type-specific optional metadata
    private Boolean quietZone;
    private String safetyLevel;
    private String requiredTrainingName;
    private Boolean videoConferencingSupported;
    private String category;
    private String serialNumber;
    private EquipmentCondition condition;
    private Boolean standaloneBookable;

    public ResourceSpec(String id, String name) {
        this.id = id;
        this.name = name;
    }

    public static ResourceSpec of(String id, String name) {
        return new ResourceSpec(id, name);
    }

    public ResourceSpec capacity(int capacity) { this.capacity = capacity; return this; }
    public ResourceSpec accessible(boolean accessible) { this.accessible = accessible; return this; }
    public ResourceSpec ownership(String ownership) { this.ownership = ownership; return this; }

    public ResourceSpec operatingHours(LocalTime start, LocalTime end) {
        this.operatingStart = start;
        this.operatingEnd = end;
        return this;
    }

    public ResourceSpec addFeature(String feature) {
        if (feature != null && !feature.trim().isEmpty()) {
            this.features.add(feature.trim());
        }
        return this;
    }

    public ResourceSpec features(String... items) {
        if (items != null) {
            for (String item : items) addFeature(item);
        }
        return this;
    }

    public ResourceSpec addMaintenanceWindow(TimeSlot window) {
        if (window != null) this.maintenanceWindows.add(window);
        return this;
    }

    public ResourceSpec requiresTraining(boolean requiresTraining) {
        this.requiresTraining = requiresTraining;
        return this;
    }

    public ResourceSpec requiresApproval(boolean requiresApproval) {
        this.requiresApproval = requiresApproval;
        return this;
    }

    public ResourceSpec quietZone(boolean quietZone) { this.quietZone = quietZone; return this; }
    public ResourceSpec safetyLevel(String safetyLevel) { this.safetyLevel = safetyLevel; return this; }
    public ResourceSpec requiredTrainingName(String training) { this.requiredTrainingName = training; return this; }
    public ResourceSpec videoConferencing(boolean supported) { this.videoConferencingSupported = supported; return this; }
    public ResourceSpec category(String category) { this.category = category; return this; }
    public ResourceSpec serialNumber(String serialNumber) { this.serialNumber = serialNumber; return this; }
    public ResourceSpec condition(EquipmentCondition condition) { this.condition = condition; return this; }
    public ResourceSpec standaloneBookable(boolean standaloneBookable) {
        this.standaloneBookable = standaloneBookable;
        return this;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public Integer getCapacity() { return capacity; }
    public Boolean getAccessible() { return accessible; }
    public String getOwnership() { return ownership; }
    public LocalTime getOperatingStart() { return operatingStart; }
    public LocalTime getOperatingEnd() { return operatingEnd; }
    public Set<String> getFeatures() { return Collections.unmodifiableSet(features); }
    public List<TimeSlot> getMaintenanceWindows() { return Collections.unmodifiableList(maintenanceWindows); }
    public Boolean getRequiresTraining() { return requiresTraining; }
    public Boolean getRequiresApproval() { return requiresApproval; }
    public Boolean getQuietZone() { return quietZone; }
    public String getSafetyLevel() { return safetyLevel; }
    public String getRequiredTrainingName() { return requiredTrainingName; }
    public Boolean getVideoConferencingSupported() { return videoConferencingSupported; }
    public String getCategory() { return category; }
    public String getSerialNumber() { return serialNumber; }
    public EquipmentCondition getCondition() { return condition; }
    public Boolean getStandaloneBookable() { return standaloneBookable; }
}
