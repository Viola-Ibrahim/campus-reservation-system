package main.java.com.campus.waitlist.model;

import java.time.LocalDateTime;

public class Notification {
    private final String userId;
    private final String message;
    private final LocalDateTime sentAt;

    public Notification(String userId, String message, LocalDateTime sentAt) {
        this.userId = userId;
        this.message = message;
        this.sentAt = sentAt;
    }
    public String getUserId() { return userId; }
    public String getMessage() { return message; }
    public LocalDateTime getSentAt() { return sentAt; }
}
