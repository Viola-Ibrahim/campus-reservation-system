package main.java.com.campus.reservations.integration.stub;

import main.java.com.campus.reservations.integration.ResourceProvider;
import main.java.com.campus.reservations.integration.ResourceView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Stub catalog used by tests and the console demo until Member 2's catalog is wired in. */
public class InMemoryResourceProvider implements ResourceProvider {

    private final Map<String, ResourceView> resources = new LinkedHashMap<>();

    public synchronized InMemoryResourceProvider add(ResourceView resource) {
        resources.put(resource.getId(), resource);
        return this;
    }

    @Override
    public synchronized Collection<ResourceView> findAll() {
        return Collections.unmodifiableList(new ArrayList<>(resources.values()));
    }

    @Override
    public synchronized Optional<ResourceView> findById(String resourceId) {
        return Optional.ofNullable(resources.get(resourceId));
    }
}
