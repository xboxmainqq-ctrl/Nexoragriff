# NEXORA API

Core plugin and shared module foundation for the NEXORA Nukkit-MOT server.

## Requirements

- JDK 21 to run the Gradle toolchain.
- Nukkit-MOT server. The plugin is compiled to Java 17 bytecode for compatibility with Java 17+ runtimes.

## Build

From this directory:

```bash
gradle clean build
```

The plugin JAR is created at `build/libs/NEXORA_API-1.4.0.jar`.

## Current foundation

- Nukkit-MOT compile-only dependency (the server supplies Nukkit classes at runtime).
- Plugin entry point and lifecycle.
- Module registration, lookup, enable/disable, unregister and reverse-order shutdown lifecycle.
- Thread-safe service registry for sharing feature APIs between plugins.
- Typed synchronous event bus with priorities, cancellable events and removable subscriptions.
- Immutable player profile and live-session models with service contracts.
- Shared placeholder context, resolver and service contracts.
- Scheduler, typed configuration and player notification service contracts.

## Using the service registry

A feature plugin should declare a public service interface and register its implementation:

```java
public interface EconomyService {
    double getBalance(String playerName);
}

// During the feature plugin's onEnable():
NEXORAAPI api = NEXORAAPI.getInstance();
boolean registered = api.getServiceManager().register(
    EconomyService.class,
    new EconomyServiceImpl()
);
```

Another plugin can retrieve it safely:

```java
EconomyService economy = NEXORAAPI.getInstance()
    .getServiceManager()
    .get(EconomyService.class)
    .orElseThrow(() -> new IllegalStateException("Economy service unavailable"));
```

Plugins using NEXORA API should declare `depend: [NEXORA_API]` in their `plugin.yml` so the API loads first.

## Using the event bus

Define an event type (a normal Java class is enough):

```java
public final class PlayerProfileLoadedEvent {
    private final String playerName;

    public PlayerProfileLoadedEvent(String playerName) {
        this.playerName = playerName;
    }

    public String getPlayerName() {
        return playerName;
    }
}
```

Subscribe and keep the returned handle if the listener should later be removed:

```java
EventSubscription subscription = NEXORAAPI.getInstance()
    .getEventBus()
    .subscribe(PlayerProfileLoadedEvent.class, EventPriority.NORMAL, false,
        event -> getLogger().info("Profile loaded: " + event.getPlayerName()));

// When no longer needed:
subscription.close();
```

Post the event from a plugin:

```java
NEXORAAPI.getInstance().getEventBus()
    .post(new PlayerProfileLoadedEvent(player.getName()));
```

Events are dispatched synchronously on the calling thread. Use the Nukkit scheduler before performing world or player operations from an asynchronous task. Listeners are matched by exact event class. Implement `CancellableEvent` for cancellable event types; listeners registered with `ignoreCancelled = true` are skipped after cancellation.

## Player profiles

The API defines a storage-independent profile model. It does not keep a live Nukkit `Player` reference, so profile data can be used by database and gameplay plugins independently.

A storage plugin can implement `PlayerProfileService` and register it in the shared service registry:

```java
public final class MyProfileStorage implements PlayerProfileService {
    // Implement the asynchronous methods using your database.
}

NEXORAAPI.getInstance().getServiceManager()
    .register(PlayerProfileService.class, new MyProfileStorage());
```

Other plugins can request the contract without depending on the storage implementation:

```java
PlayerProfileService profiles = NEXORAAPI.getInstance()
    .getServiceManager()
    .require(PlayerProfileService.class);

profiles.findById(playerUuid).thenAccept(profile -> {
    profile.ifPresent(value -> getLogger().info("Loaded " + value.lastKnownName()));
});
```

All profile operations are asynchronous by contract. Database implementations should perform I/O off the server thread. Schedule any Nukkit player/world access back onto the server thread before touching live game objects.

## Scheduler, configuration and notifications

These are service contracts, not duplicate implementations of Nukkit internals. A provider plugin registers an implementation through `ServiceManager`; feature plugins depend only on the public interface.

Schedule server-thread work:

```java
SchedulerService scheduler = NEXORAAPI.getInstance()
    .getServiceManager().require(SchedulerService.class);

ScheduledTask task = scheduler.runLaterSync(() -> {
    // Safe place for server-thread Nukkit operations.
}, 20L);

// Cancel when the owning feature is disabled:
task.cancel();
```

Delays and periods use server ticks. Async tasks must not touch live Nukkit world/player state unless the operation is documented as thread-safe.

Send a UI-independent notification:

```java
NotificationService notifications = NEXORAAPI.getInstance()
    .getServiceManager().require(NotificationService.class);

notifications.send(playerUuid,
    Notification.success("NEXORA", "Your profile has loaded!"));
```

A notification provider may render the payload in chat, a form or a HUD. `NotificationType` describes the semantic style, while `durationTicks` is an optional presentation hint.

Read typed configuration values through the provider:

```java
ConfigurationService config = NEXORAAPI.getInstance()
    .getServiceManager().require(ConfigurationService.class);

boolean enabled = config.getBoolean("hud.enabled", true);
int updateTicks = config.getInt("hud.update-ticks", 20);
```

The provider owns the backing format and persistence. Call `save()` after changes and `reload()` to refresh values from storage.

## Player sessions

`PlayerSession` is an immutable snapshot for one connection. Its `sessionId` distinguishes reconnects, while `playerId` identifies the persistent player. A session provider can register `PlayerSessionService` so TAB, HUD and gameplay plugins share the same online-session view.

```java
PlayerSessionService sessions = NEXORAAPI.getInstance()
    .getServiceManager().require(PlayerSessionService.class);

sessions.findByPlayerId(playerUuid).ifPresent(session -> {
    long onlineMillis = session.getDurationMillis(java.time.Instant.now());
});
```

The API defines the contract; the provider is responsible for tracking Nukkit join/quit events and returning immutable snapshots.

## Placeholders

The placeholder service is built into NEXORA_API and is registered automatically during startup, so feature plugins can retrieve it immediately. It is shared by TAB, HUD, menus and chat/message plugins. Resolver names omit percent signs:

```java
PlaceholderService placeholders = NEXORAAPI.getInstance()
    .getServiceManager().require(PlaceholderService.class);

placeholders.register("server_name", context -> "NEXORA");
String rendered = placeholders.apply(
    "Welcome %player_name% to %server_name%!", context);
```

A resolver can use `PlaceholderContext` to read the optional player identity and immutable custom values. Registering a duplicate name should fail rather than silently replace another plugin's resolver; use `unregister` before replacing a resolver.

## Next steps

1. Verify the exact Nukkit-MOT artifact/version used by the hosted server and run a clean build.
2. Implement provider plugins for sessions, placeholders, scheduler, configuration and notifications.
3. Build HUD, TAB and UI modules on top of these shared services.
