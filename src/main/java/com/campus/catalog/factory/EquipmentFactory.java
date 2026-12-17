package main.java.com.campus.catalog.factory;

import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Equipment;
import main.java.com.campus.catalog.model.EquipmentCondition;
import main.java.com.campus.catalog.model.ResourceType;

import java.time.LocalTime;

/**
 * FACTORY METHOD pattern — Concrete Creator for {@link Equipment} leaves.
 * Applies equipment defaults: quantity/capacity = 1, condition = GOOD, 08:00-20:00 hours.
 */
public class EquipmentFactory extends ResourceFactory {

    private static final LocalTime DEFAULT_OPEN = LocalTime.of(8, 0);
    private static final LocalTime DEFAULT_CLOSE = LocalTime.of(20, 0);

    @Override
    public ResourceType supportedType() {
        return ResourceType.EQUIPMENT;
    }

    @Override
    protected BookableResource createResource(ResourceSpec spec) {
        int capacity = spec.getCapacity() != null ? spec.getCapacity() : 1;
        boolean accessible = spec.getAccessible() != null ? spec.getAccessible() : true;
        boolean requiresTraining = spec.getRequiresTraining() != null ? spec.getRequiresTraining() : false;
        boolean requiresApproval = spec.getRequiresApproval() != null ? spec.getRequiresApproval() : false;
        boolean standaloneBookable = spec.getStandaloneBookable() != null ? spec.getStandaloneBookable() : true;
        EquipmentCondition condition = spec.getCondition() != null ? spec.getCondition() : EquipmentCondition.GOOD;

        return new Equipment(
                spec.getId(),
                spec.getName(),
                spec.getCategory(),
                spec.getSerialNumber(),
                condition,
                capacity,
                accessible,
                resolveOwnership(spec, "IT & Media Services"),
                resolveStart(spec, DEFAULT_OPEN),
                resolveEnd(spec, DEFAULT_CLOSE),
                spec.getFeatures(),
                requiresTraining,
                requiresApproval,
                standaloneBookable
        );
    }
}
