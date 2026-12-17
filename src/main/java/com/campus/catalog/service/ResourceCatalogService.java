package main.java.com.campus.catalog.service;

import main.java.com.campus.accounts.Role;
import main.java.com.campus.accounts.User;
import main.java.com.campus.catalog.composite.AbstractCatalogComposite;
import main.java.com.campus.catalog.composite.BookableResource;
import main.java.com.campus.catalog.composite.Building;
import main.java.com.campus.catalog.composite.CatalogComponent;
import main.java.com.campus.catalog.composite.Equipment;
import main.java.com.campus.catalog.composite.Floor;
import main.java.com.campus.catalog.composite.Laboratory;
import main.java.com.campus.catalog.composite.AbstractCatalogComponent;
import main.java.com.campus.catalog.factory.ResourceFactoryRegistry;
import main.java.com.campus.catalog.factory.ResourceSpec;
import main.java.com.campus.catalog.model.CatalogOperationResult;
import main.java.com.campus.catalog.model.ResourceType;
import main.java.com.campus.catalog.model.ResourceUpdate;
import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.integration.ResourceView;
import main.java.com.campus.reservations.model.TimeSlot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Single entry point for Member 2 (Resource Catalog & Hierarchy).
 * Combines the Composite tree ({@code Building -> Floor -> Room -> Equipment}), the Factory Method
 * registry ({@link ResourceFactoryRegistry}), and Admin-only catalog maintenance.
 *
 * <p>Implements Member 3's {@link ResourceProvider} directly so the real catalog drops straight
 * into {@code ReservationService} without any stub.
 */
public class ResourceCatalogService implements ResourceProvider {

    private final ResourceFactoryRegistry factoryRegistry;
    private final List<Building> buildings = new ArrayList<>();
    private final List<BookableResource> standaloneResources = new ArrayList<>();
    private final Map<String, CatalogComponent> index = new LinkedHashMap<>();

    public ResourceCatalogService() {
        this(new ResourceFactoryRegistry());
    }

    public ResourceCatalogService(ResourceFactoryRegistry factoryRegistry) {
        this.factoryRegistry = Objects.requireNonNull(factoryRegistry, "factoryRegistry");
    }

    public ResourceFactoryRegistry getFactoryRegistry() {
        return factoryRegistry;
    }

    // ==================== Admin Write Operations ====================

    public synchronized CatalogOperationResult addBuilding(User actor, Building building) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;
        if (building == null) {
            return CatalogOperationResult.failure("Building must not be null");
        }
        String dup = findFirstDuplicateId(building);
        if (dup != null) {
            return CatalogOperationResult.failure("Component id already exists: " + dup);
        }
        buildings.add(building);
        indexSubtree(building);
        return CatalogOperationResult.success("Added building " + building.getName(), building);
    }

    public synchronized CatalogOperationResult addFloor(User actor, String buildingId, Floor floor) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;
        if (floor == null) {
            return CatalogOperationResult.failure("Floor must not be null");
        }
        CatalogComponent parent = index.get(buildingId);
        if (!(parent instanceof Building)) {
            return CatalogOperationResult.failure("Building not found: " + buildingId);
        }
        String dup = findFirstDuplicateId(floor);
        if (dup != null) {
            return CatalogOperationResult.failure("Component id already exists: " + dup);
        }
        try {
            ((Building) parent).addChild(floor);
        } catch (IllegalArgumentException e) {
            return CatalogOperationResult.failure(e.getMessage());
        }
        indexSubtree(floor);
        return CatalogOperationResult.success("Added floor " + floor.getName() + " to " + parent.getName(), floor);
    }

    /**
     * Uses the Factory Method registry to instantiate a {@link BookableResource} and attaches it
     * under an existing Composite parent (e.g. a Floor for Rooms, or a Room/Floor for Equipment).
     */
    public synchronized CatalogOperationResult createAndAddResource(
            User actor, String parentId, ResourceType type, ResourceSpec spec) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;

        CatalogComponent parent = index.get(parentId);
        if (!(parent instanceof AbstractCatalogComposite)) {
            return CatalogOperationResult.failure("Parent container not found: " + parentId);
        }
        if (spec == null || type == null) {
            return CatalogOperationResult.failure("Resource type and specification are required");
        }
        if (spec.getId() != null && index.containsKey(spec.getId().trim())) {
            return CatalogOperationResult.failure("Component id already exists: " + spec.getId().trim());
        }

        BookableResource created;
        try {
            created = factoryRegistry.create(type, spec);
            ((AbstractCatalogComposite) parent).addChild(created);
        } catch (IllegalArgumentException e) {
            return CatalogOperationResult.failure(e.getMessage());
        }

        indexSubtree(created);
        return CatalogOperationResult.success(
                "Created " + type + " '" + created.getName() + "' under " + parent.getName(), created);
    }

    /** Creates a top-level shared campus asset (such as loaner media equipment) via Factory Method. */
    public synchronized CatalogOperationResult createAndAddStandaloneResource(
            User actor, ResourceType type, ResourceSpec spec) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;
        if (spec == null || type == null) {
            return CatalogOperationResult.failure("Resource type and specification are required");
        }
        if (spec.getId() != null && index.containsKey(spec.getId().trim())) {
            return CatalogOperationResult.failure("Component id already exists: " + spec.getId().trim());
        }

        BookableResource created;
        try {
            created = factoryRegistry.create(type, spec);
        } catch (IllegalArgumentException e) {
            return CatalogOperationResult.failure(e.getMessage());
        }

        standaloneResources.add(created);
        indexSubtree(created);
        return CatalogOperationResult.success("Created standalone " + type + " '" + created.getName() + "'", created);
    }

    /** Edits any Building, Floor, Room, or Equipment atomically (validates before mutating). */
    public synchronized CatalogOperationResult editComponent(User actor, String componentId, ResourceUpdate update) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;
        if (update == null) {
            return CatalogOperationResult.failure("Update payload is required");
        }
        CatalogComponent target = index.get(componentId);
        if (target == null) {
            return CatalogOperationResult.failure("Component not found: " + componentId);
        }

        // Pre-validate all requested changes before mutating state
        if (update.getName() != null && update.getName().trim().isEmpty()) {
            return CatalogOperationResult.failure("Name must not be blank");
        }
        if (update.getOwnership() != null && update.getOwnership().trim().isEmpty()) {
            return CatalogOperationResult.failure("Ownership must not be blank");
        }
        if (update.getOperatingStart() != null || update.getOperatingEnd() != null) {
            try {
                AbstractCatalogComponent.validateOperatingHours(update.getOperatingStart(), update.getOperatingEnd());
            } catch (IllegalArgumentException e) {
                return CatalogOperationResult.failure(e.getMessage());
            }
        }
        if (update.getCapacity() != null) {
            if (!(target instanceof BookableResource)) {
                return CatalogOperationResult.failure("Capacity can only be set on rooms or equipment");
            }
            if (update.getCapacity() <= 0) {
                return CatalogOperationResult.failure("Capacity must be positive");
            }
        }

        // Apply common component updates
        if (update.getName() != null) target.setName(update.getName());
        if (update.getOwnership() != null) target.setOwnership(update.getOwnership());
        if (update.getOperatingStart() != null && update.getOperatingEnd() != null) {
            target.setOperatingHours(update.getOperatingStart(), update.getOperatingEnd());
        }

        // Apply subtype-specific updates
        if (target instanceof Building && update.getAddress() != null) {
            ((Building) target).setAddress(update.getAddress());
        }
        if (target instanceof BookableResource) {
            BookableResource res = (BookableResource) target;
            if (update.getCapacity() != null) res.setCapacity(update.getCapacity());
            if (update.getAccessible() != null) res.setAccessible(update.getAccessible());
            if (update.getRequiresTraining() != null) res.setRequiresTraining(update.getRequiresTraining());
            if (update.getRequiresApproval() != null) res.setRequiresApproval(update.getRequiresApproval());
            for (String f : update.getFeaturesToAdd()) res.addFeature(f);
            for (String f : update.getFeaturesToRemove()) res.removeFeature(f);
        }
        if (target instanceof Laboratory && update.getSafetyLevel() != null) {
            ((Laboratory) target).setSafetyLevel(update.getSafetyLevel());
        }
        if (target instanceof Equipment) {
            Equipment eq = (Equipment) target;
            if (update.getCondition() != null) eq.setCondition(update.getCondition());
            if (update.getStandaloneBookable() != null) eq.setStandaloneBookable(update.getStandaloneBookable());
        }

        return CatalogOperationResult.success("Updated " + target.getName() + " (" + target.getId() + ")", target);
    }

    /**
     * Schedules a maintenance period on ANY Composite node or Leaf.
     * Adding maintenance to a Building or Floor cascades to every Room and Equipment inside it.
     */
    public synchronized CatalogOperationResult addMaintenanceWindow(User actor, String componentId, TimeSlot window) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;
        CatalogComponent target = index.get(componentId);
        if (target == null) {
            return CatalogOperationResult.failure("Component not found: " + componentId);
        }
        try {
            target.addMaintenanceWindow(window);
        } catch (IllegalArgumentException e) {
            return CatalogOperationResult.failure(e.getMessage());
        }
        return CatalogOperationResult.success(
                "Scheduled maintenance on " + target.getName() + " during " + window, target);
    }

    public synchronized CatalogOperationResult removeMaintenanceWindow(User actor, String componentId, TimeSlot window) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;
        CatalogComponent target = index.get(componentId);
        if (target == null) {
            return CatalogOperationResult.failure("Component not found: " + componentId);
        }
        if (!target.removeMaintenanceWindow(window)) {
            return CatalogOperationResult.failure("Maintenance window not found on " + target.getName());
        }
        return CatalogOperationResult.success("Removed maintenance window from " + target.getName(), target);
    }

    public synchronized CatalogOperationResult removeComponent(User actor, String componentId) {
        CatalogOperationResult auth = checkAdmin(actor);
        if (auth != null) return auth;
        CatalogComponent target = index.get(componentId);
        if (target == null) {
            return CatalogOperationResult.failure("Component not found: " + componentId);
        }
        if (target.getParent() instanceof AbstractCatalogComposite) {
            ((AbstractCatalogComposite) target.getParent()).removeChild(componentId);
        } else if (target instanceof Building) {
            buildings.remove(target);
        } else if (target instanceof BookableResource) {
            standaloneResources.remove(target);
        }
        unindexSubtree(target);
        return CatalogOperationResult.success("Removed " + target.getName() + " (" + componentId + ")", target);
    }

    // ==================== ResourceProvider (Member 3 Integration) ====================

    /** Returns every bookable resource in the campus catalog for Member 3's search & booking engine. */
    @Override
    public synchronized Collection<ResourceView> findAll() {
        List<ResourceView> result = new ArrayList<>();
        for (Building b : buildings) {
            result.addAll(b.getAllBookableResources());
        }
        for (BookableResource r : standaloneResources) {
            result.addAll(r.getAllBookableResources());
        }
        return Collections.unmodifiableList(result);
    }

    @Override
    public synchronized Optional<ResourceView> findById(String resourceId) {
        if (resourceId == null) return Optional.empty();
        CatalogComponent c = index.get(resourceId);
        if (c instanceof BookableResource && ((BookableResource) c).isStandaloneBookable()) {
            return Optional.of((ResourceView) c);
        }
        return Optional.empty();
    }

    // ==================== Catalog Read & Query Operations (GUI / Reports) ====================

    public synchronized Optional<CatalogComponent> findComponentById(String componentId) {
        return componentId == null ? Optional.empty() : Optional.ofNullable(index.get(componentId));
    }

    public synchronized Optional<BookableResource> findBookableById(String resourceId) {
        if (resourceId == null) return Optional.empty();
        CatalogComponent c = index.get(resourceId);
        if (c instanceof BookableResource && ((BookableResource) c).isStandaloneBookable()) {
            return Optional.of((BookableResource) c);
        }
        return Optional.empty();
    }

    public synchronized List<Building> getBuildings() {
        return Collections.unmodifiableList(new ArrayList<>(buildings));
    }

    public synchronized List<BookableResource> getStandaloneResources() {
        return Collections.unmodifiableList(new ArrayList<>(standaloneResources));
    }

    public synchronized List<BookableResource> findByType(ResourceType type) {
        if (type == null) return Collections.emptyList();
        List<BookableResource> result = new ArrayList<>();
        for (ResourceView view : findAll()) {
            BookableResource res = (BookableResource) view;
            if (res.getResourceType() == type) {
                result.add(res);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public synchronized List<CatalogComponent> findByOwnership(String ownershipQuery) {
        if (ownershipQuery == null || ownershipQuery.trim().isEmpty()) return Collections.emptyList();
        String needle = ownershipQuery.trim().toLowerCase(Locale.ROOT);
        List<CatalogComponent> result = new ArrayList<>();
        for (CatalogComponent c : index.values()) {
            if (c.getOwnership().toLowerCase(Locale.ROOT).contains(needle)) {
                result.add(c);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public synchronized List<BookableResource> findUnderMaintenance(TimeSlot slot) {
        if (slot == null || !slot.isValid()) return Collections.emptyList();
        List<BookableResource> result = new ArrayList<>();
        for (ResourceView view : findAll()) {
            BookableResource res = (BookableResource) view;
            if (res.isUnderMaintenance(slot)) {
                result.add(res);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public synchronized int getTotalCampusCapacity() {
        int sum = 0;
        for (Building b : buildings) {
            sum += b.getTotalCapacity();
        }
        return sum;
    }

    public synchronized int getTotalComponentCount() {
        return index.size();
    }

    /** Renders the entire campus hierarchy uniformly via the Composite pattern's {@code display()}. */
    public synchronized String displayCatalogTree() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Campus Resource Catalog (Total Seating Capacity: ")
                .append(getTotalCampusCapacity()).append(") ===");
        for (Building b : buildings) {
            sb.append("\n").append(b.display(0));
        }
        if (!standaloneResources.isEmpty()) {
            sb.append("\n[STANDALONE SHARED ASSETS]");
            for (BookableResource r : standaloneResources) {
                sb.append("\n").append(r.display(1));
            }
        }
        return sb.toString();
    }

    // ==================== Internal Helpers ====================

    private static CatalogOperationResult checkAdmin(User actor) {
        if (actor == null) {
            return CatalogOperationResult.failure("No user is logged in");
        }
        if (actor.getRole() != Role.ADMIN) {
            return CatalogOperationResult.failure(
                    "Access denied: only administrators can manage the resource catalog (role=" + actor.getRole() + ")");
        }
        return null;
    }

    private String findFirstDuplicateId(CatalogComponent node) {
        if (index.containsKey(node.getId())) {
            return node.getId();
        }
        if (node instanceof AbstractCatalogComposite) {
            for (CatalogComponent child : ((AbstractCatalogComposite) node).getChildren()) {
                String dup = findFirstDuplicateId(child);
                if (dup != null) return dup;
            }
        }
        return null;
    }

    private void indexSubtree(CatalogComponent node) {
        index.put(node.getId(), node);
        if (node instanceof AbstractCatalogComposite) {
            for (CatalogComponent child : ((AbstractCatalogComposite) node).getChildren()) {
                indexSubtree(child);
            }
        }
    }

    private void unindexSubtree(CatalogComponent node) {
        index.remove(node.getId());
        if (node instanceof AbstractCatalogComposite) {
            for (CatalogComponent child : ((AbstractCatalogComposite) node).getChildren()) {
                unindexSubtree(child);
            }
        }
    }
}
