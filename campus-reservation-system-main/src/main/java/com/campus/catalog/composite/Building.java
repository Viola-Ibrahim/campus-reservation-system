package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ComponentType;

import java.time.LocalTime;

/**
 * COMPOSITE pattern — Top-level Building container (Building -> Floor -> Room -> Equipment).
 * Building-wide operating hours and maintenance periods automatically apply to all floors, rooms,
 * and equipment inside this building.
 */
public class Building extends AbstractCatalogComposite {

    private String address;

    public Building(String id, String name, String address, String ownership,
                    LocalTime operatingStart, LocalTime operatingEnd) {
        super(id, name, ownership, operatingStart, operatingEnd);
        this.address = address == null ? "" : address.trim();
    }

    public Building(String id, String name, String ownership,
                    LocalTime operatingStart, LocalTime operatingEnd) {
        this(id, name, "", ownership, operatingStart, operatingEnd);
    }

    @Override
    public ComponentType getComponentType() {
        return ComponentType.BUILDING;
    }

    public synchronized String getAddress() { return address; }

    public synchronized void setAddress(String address) {
        this.address = address == null ? "" : address.trim();
    }

    @Override
    protected void validateChild(CatalogComponent child) {
        super.validateChild(child);
        if (!(child instanceof Floor) && !(child instanceof Room) && !(child instanceof Equipment)) {
            throw new IllegalArgumentException(
                    "Building " + getId() + " cannot contain " + child.getComponentType());
        }
    }

    @Override
    public String display(int indentLevel) {
        StringBuilder sb = new StringBuilder();
        sb.append(indent(indentLevel))
                .append("[BUILDING] ").append(getName())
                .append(" (id=").append(getId())
                .append(", owner=").append(getOwnership())
                .append(", hours=").append(formatOperatingHours())
                .append(", totalCapacity=").append(getTotalCapacity());
        if (!getAddress().isEmpty()) {
            sb.append(", address=").append(getAddress());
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
        return "Building{" + getId() + ", " + getName() + ", floors/items=" + getChildren().size() + "}";
    }
}
