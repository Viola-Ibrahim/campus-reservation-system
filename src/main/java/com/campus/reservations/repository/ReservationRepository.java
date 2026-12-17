package main.java.com.campus.reservations.repository;

import main.java.com.campus.reservations.model.Reservation;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Storage port. Keeps reservation records queryable for waitlists, calendar export and reports. */
public interface ReservationRepository {

    /** Insert or replace (by id). */
    void save(Reservation reservation);

    Optional<Reservation> findById(String id);

    /** @return true if something was removed */
    boolean remove(String id);

    List<Reservation> findAll();

    List<Reservation> findByResource(String resourceId);

    /** Only reservations that still occupy their slot (not cancelled / no-show). */
    List<Reservation> findActiveByResource(String resourceId);

    List<Reservation> findByUser(String userId);

    /**
     * Runs the action while holding the repository lock, so "check for conflicts, then save"
     * cannot interleave with another thread doing the same (prevents double booking).
     */
    <T> T atomically(Supplier<T> action);
}
