package main.java.com.campus.catalog.factory;

import main.java.com.campus.catalog.composite.AbstractCatalogComponent;
import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalTime;

/**
 * FACTORY METHOD pattern — Abstract Creator.
 * Defines the creation workflow in {@link #create(ResourceSpec)} while deferring instantiation
 * of the concrete {@link BookableResource} subclass to {@link #createResource(ResourceSpec)}.
 */
public abstract class ResourceFactory {

    public abstract ResourceType supportedType();

    /**
     * Common creation entry point: validates required fields, delegates instantiation to the
     * subclass factory method, and attaches any scheduled maintenance windows.
     */
    public final BookableResource create(ResourceSpec spec) {
        if (spec == null) {
            throw new IllegalArgumentException("ResourceSpec must not be null");
        }
        if (spec.getId() == null || spec.getId().trim().isEmpty()) {
            throw new IllegalArgumentException("Resource id is required");
        }
        if (spec.getName() == null || spec.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Resource name is required");
        }
        if (spec.getOperatingStart() != null || spec.getOperatingEnd() != null) {
            AbstractCatalogComponent.validateOperatingHours(spec.getOperatingStart(), spec.getOperatingEnd());
        }

        BookableResource resource = createResource(spec);

        for (TimeSlot window : spec.getMaintenanceWindows()) {
            resource.addMaintenanceWindow(window);
        }
        return resource;
    }

    /** Factory Method overridden by each Concrete Creator to instantiate its specific resource type. */
    protected abstract BookableResource createResource(ResourceSpec spec);

    protected static LocalTime resolveStart(ResourceSpec spec, LocalTime defaultStart) {
        return spec.getOperatingStart() != null ? spec.getOperatingStart() : defaultStart;
    }

    protected static LocalTime resolveEnd(ResourceSpec spec, LocalTime defaultEnd) {
        return spec.getOperatingEnd() != null ? spec.getOperatingEnd() : defaultEnd;
    }

    protected static String resolveOwnership(ResourceSpec spec, String defaultOwner) {
        return (spec.getOwnership() == null || spec.getOwnership().trim().isEmpty())
                ? defaultOwner : spec.getOwnership().trim();
    }
}
