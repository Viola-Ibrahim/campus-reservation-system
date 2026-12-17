package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ComponentType;
import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * COMPOSITE pattern — Leaf node (no children).
 * Represents either fixed in-room equipment (inside a {@link Room}, {@code standaloneBookable=false})
 * or shared campus equipment that can be reserved independently ({@code standaloneBookable=true}).
 */
public class Equipment extends AbstractCatalogComponent implements BookableResource {

    private String category;
    private String serialNumber;
    private EquipmentCondition condition;
    private int capacity;
    private boolean accessible;
    private final Set<String> ownFeatures = new LinkedHashSet<>();
    private boolean requiresTraining;
    private boolean requiresApproval;
    private boolean standaloneBookable;

    public Equipment(String id, String name, String category, String serialNumber,
                     EquipmentCondition condition, int capacity, boolean accessible, String ownership,
                     LocalTime operatingStart, LocalTime operatingEnd, Set<String> features,
                     boolean requiresTraining, boolean requiresApproval, boolean standaloneBookable) {
        super(id, name, ownership, operatingStart, operatingEnd);
        if (capacity <= 0) {
            throw new IllegalArgumentException("Equipment capacity/quantity must be positive (was " + capacity + ")");
        }
        this.category = category == null ? "" : category.trim();
        this.serialNumber = serialNumber == null ? "" : serialNumber.trim();
        this.condition = condition == null ? EquipmentCondition.GOOD : condition;
        this.capacity = capacity;
        this.accessible = accessible;
        if (features != null) {
            for (String f : features) {
                addFeature(f);
            }
        }
        this.requiresTraining = requiresTraining;
        this.requiresApproval = requiresApproval;
        this.standaloneBookable = standaloneBookable;
    }

    @Override
    public boolean isComposite() { return false; }

    @Override
    public ComponentType getComponentType() { return ComponentType.EQUIPMENT; }

    @Override
    public ResourceType getResourceType() { return ResourceType.EQUIPMENT; }

    public synchronized String getCategory() { return category; }

    public synchronized void setCategory(String category) {
        this.category = category == null ? "" : category.trim();
    }

    public synchronized String getSerialNumber() { return serialNumber; }

    public synchronized void setSerialNumber(String serialNumber) {
        this.serialNumber = serialNumber == null ? "" : serialNumber.trim();
    }

    public synchronized EquipmentCondition getCondition() { return condition; }

    public synchronized void setCondition(EquipmentCondition condition) {
        if (condition != null) {
            this.condition = condition;
        }
    }

    @Override
    public synchronized int getCapacity() { return capacity; }

    @Override
    public synchronized void setCapacity(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Equipment capacity/quantity must be positive (was " + capacity + ")");
        }
        this.capacity = capacity;
    }

    @Override
    public int getTotalCapacity() { return getCapacity(); }

    @Override
    public synchronized boolean isAccessible() { return accessible; }

    @Override
    public synchronized void setAccessible(boolean accessible) { this.accessible = accessible; }

    @Override
    public synchronized boolean requiresTraining() { return requiresTraining; }

    @Override
    public synchronized void setRequiresTraining(boolean requiresTraining) {
        this.requiresTraining = requiresTraining;
    }

    @Override
    public synchronized boolean requiresApproval() { return requiresApproval; }

    @Override
    public synchronized void setRequiresApproval(boolean requiresApproval) {
        this.requiresApproval = requiresApproval;
    }

    @Override
    public synchronized boolean isStandaloneBookable() { return standaloneBookable; }

    public synchronized void setStandaloneBookable(boolean standaloneBookable) {
        this.standaloneBookable = standaloneBookable;
    }

    @Override
    public synchronized void addFeature(String feature) {
        if (feature != null && !feature.trim().isEmpty()) {
            ownFeatures.add(feature.trim());
        }
    }

    @Override
    public synchronized boolean removeFeature(String feature) {
        if (feature == null) return false;
        return ownFeatures.removeIf(f -> f.equalsIgnoreCase(feature.trim()));
    }

    public synchronized Set<String> getOwnFeatures() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(ownFeatures));
    }

    @Override
    public Set<String> getFeatures() {
        Set<String> all = new LinkedHashSet<>(getOwnFeatures());
        all.add(getName());
        if (!getCategory().isEmpty()) {
            all.add(getCategory());
        }
        return Collections.unmodifiableSet(all);
    }

    @Override
    public Set<String> getEquipment() {
        return getFeatures();
    }

    @Override
    public Optional<CatalogComponent> findById(String targetId) {
        return getId().equals(targetId) ? Optional.of(this) : Optional.empty();
    }

    @Override
    public List<BookableResource> getAllBookableResources() {
        return isStandaloneBookable() ? Collections.singletonList(this) : Collections.emptyList();
    }

    @Override
    public String display(int indentLevel) {
        StringBuilder sb = new StringBuilder();
        sb.append(indent(indentLevel))
                .append("[EQUIPMENT] ").append(getName())
                .append(" (id=").append(getId());
        if (!getCategory().isEmpty()) {
            sb.append(", category=").append(getCategory());
        }
        if (!getSerialNumber().isEmpty()) {
            sb.append(", serial=").append(getSerialNumber());
        }
        sb.append(", condition=").append(getCondition())
                .append(", standalone=").append(isStandaloneBookable())
                .append(", owner=").append(getOwnership());
        if (isStandaloneBookable()) {
            sb.append(", hours=").append(formatOperatingHours());
        }
        if (!getMaintenanceWindows().isEmpty()) {
            sb.append(", maintenance=").append(getMaintenanceWindows().size());
        }
        sb.append(")");
        return sb.toString();
    }

    @Override
    public String toString() {
        return getName() + " (" + getId() + ", EQUIPMENT, " + getCondition() + ")";
    }
}
