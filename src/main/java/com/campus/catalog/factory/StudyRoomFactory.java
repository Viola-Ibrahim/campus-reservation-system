package main.java.com.campus.catalog.factory;

import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.StudyRoom;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * FACTORY METHOD pattern — Concrete Creator for {@link StudyRoom}.
 * Applies study-room defaults: immediate booking, no safety training, 08:00-22:00 hours.
 */
public class StudyRoomFactory extends ResourceFactory {

    private static final LocalTime DEFAULT_OPEN = LocalTime.of(8, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(22, 0);

    @Override
    public ResourceType supportedType() {
        return ResourceType.STUDY_ROOM;
    }

    @Override
    protected BookableResource createResource(ResourceSpec spec) {
        int capacity = spec.getCapacity() != null ? spec.getCapacity() : 6;
        boolean accessible = spec.getAccessible() != null ? spec.getAccessible() : true;
        boolean requiresTraining = spec.getRequiresTraining() != null ? spec.getRequiresTraining() : false;
        boolean requiresApproval = spec.getRequiresApproval() != null ? spec.getRequiresApproval() : false;
        boolean quietZone = spec.getQuietZone() != null ? spec.getQuietZone() : false;

        Set<String> features = new LinkedHashSet<>(spec.getFeatures());
        if (features.isEmpty()) {
            features.add("Whiteboard");
        }

        return new StudyRoom(
                spec.getId(),
                spec.getName(),
                capacity,
                accessible,
                resolveOwnership(spec, "Library & Student Affairs"),
                resolveStart(spec, DEFAULT_OPEN),
                resolveEnd(spec, DEFAULT_CLOSE),
                features,
                requiresTraining,
                requiresApproval,
                quietZone
        );
    }
}
