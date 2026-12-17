package main.java.com.campus.catalog.model;

import java.time.LocalTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Fluent patch object for editing an existing Building, Floor, Room, or Equipment record.
 * Only non-null fields are applied during an edit.
 */
public final class ResourceUpdate {

    private String name;
    private String ownership;
    private Integer capacity;
    private Boolean accessible;
    private LocalTime operatingStart;
    private LocalTime operatingEnd;
    private Boolean requiresTraining;
    private Boolean requiresApproval;
    private final Set<String> featuresToAdd = new LinkedHashSet<>();
    private final Set<String> featuresToRemove = new LinkedHashSet<>();
    private String address;
    private EquipmentCondition condition;
    private Boolean standaloneBookable;
    private String safetyLevel;

    private ResourceUpdate() {}

    public static ResourceUpdate create() {
        return new ResourceUpdate();
    }

    public ResourceUpdate withName(String name) { this.name = name; return this; }
    public ResourceUpdate withOwnership(String ownership) { this.ownership = ownership; return this; }
    public ResourceUpdate withCapacity(int capacity) { this.capacity = capacity; return this; }
    public ResourceUpdate withAccessible(boolean accessible) { this.accessible = accessible; return this; }

    public ResourceUpdate withOperatingHours(LocalTime start, LocalTime end) {
        this.operatingStart = start;
        this.operatingEnd = end;
        return this;
    }

    public ResourceUpdate withRequiresTraining(boolean requiresTraining) {
        this.requiresTraining = requiresTraining;
        return this;
    }

    public ResourceUpdate withRequiresApproval(boolean requiresApproval) {
        this.requiresApproval = requiresApproval;
        return this;
    }

    public ResourceUpdate addFeature(String feature) {
        if (feature != null && !feature.trim().isEmpty()) {
            this.featuresToAdd.add(feature.trim());
        }
        return this;
    }

    public ResourceUpdate removeFeature(String feature) {
        if (feature != null && !feature.trim().isEmpty()) {
            this.featuresToRemove.add(feature.trim());
        }
        return this;
    }

    public ResourceUpdate withAddress(String address) { this.address = address; return this; }
    public ResourceUpdate withCondition(EquipmentCondition condition) { this.condition = condition; return this; }
    public ResourceUpdate withStandaloneBookable(boolean standaloneBookable) {
        this.standaloneBookable = standaloneBookable;
        return this;
    }
    public ResourceUpdate withSafetyLevel(String safetyLevel) { this.safetyLevel = safetyLevel; return this; }

    public String getName() { return name; }
    public String getOwnership() { return ownership; }
    public Integer getCapacity() { return capacity; }
    public Boolean getAccessible() { return accessible; }
    public LocalTime getOperatingStart() { return operatingStart; }
    public LocalTime getOperatingEnd() { return operatingEnd; }
    public Boolean getRequiresTraining() { return requiresTraining; }
    public Boolean getRequiresApproval() { return requiresApproval; }
    public Set<String> getFeaturesToAdd() { return Collections.unmodifiableSet(featuresToAdd); }
    public Set<String> getFeaturesToRemove() { return Collections.unmodifiableSet(featuresToRemove); }
    public String getAddress() { return address; }
    public EquipmentCondition getCondition() { return condition; }
    public Boolean getStandaloneBookable() { return standaloneBookable; }
    public String getSafetyLevel() { return safetyLevel; }
}
