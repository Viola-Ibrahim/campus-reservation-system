package test.java.com.campus.waitlist;

import main.java.com.campus.waitlist.model.Notification;
import main.java.com.campus.waitlist.service.NotificationService;
import main.java.com.campus.waitlist.observer.WaitlistObserver;
import org.junit.jupiter.api.Test;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class NotificationServiceTest {
    @Test void sendsNotificationToRegisteredObservers() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-17T08:00:00Z"), ZoneOffset.UTC);
        NotificationService service = new NotificationService(clock);
        List<Notification> received = new ArrayList<>();
        WaitlistObserver observer = received::add;
        service.addObserver(observer);

        service.send("S1", "A slot is available");

        assertEquals(1, received.size());
        assertEquals("S1", received.get(0).getUserId());
        assertEquals("A slot is available", received.get(0).getMessage());
        assertEquals(Instant.parse("2026-12-17T08:00:00Z"),
                received.get(0).getSentAt().toInstant(ZoneOffset.UTC));
    }

    @Test void removedObserverDoesNotReceiveNotifications() {
        NotificationService service = new NotificationService();
        List<Notification> received = new ArrayList<>();
        WaitlistObserver observer = received::add;
        service.addObserver(observer);
        service.removeObserver(observer);

        service.send("S1", "Test");

        assertTrue(received.isEmpty());
    }

    @Test void addingSameObserverTwiceDoesNotDuplicateDelivery() {
        NotificationService service = new NotificationService();
        List<Notification> received = new ArrayList<>();
        WaitlistObserver observer = received::add;
        service.addObserver(observer);
        service.addObserver(observer);

        service.send("S1", "Test");

        assertEquals(1, received.size());
    }
}
