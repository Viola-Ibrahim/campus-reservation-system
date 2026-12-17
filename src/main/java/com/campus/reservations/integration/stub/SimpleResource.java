package main.java.com.campus.reservations.integration.stub;

import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/** Stub fixture implementing {@link ResourceView} so Member 3 is never blocked by Member 2. */
public class SimpleResource implements ResourceView {

    private final String id;
    private final String name;
    private final int capacity;
    private final boolean accessible;
    private final Set<String> equipment = new HashSet<>();
    private final LocalTime operatingStart;
    private final LocalTime operatingEnd;
    private final List<TimeSlot> maintenance = new CopyOnWriteArrayList<>();
    private boolean requiresTraining;
    private boolean requiresApproval;

    public SimpleResource(String id, String name, int capacity, boolean accessible,
                          Set<String> equipment, LocalTime operatingStart, LocalTime operatingEnd) {
        this.id = id;
        this.name = name;
        this.capacity = capacity;
        this.accessible = accessible;
        if (equipment != null) {
            for (String e : equipment) {
                if (e != null && !e.trim().isEmpty()) {
                    this.equipment.add(e.trim());
                }
            }
        }
        this.operatingStart = operatingStart;
        this.operatingEnd = operatingEnd;
    }

    public SimpleResource addMaintenanceWindow(TimeSlot window) {
        maintenance.add(window);
        return this;
    }

    public SimpleResource requiresTraining(boolean value) {
        this.requiresTraining = value;
        return this;
    }

    public SimpleResource requiresApproval(boolean value) {
        this.requiresApproval = value;
        return this;
    }

    @Override public String getId() { return id; }
    @Override public String getName() { return name; }
    @Override public int getCapacity() { return capacity; }
    @Override public boolean isAccessible() { return accessible; }
    @Override public Set<String> getEquipment() { return Collections.unmodifiableSet(equipment); }
    @Override public LocalTime getOperatingStart() { return operatingStart; }
    @Override public LocalTime getOperatingEnd() { return operatingEnd; }
    @Override public boolean requiresTraining() { return requiresTraining; }
    @Override public boolean requiresApproval() { return requiresApproval; }

    @Override
    public boolean isUnderMaintenance(TimeSlot slot) {
        for (TimeSlot window : maintenance) {
            if (window.overlaps(slot)) return true;
        }
        return false;
    }

    @Override
    public String toString() {
        return name + " (" + id + ", cap " + capacity + ", "
                + equipment.toString().toLowerCase(Locale.ROOT) + ")";
    }
}
