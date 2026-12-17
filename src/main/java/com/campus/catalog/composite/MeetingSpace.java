package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ComponentType;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;
import java.util.Set;

/** Concrete Room product: meeting room, seminar room, or lecture hall. */
public class MeetingSpace extends Room {

    private boolean videoConferencingSupported;

    public MeetingSpace(String id, String name, int capacity, boolean accessible, String ownership,
                        LocalTime operatingStart, LocalTime operatingEnd, Set<String> features,
                        boolean requiresTraining, boolean requiresApproval,
                        boolean videoConferencingSupported) {
        super(id, name, capacity, accessible, ownership, operatingStart, operatingEnd,
                features, requiresTraining, requiresApproval);
        this.videoConferencingSupported = videoConferencingSupported;
    }

    @Override
    public ComponentType getComponentType() { return ComponentType.MEETING_SPACE; }

    @Override
    public ResourceType getResourceType() { return ResourceType.MEETING_SPACE; }

    public synchronized boolean isVideoConferencingSupported() { return videoConferencingSupported; }

    public synchronized void setVideoConferencingSupported(boolean supported) {
        this.videoConferencingSupported = supported;
    }

    @Override
    protected String extraDisplayDetails() {
        return videoConferencingSupported ? "videoConferencing=true" : "";
    }
}
