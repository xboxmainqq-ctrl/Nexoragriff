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

The plugin JAR is created at `build/libs/NEXORA_API-1.2.0.jar`.

## Current foundation

- Nukkit-MOT compile-only dependency (the server supplies Nukkit classes at runtime).
- Plugin entry point and lifecycle.
- Module registration, lookup, enable/disable, unregister and reverse-order shutdown lifecycle.
- Thread-safe service registry for sharing feature APIs between plugins.
- Typed synchronous event bus with priorities, cancellable events and removable subscriptions.
- Immutable player profile model and asynchronous profile persistence contract.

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

## Next steps

1. Verify the exact Nukkit-MOT artifact/version used by the hosted server and run a clean build.
2. Add a scheduler abstraction after confirming the server API signatures.
3. Add configuration and notification service contracts.
4. Implement HUD and UI modules against the verified Nukkit-MOT API.
