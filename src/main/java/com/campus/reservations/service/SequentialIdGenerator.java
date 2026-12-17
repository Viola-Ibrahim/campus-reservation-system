package main.java.com.campus.reservations.service;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** Thread-safe, human-friendly ids: RES-0001, RES-0002, ... */
public class SequentialIdGenerator implements Supplier<String> {

    private final AtomicLong counter = new AtomicLong();

    @Override
    public String get() {
        return String.format("RES-%04d", counter.incrementAndGet());
    }
}
