package ru.nexora.api.notification;

import ru.nexora.api.service.NexoraService;

import java.util.UUID;

/**
 * Delivery contract for player-facing notifications.
 * Implementations decide how notifications are rendered (chat, forms, HUD).
 */
public interface NotificationService extends NexoraService {

    /** Sends a notification to an online player identified by UUID. */
    boolean send(UUID playerId, Notification notification);

    /** Sends a notification to all currently online players. */
    int broadcast(Notification notification);
}
