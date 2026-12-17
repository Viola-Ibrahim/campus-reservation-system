package main.java.com.campus.reservations.integration;

import java.util.Collection;
import java.util.Optional;

/** Lookup port for Member 2's catalog. */
public interface ResourceProvider {

    Collection<ResourceView> findAll();

    Optional<ResourceView> findById(String resourceId);
}
