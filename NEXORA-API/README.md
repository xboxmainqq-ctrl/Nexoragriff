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

The plugin JAR is created at `build/libs/NEXORA_API-1.0.0.jar`.

## Current foundation

- Nukkit-MOT compile-only dependency (the server supplies Nukkit classes at runtime).
- Plugin entry point and lifecycle.
- Module registration, lookup, enable and shutdown lifecycle.
- Thread-safe service registry for sharing feature APIs between plugins.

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

## Next steps

1. Verify the exact server artifact/version used by the hosted server.
2. Add API lifecycle hooks and automatic module discovery.
3. Add player and scheduler abstractions.
4. Implement HUD and UI modules against the verified Nukkit-MOT API.
