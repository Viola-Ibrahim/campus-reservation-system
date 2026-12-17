package main.java.com.campus.reservations.service;

import main.java.com.campus.reservations.model.TimeSlot;

import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Immutable search filter. Every field is optional; null/blank values mean "don't filter". */
public final class SearchCriteria {

    private final Integer minCapacity;
    private final Set<String> requiredEquipment;
    private final Boolean accessibilityOnly;
    private final TimeSlot requestedSlot;

    public SearchCriteria(Integer minCapacity, Set<String> requiredEquipment,
                          Boolean accessibilityOnly, TimeSlot requestedSlot) {
        this.minCapacity = minCapacity;
        this.requiredEquipment = Collections.unmodifiableSet(normalize(requiredEquipment));
        this.accessibilityOnly = accessibilityOnly;
        this.requestedSlot = requestedSlot;
    }

    public static SearchCriteria none() {
        return new SearchCriteria(null, null, null, null);
    }

    static Set<String> normalize(Set<String> items) {
        Set<String> out = new HashSet<>();
        if (items != null) {
            for (String item : items) {
                if (item != null && !item.trim().isEmpty()) {
                    out.add(item.trim().toLowerCase(Locale.ROOT));
                }
            }
        }
        return out;
    }

    public Integer getMinCapacity() { return minCapacity; }
    /** Lower-cased, trimmed, blank-free. */
    public Set<String> getRequiredEquipment() { return requiredEquipment; }
    public Boolean getAccessibilityOnly() { return accessibilityOnly; }
    public TimeSlot getRequestedSlot() { return requestedSlot; }

    /** @return an error message the GUI can show, or empty if the criteria are usable */
    public Optional<String> validate() {
        if (minCapacity != null && minCapacity < 0) {
            return Optional.of("Minimum capacity must not be negative");
        }
        if (requestedSlot != null && !requestedSlot.isValid()) {
            return Optional.of("Requested time range is invalid: start must be before end");
        }
        return Optional.empty();
    }
}
