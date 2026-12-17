package main.java.com.campus.catalog.composite;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * COMPOSITE pattern — Room composite node that is also a {@link BookableResource}.
 * A Room sits inside a {@link Floor} (or {@link Building}) and contains child {@link Equipment} leaves.
 * Its {@link #getEquipment()} method automatically exposes both the room's own feature tags and
 * all child {@link Equipment} assets inside it, feeding Member 3's search engine directly.
 */
public abstract class Room extends AbstractCatalogComposite implements BookableResource {

    private int capacity;
    private boolean accessible;
    private final Set<String> ownFeatures = new LinkedHashSet<>();
    private boolean requiresTraining;
    private boolean requiresApproval;

    protected Room(String id, String name, int capacity, boolean accessible, String ownership,
                   LocalTime operatingStart, LocalTime operatingEnd,
                   Set<String> features, boolean requiresTraining, boolean requiresApproval) {
        super(id, name, ownership, operatingStart, operatingEnd);
        if (capacity <= 0) {
            throw new IllegalArgumentException("Room capacity must be positive (was " + capacity + ")");
        }
        this.capacity = capacity;
        this.accessible = accessible;
        if (features != null) {
            for (String f : features) {
                addFeature(f);
            }
        }
        this.requiresTraining = requiresTraining;
        this.requiresApproval = requiresApproval;
    }

    @Override
    protected void validateChild(CatalogComponent child) {
        super.validateChild(child);
        if (!(child instanceof Equipment)) {
            throw new IllegalArgumentException(
                    "Room " + getId() + " can only contain Equipment items, not " + child.getComponentType());
        }
    }

    @Override
    public synchronized int getCapacity() { return capacity; }

    @Override
    public synchronized void setCapacity(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Room capacity must be positive (was " + capacity + ")");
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
    public boolean isStandaloneBookable() { return true; }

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

    /**
     * Combines the room's own feature tags with the names and categories of all child
     * {@link Equipment} leaves inside this room.
     */
    @Override
    public Set<String> getFeatures() {
        Set<String> merged = new LinkedHashSet<>(getOwnFeatures());
        for (CatalogComponent child : getChildren()) {
            if (child instanceof Equipment) {
                Equipment eq = (Equipment) child;
                merged.add(eq.getName());
                if (!eq.getCategory().isEmpty()) {
                    merged.add(eq.getCategory());
                }
                merged.addAll(eq.getOwnFeatures());
            }
        }
        return Collections.unmodifiableSet(merged);
    }

    /** Member 3's {@code ResourceView.getEquipment()} — returns all room features and child equipment. */
    @Override
    public Set<String> getEquipment() {
        return getFeatures();
    }

    /** Returns this room plus any child equipment explicitly marked as independently bookable. */
    @Override
    public List<BookableResource> getAllBookableResources() {
        List<BookableResource> result = new ArrayList<>();
        result.add(this);
        for (CatalogComponent child : getChildren()) {
            result.addAll(child.getAllBookableResources());
        }
        return result;
    }

    protected String extraDisplayDetails() { return ""; }

    @Override
    public String display(int indentLevel) {
        StringBuilder sb = new StringBuilder();
        sb.append(indent(indentLevel))
                .append("[").append(getComponentType()).append("] ").append(getName())
                .append(" (id=").append(getId())
                .append(", cap=").append(getCapacity())
                .append(", accessible=").append(isAccessible())
                .append(", owner=").append(getOwnership())
                .append(", hours=").append(formatOperatingHours())
                .append(", training=").append(requiresTraining())
                .append(", approval=").append(requiresApproval());
        String extra = extraDisplayDetails();
        if (!extra.isEmpty()) {
            sb.append(", ").append(extra);
        }
        if (!getOwnFeatures().isEmpty()) {
            sb.append(", features=").append(getOwnFeatures());
        }
        if (!getMaintenanceWindows().isEmpty()) {
            sb.append(", maintenance=").append(getMaintenanceWindows().size());
        }
        sb.append(")");
        sb.append(displayChildren(indentLevel + 1));
        return sb.toString();
    }

    @Override
    public String toString() {
        return getName() + " (" + getId() + ", " + getResourceType() + ", cap=" + getCapacity() + ")";
    }
}
