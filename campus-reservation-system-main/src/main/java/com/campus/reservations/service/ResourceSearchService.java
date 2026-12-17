package main.java.com.campus.reservations.service;

import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.integration.ResourceView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Filters catalog resources by capacity, equipment, accessibility and availability. */
public class ResourceSearchService {

    private final ResourceProvider resources;
    private final ConflictChecker conflictChecker;

    public ResourceSearchService(ResourceProvider resources, ConflictChecker conflictChecker) {
        this.resources = Objects.requireNonNull(resources, "resources");
        this.conflictChecker = Objects.requireNonNull(conflictChecker, "conflictChecker");
    }

    /**
     * Null criteria returns everything. Invalid criteria (negative capacity, start >= end) returns an
     * empty list instead of throwing; call {@link SearchCriteria#validate()} to get the reason.
     * Results are ordered best-fit first (smallest sufficient capacity, then name).
     */
    public List<ResourceView> search(SearchCriteria criteria) {
        SearchCriteria c = criteria == null ? SearchCriteria.none() : criteria;
        if (c.validate().isPresent()) {
            return new ArrayList<>();
        }
        return resources.findAll().stream()
                .filter(r -> c.getMinCapacity() == null || r.getCapacity() >= c.getMinCapacity())
                .filter(r -> !Boolean.TRUE.equals(c.getAccessibilityOnly()) || r.isAccessible())
                .filter(r -> hasAllEquipment(r, c.getRequiredEquipment()))
                .filter(r -> c.getRequestedSlot() == null
                        || conflictChecker.isFree(r, c.getRequestedSlot(), null))
                .sorted(Comparator.comparingInt(ResourceView::getCapacity)
                        .thenComparing(ResourceView::getName))
                .collect(Collectors.toList());
    }

    private static boolean hasAllEquipment(ResourceView resource, Set<String> required) {
        if (required.isEmpty()) {
            return true;
        }
        Set<String> available = resource.getEquipment() == null ? java.util.Collections.<String>emptySet()
                : resource.getEquipment().stream()
                        .filter(Objects::nonNull)
                        .map(e -> e.trim().toLowerCase(Locale.ROOT))
                        .collect(Collectors.toSet());
        return available.containsAll(required);
    }
}
