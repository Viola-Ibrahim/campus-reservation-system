package main.java.com.campus.catalog.factory;

import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.model.ResourceType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Open/Closed registry mapping each {@link ResourceType} to its concrete {@link ResourceFactory}.
 * Eliminates scattered {@code new} / {@code switch} statements across the service and GUI layers.
 */
public class ResourceFactoryRegistry {

    private final Map<ResourceType, ResourceFactory> factories = new EnumMap<>(ResourceType.class);

    public ResourceFactoryRegistry() {
        register(new StudyRoomFactory());
        register(new LaboratoryFactory());
        register(new MeetingSpaceFactory());
        register(new EquipmentFactory());
    }

    public synchronized void register(ResourceFactory factory) {
        Objects.requireNonNull(factory, "factory must not be null");
        Objects.requireNonNull(factory.supportedType(), "supportedType must not be null");
        factories.put(factory.supportedType(), factory);
    }

    public synchronized ResourceFactory getFactory(ResourceType type) {
        if (type == null || !factories.containsKey(type)) {
            throw new IllegalArgumentException("No ResourceFactory registered for type: " + type);
        }
        return factories.get(type);
    }

    public BookableResource create(ResourceType type, ResourceSpec spec) {
        return getFactory(type).create(spec);
    }
}
