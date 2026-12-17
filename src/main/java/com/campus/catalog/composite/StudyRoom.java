package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ComponentType;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;
import java.util.Set;

/** Concrete Room product: study room supporting immediate bookings by default. */
public class StudyRoom extends Room {

    private boolean quietZone;

    public StudyRoom(String id, String name, int capacity, boolean accessible, String ownership,
                     LocalTime operatingStart, LocalTime operatingEnd, Set<String> features,
                     boolean requiresTraining, boolean requiresApproval, boolean quietZone) {
        super(id, name, capacity, accessible, ownership, operatingStart, operatingEnd,
                features, requiresTraining, requiresApproval);
        this.quietZone = quietZone;
    }

    @Override
    public ComponentType getComponentType() { return ComponentType.STUDY_ROOM; }

    @Override
    public ResourceType getResourceType() { return ResourceType.STUDY_ROOM; }

    public synchronized boolean isQuietZone() { return quietZone; }

    public synchronized void setQuietZone(boolean quietZone) { this.quietZone = quietZone; }

    @Override
    protected String extraDisplayDetails() {
        return quietZone ? "quietZone=true" : "";
    }
}
