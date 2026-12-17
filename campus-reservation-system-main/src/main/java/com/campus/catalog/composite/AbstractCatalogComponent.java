package main.java.com.campus.catalog.composite;

import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Shared base implementation for both Composite containers and Leaf items in the catalog tree.
 * Handles identity, ownership, operating hours, parent references, and cascading maintenance windows.
 */
public abstract class AbstractCatalogComponent implements CatalogComponent {

    private final String id;
    private String name;
    private String ownership;
    private LocalTime operatingStart;
    private LocalTime operatingEnd;
    private final List<TimeSlot> maintenanceWindows = new CopyOnWriteArrayList<>();
    private CatalogComponent parent;

    protected AbstractCatalogComponent(String id, String name, String ownership,
                                       LocalTime operatingStart, LocalTime operatingEnd) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Component id is required");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Component name is required");
        }
        this.id = id.trim();
        this.name = name.trim();
        this.ownership = (ownership == null || ownership.trim().isEmpty()) ? "Campus Facilities" : ownership.trim();
        if (operatingStart != null || operatingEnd != null) {
            setOperatingHours(operatingStart, operatingEnd);
        }
    }

    @Override
    public String getId() { return id; }

    @Override
    public synchronized String getName() { return name; }

    @Override
    public synchronized void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Component name must not be blank");
        }
        this.name = name.trim();
    }

    @Override
    public synchronized String getOwnership() { return ownership; }

    @Override
    public synchronized void setOwnership(String ownership) {
        if (ownership == null || ownership.trim().isEmpty()) {
            throw new IllegalArgumentException("Ownership must not be blank");
        }
        this.ownership = ownership.trim();
    }

    @Override
    public synchronized LocalTime getOperatingStart() {
        if (operatingStart != null) return operatingStart;
        return parent != null ? parent.getOperatingStart() : LocalTime.of(8, 0);
    }

    @Override
    public synchronized LocalTime getOperatingEnd() {
        if (operatingEnd != null) return operatingEnd;
        return parent != null ? parent.getOperatingEnd() : LocalTime.of(20, 0);
    }

    @Override
    public synchronized void setOperatingHours(LocalTime start, LocalTime end) {
        validateOperatingHours(start, end);
        this.operatingStart = start;
        this.operatingEnd = end;
    }

    public static void validateOperatingHours(LocalTime start, LocalTime end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("Both operating start and end times are required");
        }
        boolean closesAtMidnight = LocalTime.MIDNIGHT.equals(end);
        if (!closesAtMidnight && !start.isBefore(end)) {
            throw new IllegalArgumentException("Operating start (" + start + ") must be before end (" + end + ")");
        }
    }

    @Override
    public List<TimeSlot> getMaintenanceWindows() {
        return Collections.unmodifiableList(new ArrayList<>(maintenanceWindows));
    }

    @Override
    public void addMaintenanceWindow(TimeSlot window) {
        if (window == null || !window.isValid()) {
            throw new IllegalArgumentException("Maintenance window must be a valid TimeSlot (start < end)");
        }
        if (!maintenanceWindows.contains(window)) {
            maintenanceWindows.add(window);
        }
    }

    @Override
    public boolean removeMaintenanceWindow(TimeSlot window) {
        return window != null && maintenanceWindows.remove(window);
    }

    @Override
    public boolean isUnderMaintenance(TimeSlot slot) {
        if (slot == null || !slot.isValid()) {
            return false;
        }
        for (TimeSlot window : maintenanceWindows) {
            if (window.overlaps(slot)) {
                return true;
            }
        }
        CatalogComponent p = getParent();
        return p != null && p.isUnderMaintenance(slot);
    }

    @Override
    public synchronized CatalogComponent getParent() {
        return parent;
    }

    /** Package-private hook called by {@link AbstractCatalogComposite} when attaching/detaching children. */
    synchronized void setParent(CatalogComponent parent) {
        this.parent = parent;
    }

    @Override
    public String getLocationPath() {
        CatalogComponent p = getParent();
        if (p == null) {
            return getName();
        }
        return p.getLocationPath() + " > " + getName();
    }

    protected static String indent(int level) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.max(0, level); i++) {
            sb.append("  ");
        }
        return sb.toString();
    }

    protected String formatOperatingHours() {
        LocalTime start = getOperatingStart();
        LocalTime end = getOperatingEnd();
        return start + "-" + (LocalTime.MIDNIGHT.equals(end) ? "24:00" : end.toString());
    }

    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof CatalogComponent && id.equals(((CatalogComponent) o).getId()));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
