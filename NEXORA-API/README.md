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

## Next steps

1. Verify the exact server artifact/version used by the hosted server.
2. Add a public service registry for cross-plugin APIs.
3. Add player and scheduler abstractions.
4. Implement HUD and UI modules against the verified Nukkit-MOT API.
