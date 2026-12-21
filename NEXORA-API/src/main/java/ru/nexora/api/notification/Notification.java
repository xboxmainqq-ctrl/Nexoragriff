package ru.nexora.api.notification;

import java.util.Objects;

/**
 * Immutable notification payload independent of any particular UI system.
 *
 * durationTicks is a presentation hint; providers may ignore it for chat-only
 * delivery. A value of zero means provider default.
 */
public record Notification(
        String title,
        String message,
        NotificationType type,
        int durationTicks
) {
    public Notification {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(type, "type");
        if (durationTicks < 0) {
            throw new IllegalArgumentException("durationTicks cannot be negative");
        }
    }

    public static Notification info(String title, String message) {
        return new Notification(title, message, NotificationType.INFO, 0);
    }

    public static Notification success(String title, String message) {
        return new Notification(title, message, NotificationType.SUCCESS, 0);
    }

    public static Notification warning(String title, String message) {
        return new Notification(title, message, NotificationType.WARNING, 0);
    }

    public static Notification error(String title, String message) {
        return new Notification(title, message, NotificationType.ERROR, 0);
    }
}
