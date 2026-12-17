package main.java.com.campus.catalog.factory;

import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Laboratory;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;

/**
 * FACTORY METHOD pattern — Concrete Creator for {@link Laboratory}.
 * Applies laboratory defaults: LAB_SAFETY training required, approval/safety review required, 09:00-17:00 hours.
 */
public class LaboratoryFactory extends ResourceFactory {

    private static final LocalTime DEFAULT_OPEN = LocalTime.of(9, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(17, 0);

    @Override
    public ResourceType supportedType() {
        return ResourceType.LABORATORY;
    }

    @Override
    protected BookableResource createResource(ResourceSpec spec) {
        int capacity = spec.getCapacity() != null ? spec.getCapacity() : 20;
        boolean accessible = spec.getAccessible() != null ? spec.getAccessible() : true;
        boolean requiresTraining = spec.getRequiresTraining() != null ? spec.getRequiresTraining() : true;
        boolean requiresApproval = spec.getRequiresApproval() != null ? spec.getRequiresApproval() : true;

        return new Laboratory(
                spec.getId(),
                spec.getName(),
                capacity,
                accessible,
                resolveOwnership(spec, "Science & Engineering Labs"),
                resolveStart(spec, DEFAULT_OPEN),
                resolveEnd(spec, DEFAULT_CLOSE),
                spec.getFeatures(),
                requiresTraining,
                requiresApproval,
                spec.getSafetyLevel(),
                spec.getRequiredTrainingName()
        );
    }
}
