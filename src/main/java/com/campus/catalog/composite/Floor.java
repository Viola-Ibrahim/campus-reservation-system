package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ComponentType;

import java.time.LocalTime;

/**
 * COMPOSITE pattern — Floor container inside a {@link Building}.
 * Holds {@link Room} instances and/or shared floor-level {@link Equipment}.
 * Floor-level maintenance periods cascade down to all rooms and equipment on this floor.
 */
public class Floor extends AbstractCatalogComposite {

    private final int floorNumber;

    public Floor(String id, String name, int floorNumber, String ownership,
                 LocalTime operatingStart, LocalTime operatingEnd) {
        super(id, name, ownership, operatingStart, operatingEnd);
        this.floorNumber = floorNumber;
    }

    public Floor(String id, String name, int floorNumber, String ownership) {
        super(id, name, ownership, null, null);
        this.floorNumber = floorNumber;
    }

    @Override
    public ComponentType getComponentType() {
        return ComponentType.FLOOR;
    }

    public int getFloorNumber() { return floorNumber; }

    @Override
    protected void validateChild(CatalogComponent child) {
        super.validateChild(child);
        if (!(child instanceof Room) && !(child instanceof Equipment)) {
            throw new IllegalArgumentException(
                    "Floor " + getId() + " can only contain Rooms or Equipment, not " + child.getComponentType());
        }
    }

    /** Floor seating capacity is the sum of its rooms' seating capacities (excluding portable gear). */
    @Override
    public int getTotalCapacity() {
        int sum = 0;
        for (CatalogComponent child : getChildren()) {
            if (child instanceof Room) {
                sum += child.getTotalCapacity();
            }
        }
        return sum;
    }

    @Override
    public String display(int indentLevel) {
        StringBuilder sb = new StringBuilder();
        sb.append(indent(indentLevel))
                .append("[FLOOR ").append(floorNumber).append("] ").append(getName())
                .append(" (id=").append(getId())
                .append(", owner=").append(getOwnership())
                .append(", hours=").append(formatOperatingHours())
                .append(", totalCapacity=").append(getTotalCapacity());
        if (!getMaintenanceWindows().isEmpty()) {
            sb.append(", maintenance=").append(getMaintenanceWindows().size());
        }
        sb.append(")");
        sb.append(displayChildren(indentLevel + 1));
        return sb.toString();
    }

    @Override
    public String toString() {
        return "Floor{" + getId() + ", #" + floorNumber + " " + getName() + ", items=" + getChildren().size() + "}";
    }
}
