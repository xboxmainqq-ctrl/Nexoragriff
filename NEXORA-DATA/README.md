# NEXORA_DATA 1.0.1

SQLite persistence provider for NEXORA_API 3.0.0.

## Requirements

- JDK 21 toolchain; the plugin bytecode is compiled for Java 17 compatibility.
- Nukkit-MOT 1.26.60.
- NEXORA_API 3.0.0 loaded before NEXORA_DATA.

## Build

Build the API first, then DATA:

```bash
gradle --no-daemon -p NEXORA-API clean build
gradle --no-daemon -p NEXORA-DATA clean build
```

The plugin JAR is `build/libs/NEXORA_DATA-1.0.1.jar`. SQLite JDBC is embedded in the JAR.

## Services

NEXORA_DATA registers implementations of:

- `PlayerProfileService` — player profiles.
- `EconomyService` — decimal-safe balances, atomic transfers, transaction history, and exactly-once `depositOnce` / `withdrawOnce` operations.
- `RankService` — rank definitions, timed assignments and inherited permissions.

The exactly-once operation key protects market purchases and seller payouts from being applied twice after retries or restarts.

Database path: `plugins/NEXORA_DATA/data.db`. SQLite uses WAL and foreign-key enforcement. JDBC work is serialized on a dedicated worker thread; API calls return CompletionStage and must not be joined on the server thread.
