package main.java.com.campus.reservations.repository;

import main.java.com.campus.reservations.model.Reservation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/** Thread-safe in-memory repository; every method and {@link #atomically} share one monitor. */
public class InMemoryReservationRepository implements ReservationRepository {

    private final Map<String, Reservation> store = new LinkedHashMap<>();

    @Override
    public synchronized void save(Reservation reservation) {
        store.put(reservation.getId(), reservation);
    }

    @Override
    public synchronized Optional<Reservation> findById(String id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public synchronized boolean remove(String id) {
        return store.remove(id) != null;
    }

    @Override
    public synchronized List<Reservation> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public synchronized List<Reservation> findByResource(String resourceId) {
        List<Reservation> out = new ArrayList<>();
        for (Reservation r : store.values()) {
            if (r.getResourceId().equals(resourceId)) out.add(r);
        }
        return out;
    }

    @Override
    public synchronized List<Reservation> findActiveByResource(String resourceId) {
        List<Reservation> out = new ArrayList<>();
        for (Reservation r : store.values()) {
            if (r.getResourceId().equals(resourceId) && r.isActive()) out.add(r);
        }
        return out;
    }

    @Override
    public synchronized List<Reservation> findByUser(String userId) {
        List<Reservation> out = new ArrayList<>();
        for (Reservation r : store.values()) {
            if (r.getUserId().equals(userId)) out.add(r);
        }
        return out;
    }

    @Override
    public synchronized <T> T atomically(Supplier<T> action) {
        return action.get();
    }
}
