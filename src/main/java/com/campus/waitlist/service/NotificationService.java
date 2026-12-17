package main.java.com.campus.waitlist.service;

import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.observer.WaitlistObserver;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class NotificationService {
    private final List<WaitlistObserver> observers = new CopyOnWriteArrayList<>();
    private final Clock clock;

    public NotificationService() { this(Clock.systemDefaultZone()); }
    public NotificationService(Clock clock) { this.clock = clock; }

    public void addObserver(WaitlistObserver observer) {
        if (observer != null && !observers.contains(observer)) observers.add(observer);
    }
    public void removeObserver(WaitlistObserver observer) { observers.remove(observer); }

    public void send(String userId, String message) {
        Notification notification = new Notification(userId, message, LocalDateTime.now(clock));
        for (WaitlistObserver observer : observers) observer.update(notification);
    }
}
