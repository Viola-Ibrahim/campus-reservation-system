package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.reservations.integration.ResourceView;

/**
 * A catalog component that can be booked by campus users.
 * Extends both Member 2's {@link CatalogComponent} and Member 3's {@link ResourceView}
 * so every real Room or standalone Equipment plugs directly into Member 3's search & booking engine.
 */
public interface BookableResource extends CatalogComponent, ResourceView {

    ResourceType getResourceType();

    /**
     * True if this resource can be reserved independently in the catalog.
     * Rooms are always standalone-bookable; in-room fixed Equipment (e.g. a built-in whiteboard)
     * is usually {@code false}, while shared portable equipment (e.g. a loaner projector) is {@code true}.
     */
    boolean isStandaloneBookable();

    void setCapacity(int capacity);

    void setAccessible(boolean accessible);

    void addFeature(String feature);

    boolean removeFeature(String feature);

    void setRequiresTraining(boolean requiresTraining);

    void setRequiresApproval(boolean requiresApproval);
}
