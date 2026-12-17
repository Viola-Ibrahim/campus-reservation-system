package main.java.com.campus.catalog.composite;

import main.java.com.campus.catalog.model.ComponentType;
import main.java.com.campus.reservations.model.TimeSlot;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * COMPOSITE pattern — Component interface.
 * Declares common operations shared uniformly by both containers
 * ({@link Building}, {@link Floor}, {@link Room}) and leaves ({@link Equipment}).
 */
public interface CatalogComponent {

    String getId();

    String getName();

    void setName(String name);

    ComponentType getComponentType();

    /** Department, faculty, or administrative unit owning this location or asset. */
    String getOwnership();

    void setOwnership(String ownership);

    /** Aggregated capacity for containers, or own capacity for rooms/equipment. */
    int getTotalCapacity();

    /** Features/amenities available on this component (or aggregated across children). */
    Set<String> getFeatures();

    boolean isAccessible();

    LocalTime getOperatingStart();

    LocalTime getOperatingEnd();

    void setOperatingHours(LocalTime start, LocalTime end);

    List<TimeSlot> getMaintenanceWindows();

    void addMaintenanceWindow(TimeSlot window);

    boolean removeMaintenanceWindow(TimeSlot window);

    /**
     * Checks whether this component is under maintenance during {@code slot}.
     * Maintenance cascades down the Composite tree: if a Building or Floor is under
     * maintenance, every Room and Equipment inside it is also under maintenance.
     */
    boolean isUnderMaintenance(TimeSlot slot);

    boolean isComposite();

    CatalogComponent getParent();

    /** Full human-readable hierarchy path (e.g. "Engineering Building > Floor 2 > Room E-201"). */
    String getLocationPath();

    /** Uniform recursive lookup across this node and its subtree. */
    Optional<CatalogComponent> findById(String id);

    /** Uniformly collects all bookable resources within this node and its subtree. */
    List<BookableResource> getAllBookableResources();

    /** Uniformly renders this node and (if composite) all descendants as an indented tree. */
    String display(int indentLevel);
}
