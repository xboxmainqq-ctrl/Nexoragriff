# NEXORA_DATA

SQLite persistence provider for the NEXORA server ecosystem.

## Requirements

- JDK 21 for the Gradle toolchain.
- Nukkit-MOT server.
- NEXORA_API 2.0.0 installed and loaded before this plugin.

## Build

Build the API first so its JAR is available as a compile-only dependency:

```bash
cd NEXORA-API
gradle clean build

cd ../NEXORA-DATA
gradle clean build
```

The plugin JAR is created at `build/libs/NEXORA_DATA-1.0.0.jar`. The SQLite JDBC driver is embedded in the plugin JAR.

## Installed services

On startup, NEXORA_DATA registers these implementations in the NEXORA_API service registry:

- `PlayerProfileService` — load, create, find, save and delete player profiles.
- `EconomyService` — decimal-safe balances, deposits, withdrawals, atomic transfers and transaction history.
- `RankService` — rank definitions, timed player assignments and inherited permission checks.

The plugin refuses to replace an already registered provider. If one of these service types is occupied, it unregisters only the services it registered itself, closes its database and reports the conflict.

## Database

The database is created at:

```text
plugins/NEXORA_DATA/data.db
```

SQLite uses WAL journaling and foreign-key enforcement. All JDBC access is serialized on a dedicated worker thread. The API methods return `CompletionStage`; do not call `join()` or `get()` on the server thread.

## Example: economy

```java
EconomyService economy = NEXORAAPI.getInstance()
    .getServiceManager().require(EconomyService.class);

economy.deposit(playerUuid, new BigDecimal("250.00"), "Quest reward")
    .thenAccept(transaction -> getLogger().info(
        "New balance: " + transaction.balanceAfter().toPlainString()
    ));
```

## Example: create and assign a rank

```java
RankService ranks = NEXORAAPI.getInstance()
    .getServiceManager().require(RankService.class);

Rank vip = new Rank(
    "vip", "VIP", "§6[VIP] ", "", 50, null,
    Set.of("nexora.home", "nexora.fly")
);

ranks.saveRank(vip)
    .thenCompose(ignored -> ranks.setPlayerRank(playerUuid, "vip", adminUuid, null));
```

