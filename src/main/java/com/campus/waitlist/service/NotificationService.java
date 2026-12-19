package main.java.com.campus.waitlist.service;

import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.observer.WaitlistObserver;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/** OBSERVER pattern - Subject. Publishes waitlist notifications to every registered observer. */
public class NotificationService {
    private static final Logger LOG = Logger.getLogger(NotificationService.class.getName());

    private final List<WaitlistObserver> observers = new CopyOnWriteArrayList<>();
    private final Clock clock;

    public NotificationService() { this(Clock.systemDefaultZone()); }
    public NotificationService(Clock clock) { this.clock = clock; }

    public void addObserver(WaitlistObserver observer) {
        if (observer != null && !observers.contains(observer)) observers.add(observer);
    }
    public void removeObserver(WaitlistObserver observer) { observers.remove(observer); }

    /**
     * Delivers the notification to every observer. A failing observer is logged and skipped:
     * it must neither block the other observers nor break the booking lifecycle that triggered it.
     */
    public void send(String userId, String message) {
        Notification notification = new Notification(userId, message, LocalDateTime.now(clock));
        for (WaitlistObserver observer : observers) {
            try {
                observer.update(notification);
            } catch (RuntimeException ex) {
                LOG.log(Level.WARNING, "Waitlist observer failed: " + ex, ex);
            }
        }
    }
}
