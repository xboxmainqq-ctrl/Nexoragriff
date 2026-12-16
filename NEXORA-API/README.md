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

The plugin JAR is created at `build/libs/NEXORA_API-3.0.0.jar`.

## Current foundation

- Nukkit-MOT compile-only dependency (the server supplies Nukkit classes at runtime).
- Plugin entry point and lifecycle.
- Module registration, lookup, enable/disable, unregister and reverse-order shutdown lifecycle.
- Thread-safe service registry for sharing feature APIs between plugins.
- Typed synchronous event bus with priorities, cancellable events and removable subscriptions.
- Immutable player profile and live-session models with service contracts.
- Shared placeholder context, resolver and service contracts.
- Decimal-safe standard economy ledger and a separate integer-based premium-currency wallet service contract.
- Rank definitions, timed player assignments and permission service contract.
- `saveRank` and `deleteRank` operations for persistent rank definitions.
- Scheduler, typed configuration and player notification service contracts.

## Using the service registry

A feature plugin should declare a public service interface and register its implementation:

```java
public interface ServerInfoService {
    String getServerDisplayName();
}

// During the feature plugin's onEnable():
NEXORAAPI api = NEXORAAPI.getInstance();
boolean registered = api.getServiceManager().register(
    ServerInfoService.class,
    new ServerInfoServiceImpl()
);
```

Another plugin can retrieve it safely:

```java
ServerInfoService serverInfo = NEXORAAPI.getInstance()
    .getServiceManager()
    .get(ServerInfoService.class)
    .orElseThrow(() -> new IllegalStateException("Server info service unavailable"));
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

## Economy

`EconomyService` is an asynchronous contract for balance lookup, deposits, withdrawals, player-to-player transfers and transaction history. Amounts use `BigDecimal`, not floating-point numbers. The provider chooses the currency precision and formatting, persists the ledger and must make each operation atomic. A withdrawal must never create a negative balance, and a transfer must either debit and credit both accounts or change neither.

```java
EconomyService economy = NEXORAAPI.getInstance()
    .getServiceManager().require(EconomyService.class);

economy.getBalance(playerUuid).thenAccept(balance -> {
    getLogger().info("Balance: " + balance.toPlainString());
});

economy.deposit(playerUuid, new java.math.BigDecimal("125.50"), "Quest reward");
```

Each completed operation returns an immutable `EconomyTransaction` ledger entry. Providers should return newest-first history and reject non-positive amounts. A storage/economy plugin must register the `EconomyService` implementation; NEXORA_API does not create balances or a database by itself.

## Ranks and permissions

`Rank` describes a rank's display name, prefix, suffix, weight, permissions and optional parent rank. `PlayerRank` represents a player's assignment, including an optional expiry time. `RankService` provides asynchronous lookup, assignment/removal and effective permission checks.

```java
RankService ranks = NEXORAAPI.getInstance()
    .getServiceManager().require(RankService.class);

ranks.hasPermission(playerUuid, "nexora.fly").thenAccept(allowed -> {
    if (allowed) {
        // Schedule any live Nukkit player operation on the server thread.
    }
});

ranks.setPlayerRank(playerUuid, "vip", adminUuid, null); // permanent assignment
```

The provider owns rank persistence, expiry processing, parent-rank inheritance and wildcard permission semantics. It should reject unknown parent ranks and prevent inheritance cycles. `expiresAt == null` means the assignment is permanent. The API defines the contract; the separate `NEXORA_DATA` plugin provides the SQLite implementation.

## NEXORA_DATA SQLite provider

The separate `NEXORA_DATA` plugin implements `PlayerProfileService`, `EconomyService`, `PremiumCurrencyService` and `RankService` using SQLite. It registers those services automatically when it starts. Its database file is stored in the plugin's data folder. JDBC work runs on a dedicated single-thread executor; callers receive `CompletionStage` results and should not block the server thread waiting for them.

Install both `NEXORA_API` and `NEXORA_DATA`; the data plugin declares a dependency on the API. Build the API first, then build `NEXORA_DATA` so its compile-only API JAR is available:

```bash
cd NEXORA-API && gradle clean build
cd ../NEXORA-DATA && gradle clean build
```

The SQLite JDBC driver is embedded in the `NEXORA_DATA` JAR. Back up the `plugins/NEXORA_DATA/data.db` file before server migrations or manual database changes.

## Next steps

1. Run the CI build and verify both artifacts against the exact hosted Nukkit-MOT version.
2. Add session tracking and provider implementations for scheduler, configuration and notifications.
3. Build HUD, TAB, shop and gameplay systems on top of these shared services.


## NEXORA platform facade (2.0)

Feature plugins should use the platform facade instead of importing Nukkit classes for common player operations. The Nukkit-specific adapter is kept inside NEXORA_API:

```java
NEXORAAPI api = NEXORAAPI.getInstance();
NexoraPlatform platform = api.getPlatform();

platform.getPlayer(playerUuid).ifPresent(player -> {
    player.sendMessage("Welcome to NEXORA!");
    if (player.hasPermission("nexora.example")) {
        getLogger().info(player.getName() + " has the example permission.");
    }
});

int online = platform.getOnlineCount();
platform.broadcast("NEXORA is online!");
```

Available facade types:

- `NexoraPlatform` — lookup players, list online players, count and broadcast.
- `NexoraPlayer` — UUID, name, online state, permission checks and messaging.

The facade is an adapter over Nukkit-MOT, not a replacement game engine. Plugins that need features not yet covered by the facade must use a dedicated NEXORA adapter/service rather than spreading Nukkit dependencies through feature code. Existing API services remain available for compatibility.


## Worlds, locations and blocks (2.0)

NEXORA_API registers a platform-neutral `NexoraWorldService` at startup. Feature plugins can find loaded worlds and read or set blocks without importing Nukkit `Level` or `Block` classes:

```java
NexoraWorldService worlds = NEXORAAPI.getInstance().getWorlds();
worlds.getWorld("nex").ifPresent(world -> {
    NexoraBlock block = world.getBlockAt(100, 64, 100);
    getLogger().info("Block: " + block.name());

    // Numeric block ID and data are used as the portable initial block descriptor.
    world.setBlockAt(100, 65, 100, 1, 0);
});
```

`NexoraLocation` stores a world name and precise coordinates, with floor-based block coordinate helpers. `NexoraBlock` is an immutable read-only snapshot. World block operations must be called on the server thread; do not call them from database/async worker threads.

The Nukkit-MOT adapter remains internal to NEXORA_API. The public world contracts are independent of Nukkit types. Block ID/data are a compatibility bridge for now; a later registry will add namespaced block identifiers and richer block-state support.


## Player inventories and item stacks (2.0)

The player facade exposes a portable inventory view and immutable item descriptors. Inventory access is a live server operation and must be performed on the server thread:

```java
NexoraPlayer player = NEXORAAPI.getInstance().getPlatform()
    .getPlayer(playerUuid).orElseThrow();
NexoraInventory inventory = player.getInventory();

NexoraItem firstSlot = inventory.getItem(0);
inventory.setItem(0, new NexoraItem(264, 0, 3)); // three diamonds
```

The initial item descriptor uses numeric item ID, data and amount for compatibility with the current Nukkit-MOT item registry. A future registry layer will add namespaced identifiers and richer item metadata/NBT support.


## Native event bridge (2.1)

NEXORA_API now listens to selected Nukkit-MOT events internally and republishes immutable platform events through `NEXORAEventBus`. Feature plugins can subscribe without importing Nukkit event classes:

```java
NEXORAEventBus bus = NEXORAAPI.getInstance().getEventBus();

EventSubscription joinSub = bus.subscribe(
    NexoraPlayerJoinEvent.class,
    event -> getLogger().info(event.playerName() + " joined NEXORA")
);

EventSubscription breakSub = bus.subscribe(
    NexoraBlockBreakEvent.class,
    event -> getLogger().info(
        event.playerName() + " broke block " + event.blockId()
            + " at " + event.location()
    )
);
```

The initial bridge publishes player join/quit, block break/place and block interaction snapshots. These events are observational: cancelling a NEXORA event does not cancel the underlying Nukkit action. This keeps the first bridge safe and predictable; a separate cancellable adapter can be added with explicit cancellation semantics later. Close subscriptions when the owning feature is disabled. The API unregisters its native listener during shutdown.


## Virtual menus (2.1)

NEXORA_API provides a platform-neutral GUI service. Feature plugins define a menu and button callbacks without importing Nukkit inventory or event classes. The Nukkit-MOT provider opens a per-player virtual chest window; it does not place or modify a chest block in the world.

```java
NEXORAAPI api = NEXORAAPI.getInstance();
NexoraMenu menu = NexoraMenu.create(27, "§l§6NEXORA");

menu.setButton(13, NexoraMenuButton.builder(new NexoraItem(264, 0, 1))
    .name("§bАлмазы")
    .lore("§7Нажми, чтобы получить награду")
    .onClick(click -> {
        click.player().sendMessage("§aТы выбрал алмазы!");
    })
    .build());

NexoraPlayer player = api.getPlatform()
    .getPlayer(playerUuid)
    .orElseThrow();

boolean opened = api.getMenus().open(player, menu);
```

Supported chest sizes are 27 and 54 slots. Menu inventories are created separately for each player. Click transactions involving the menu are cancelled before items can be moved, taken or shift-clicked; the selected button callback is then invoked. The provider tracks close and quit events and cleans up open windows during API shutdown.

The initial GUI item descriptor uses the portable numeric item ID/data/amount model from `NexoraItem`. Custom names and lore are presentation metadata. As with other live player operations, open/close and menu callbacks run on the server thread. Do not call the GUI service from database worker threads; schedule the operation onto the server thread first.

The virtual chest is still rendered by the Bedrock client using the container UI supported by its protocol. NEXORA GUI hides Nukkit implementation details from feature plugins; it does not add client-side UI capabilities that the Bedrock client does not support.


## NEXORA GUI PRO (2.2)

The GUI layer now supports page books, live refresh and reusable layouts. Button callbacks receive the `NexoraMenuClick` context, including the menu service used to open the next page.

Create a paginated menu from a list of buttons:

```java
List<NexoraMenuButton> entries = new ArrayList<>();
for (int i = 0; i < 70; i++) {
    int selected = i;
    entries.add(NexoraMenuButton.builder(new NexoraItem(264, 0, 1))
        .name("§bEntry #" + (i + 1))
        .onClick(click -> click.player().sendMessage("Selected " + selected))
        .build());
}

NexoraMenuBook book = NexoraMenuBook.fromButtons("§l§6NEXORA", 54, entries);
NexoraPlayer player = NEXORAAPI.getInstance().getPlatform()
    .getPlayer(playerUuid).orElseThrow();

book.open(NEXORAAPI.getInstance().getMenus(), player, 0);
```

The book reserves the bottom row for previous-page, page-number and next-page controls. Page changes open the selected page automatically.

Update a currently open menu after changing its buttons:

```java
NexoraMenu menu = NEXORAAPI.getInstance().getMenus()
    .getOpenMenu(playerUuid).orElseThrow();

menu.setButton(13, updatedButton);
NEXORAAPI.getInstance().getMenus().refresh(player);
```

Reusable layout helpers can fill empty slots or add a border without replacing existing buttons:

```java
NexoraMenuTemplates.addBorder(menu, borderButton);
NexoraMenuTemplates.fillEmptySlots(menu, backgroundButton);
```

The Nukkit-MOT provider plays the Bedrock-compatible `random.click` sound when a configured menu button is activated. Menu refresh updates the virtual inventory in place; it does not close and reopen the window. All GUI operations and callbacks must run on the server thread. These are server-side GUI conveniences: the actual window visuals and available client interactions remain bounded by the Bedrock protocol and client.


## NEXORA custom item registry (2.4)

NEXORA_API now provides a shared, thread-safe registry for namespaced custom item definitions. A definition contains a stable ID, a vanilla Bedrock base item, display name, lore and maximum stack size:

```java
NEXORAAPI api = NEXORAAPI.getInstance();

NexoraItemDefinition crystal = new NexoraItemDefinition(
    "nexora:ancient_crystal",
    new NexoraItem(264, 0, 1) // diamond as the current client-side visual,
    "§dДревний кристалл",
    List.of("§7Редкий предмет NEXORA", "§8Можно использовать в квестах"),
    16
);

api.getItems().register(crystal);

NexoraCustomItemStack stack =
    api.getItems().createStack("nexora:ancient_crystal", 4);
```

Replace `amethystShardId` with the numeric item ID supported by the exact Nukkit-MOT build in use. Definitions are registered once; duplicate namespaced IDs are rejected. The registry is in-memory and is cleared when the API plugin is unloaded.

Convert the logical stack into a portable inventory descriptor:

```java
NexoraCustomItemStack crystalStack = api.getItems()
    .createStack("nexora:ancient_crystal", 4);

NexoraPlayer nexoraPlayer = api.getPlatform()
    .getPlayer(playerUuid).orElseThrow();

nexoraPlayer.getInventory().setItem(0, crystalStack.asBaseItem());

// Read the item back. The Nukkit adapter restores the NEXORA ID from item NBT.
NexoraItem found = nexoraPlayer.getInventory().getItem(0);
if ("nexora:ancient_crystal".equals(found.customId())) {
    api.getItems().find(found.customId()).ifPresent(definition ->
        nexoraPlayer.sendMessage("You have " + definition.displayName()));
}
```

The Nukkit inventory adapter stores the namespaced identity in the item's `nexora:item_id` NBT string and applies the configured custom name and lore. Existing three-argument `new NexoraItem(id, data, amount)` calls remain source-compatible. The custom ID is metadata, not cryptographic protection: plugins should still validate item ownership and permissions before granting valuable effects.


## Custom item use events (2.5)

The native event bridge now detects right-clicks with a registered NEXORA custom item in hand. It works for right-clicking both air and blocks. The API reads the `nexora:item_id` NBT marker, checks that the ID is currently registered, and publishes `NexoraCustomItemUseEvent` on the shared event bus.

Subscribe from a feature plugin:

```java
NEXORAAPI api = NEXORAAPI.getInstance();

EventSubscription useSubscription = api.getEventBus().subscribe(
    NexoraCustomItemUseEvent.class,
    event -> {
        if (!"nexora:ancient_crystal".equals(event.customItemId())) {
            return;
        }

        api.getPlatform().getPlayer(event.playerId()).ifPresent(player ->
            player.sendMessage("§dДревний кристалл активирован!")
        );

        // event.action() is RIGHT_CLICK_AIR or RIGHT_CLICK_BLOCK.
        // event.targetLocation() is null when the player clicked air.
    }
);
```

Keep the returned subscription and close it when the feature plugin is disabled:

```java
useSubscription.close();
```

The event contains the player UUID/name, registered custom item ID, portable item snapshot, native action name and optional target block location. It is observational: the first version does not cancel the native click or consume the item automatically. A feature plugin should perform its own cooldown, permission and item-count checks before applying effects. Only server-created/marked items with a currently registered ID are recognized; the NBT marker is metadata, not anti-cheat protection.

**Important Bedrock limitation:** the registry does not allocate a new native Bedrock item ID. A genuinely new client-side icon/model still requires a compatible resource pack and client-supported item mapping.


## NEXORA API 3.0 — provider-safe service lifecycle

Version 3.0 keeps the existing public service contracts and adds scoped service
registrations for provider plugins. A provider receives an ownership handle
when it registers a service. Closing that handle unregisters the service only
if the same implementation is still registered. This prevents a plugin that
is shutting down from accidentally removing a replacement provider.

```java
ServiceRegistration<EconomyService> registration = api.getServiceManager()
    .registerScoped(EconomyService.class, economyProvider)
    .orElseThrow(() -> new IllegalStateException("EconomyService already has a provider"));

// During plugin shutdown:
registration.close();
```

The handle is safe to close more than once. Existing `register`, `replace`,
`get`, `require` and `unregister` methods remain available. Registered
service type listings are now immutable snapshots rather than live views.

`NEXORA_DATA` uses scoped registrations for its profile, economy and rank
providers. If any required service is already owned by another provider, it
releases only the registrations it successfully acquired and shuts down
without overwriting that provider.

### Compatibility and build order

- API 3.0.0 retains the existing service interfaces and Java 17 bytecode target.
- Build with JDK 21; run on the server's supported Java 21 runtime.
- Build `NEXORA-API` first, then `NEXORA-DATA`, `NEXORA-ECONOMY`,
  `NEXORA-TEST`, and plugins that compile against the API JAR.
- Install API 3.0.0 before installing updated provider/consumer JARs.

## Premium currency (NEXCoins)

`PremiumCurrencyService` is a separate asynchronous wallet contract for premium currency. It is intentionally not an alias for `EconomyService`: standard Survival coins and NEXCoins are stored in different SQLite tables and cannot affect each other's balances.

```java
PremiumCurrencyService nexCoins = NEXORAAPI.getInstance()
    .getServiceManager().require(PremiumCurrencyService.class);

nexCoins.getPremiumBalance(playerUuid).thenAccept(balance -> {
    getLogger().info("NEXCoins: " + balance);
});

nexCoins.depositPremium(playerUuid, 25L);
```

`NEXORA_DATA` provides this service through the `premium_currency_accounts` table. `NEXORA_Donate` uses it for `/nexcoins` and `/nexcoin`; on first startup it imports existing balances from `NEXORA_Donate/nexcoins.yml` with insert-if-absent semantics, so an existing SQLite balance is never overwritten. Keep the legacy YAML file as a backup until the server has been verified after migration.


## Donor rank assignments

`DonorRankService` stores donor privilege assignments independently from `RankService`, which is reserved for the administrative/staff hierarchy. Both use the shared immutable `PlayerRank` assignment model and support permanent or expiring assignments. The SQLite provider stores donor assignments in `donor_player_ranks`; rank definitions, display labels, command allow-lists and cosmetic settings remain owned by the donor plugin.
