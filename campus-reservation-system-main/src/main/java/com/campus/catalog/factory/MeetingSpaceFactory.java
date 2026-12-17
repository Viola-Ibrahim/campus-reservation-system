package main.java.com.campus.catalog.factory;

import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.MeetingSpace;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * FACTORY METHOD pattern — Concrete Creator for {@link MeetingSpace}.
 * Applies meeting-space defaults: 08:00-20:00 hours; large spaces (>= 50 seats) require approval by default.
 */
public class MeetingSpaceFactory extends ResourceFactory {

    private static final LocalTime DEFAULT_OPEN = LocalTime.of(8, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(20, 0);
    private static final int LARGE_HALL_APPROVAL_THRESHOLD = 50;

    @Override
    public ResourceType supportedType() {
        return ResourceType.MEETING_SPACE;
    }

    @Override
    protected BookableResource createResource(ResourceSpec spec) {
        int capacity = spec.getCapacity() != null ? spec.getCapacity() : 12;
        boolean accessible = spec.getAccessible() != null ? spec.getAccessible() : true;
        boolean requiresTraining = spec.getRequiresTraining() != null ? spec.getRequiresTraining() : false;
        boolean requiresApproval = spec.getRequiresApproval() != null
                ? spec.getRequiresApproval()
                : capacity >= LARGE_HALL_APPROVAL_THRESHOLD;
        boolean videoConferencing = spec.getVideoConferencingSupported() != null
                ? spec.getVideoConferencingSupported() : true;

        Set<String> features = new LinkedHashSet<>(spec.getFeatures());
        if (videoConferencing) {
            features.add("Video Conferencing");
        }

        return new MeetingSpace(
                spec.getId(),
                spec.getName(),
                capacity,
                accessible,
                resolveOwnership(spec, "Campus Administration"),
                resolveStart(spec, DEFAULT_OPEN),
                resolveEnd(spec, DEFAULT_CLOSE),
                features,
                requiresTraining,
                requiresApproval,
                videoConferencing
        );
    }
}
