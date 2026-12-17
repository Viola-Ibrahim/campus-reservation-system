package main.java.com.campus.waitlist.observer;

import main.java.com.campus.waitlist.model.Notification;

public interface WaitlistObserver {
    void update(Notification notification);
}
