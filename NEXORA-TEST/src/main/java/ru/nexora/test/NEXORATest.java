package ru.nexora.test;

import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.plugin.PluginBase;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyService;
import ru.nexora.api.event.EventSubscription;
import ru.nexora.api.event.platform.NexoraCustomItemUseEvent;
import ru.nexora.api.gui.NexoraMenu;
import ru.nexora.api.gui.NexoraMenuButton;
import ru.nexora.api.gui.NexoraMenuService;
import ru.nexora.api.item.NexoraItemDefinition;
import ru.nexora.api.item.NexoraItemRegistry;
import ru.nexora.api.platform.NexoraInventory;
import ru.nexora.api.platform.NexoraItem;
import ru.nexora.api.platform.NexoraPlayer;
import ru.nexora.api.platform.NexoraWorld;
import ru.nexora.api.platform.NexoraWorldService;
import ru.nexora.api.player.PlayerProfileService;
import ru.nexora.api.rank.RankService;
import ru.nexora.api.service.ServiceManager;

import java.math.BigDecimal;
import java.util.List;

/** In-game smoke-test plugin for the NEXORA API and optional DATA provider. */
public final class NEXORATest extends PluginBase {
    private static final String TEST_ITEM_ID = "nexora_test:diagnostic_crystal";
    private NEXORAAPI api;
    private EventSubscription customItemSubscription;

    @Override
    public void onEnable() {
        api = NEXORAAPI.getInstance();
        if (api == null) {
            getLogger().error("NEXORA_API is not ready; disabling NEXORA_TEST.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        customItemSubscription = api.getEventBus().subscribe(
                NexoraCustomItemUseEvent.class,
                event -> api.getPlatform().getPlayer(event.playerId()).ifPresent(player ->
                        player.sendMessage("§d[NEXORA TEST] Custom item event: " + event.customItemId()
                                + " / " + event.action()))
        );
        getLogger().info("NEXORA_TEST enabled. Use /ntest all in-game.");
    }

    @Override
    public void onDisable() {
        if (customItemSubscription != null) {
            customItemSubscription.close();
            customItemSubscription = null;
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("ntest")) return false;
        if (!sender.hasPermission("nexora.test")) {
            sender.sendMessage("§cYou do not have permission.");
            return true;
        }
        String section = args.length == 0 ? "all" : args[0].toLowerCase();
        NexoraPlayer player = api.getPlatform().getPlayer(sender.getName()).orElse(null);
        if (player == null && !section.equals("data") && !section.equals("status")) {
            sender.sendMessage("§cThis test requires an online player. Run it in-game.");
            return true;
        }
        sender.sendMessage("§6[NEXORA TEST] §fRunning: " + section);
        switch (section) {
            case "all" -> {
                testPlayer(player);
                testWorlds(player);
                testGui(player);
                testItems(player);
                testData(player);
                testEvents(player);
            }
            case "player" -> testPlayer(player);
            case "world" -> testWorlds(player);
            case "gui" -> testGui(player);
            case "items" -> testItems(player);
            case "data" -> testData(player);
            case "events" -> testEvents(player);
            case "status" -> testStatus(sender);
            default -> sender.sendMessage("§eUsage: /ntest [all|player|world|gui|items|data|events|status]");
        }
        return true;
    }

    private void testPlayer(NexoraPlayer player) {
        boolean ok = player != null && player.isOnline() && player.getUniqueId() != null
                && player.getInventory() != null;
        result(player, "Player facade", ok, player == null ? "not resolved" : player.getName());
        if (player != null) result(player, "Inventory adapter", player.getInventory().getSize() > 0,
                "slots=" + player.getInventory().getSize());
    }

    private void testWorlds(NexoraPlayer player) {
        NexoraWorldService worlds = api.getWorlds();
        boolean ok = worlds != null && !worlds.getLoadedWorlds().isEmpty();
        result(player, "World service", ok, "loaded=" + (worlds == null ? 0 : worlds.getLoadedWorlds().size()));
        if (worlds != null) {
            for (NexoraWorld world : worlds.getLoadedWorlds()) {
                player.sendMessage("§7 • " + world.getName() + " (" + world.getMinHeight()
                        + ".." + world.getMaxHeight() + ")");
            }
        }
    }

    private void testGui(NexoraPlayer player) {
        NexoraMenu menu = NexoraMenu.create(27, "§l§bNEXORA Diagnostics");
        menu.setButton(11, NexoraMenuButton.builder(new NexoraItem(266, 0, 1))
                .name("§eGUI test")
                .lore("§7Virtual inventory", "§aClick to confirm")
                .onClick(click -> click.player().sendMessage("§a[NEXORA TEST] GUI callback works!"))
                .build());
        boolean opened = api.getMenus().open(player, menu);
        result(player, "Virtual GUI", opened, "27-slot menu");
    }

    private void testItems(NexoraPlayer player) {
        NexoraItemRegistry registry = api.getItems();
        NexoraItemDefinition definition = new NexoraItemDefinition(
                TEST_ITEM_ID, new NexoraItem(264, 0, 1), "§dDiagnostic Crystal",
                List.of("§7NEXORA custom item test", "§eRight-click to test event"), 1);
        boolean registered = registry.find(TEST_ITEM_ID).isPresent() || registry.register(definition);
        boolean given = false;
        if (registered) {
            NexoraItem item = registry.createStack(TEST_ITEM_ID, 1).asBaseItem();
            NexoraInventory inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getSize(); slot++) {
                NexoraItem current = inventory.getItem(slot);
                if (current == null || current.isEmpty()) {
                    given = inventory.setItem(slot, item);
                    if (given) break;
                }
            }
        }
        result(player, "Custom item registry", registered, TEST_ITEM_ID);
        result(player, "Custom item inventory", given, given ? "crystal added; right-click it" : "inventory full or setItem failed");
    }

    private void testData(NexoraPlayer player) {
        ServiceManager services = api.getServiceManager();
        boolean profiles = services.isRegistered(PlayerProfileService.class);
        boolean economy = services.isRegistered(EconomyService.class);
        boolean ranks = services.isRegistered(RankService.class);
        result(player, "PlayerProfileService", profiles, profiles ? "provider registered" : "NEXORA_DATA not loaded");
        result(player, "EconomyService", economy, economy ? "provider registered" : "NEXORA_DATA not loaded");
        result(player, "RankService", ranks, ranks ? "provider registered" : "NEXORA_DATA not loaded");
        if (player != null && profiles) {
            services.require(PlayerProfileService.class).loadOrCreate(player.getUniqueId(), player.getName())
                    .whenComplete((profile, error) -> getServer().getScheduler().scheduleTask(this, () -> {
                        if (error != null) {
                            player.sendMessage("§c[FAIL] Profile persistence: " + error.getMessage());
                        } else {
                            player.sendMessage("§a[PASS] Profile persistence: " + profile.lastKnownName());
                        }
                    }));
        }
        if (player != null && economy) {
            services.require(EconomyService.class).getBalance(player.getUniqueId())
                    .whenComplete((balance, error) -> getServer().getScheduler().scheduleTask(this, () -> {
                        if (error != null) player.sendMessage("§c[FAIL] Economy read: " + error.getMessage());
                        else player.sendMessage("§a[PASS] Economy read: " + balance.toPlainString());
                    }));
        }
    }

    private void testEvents(NexoraPlayer player) {
        int listeners = api.getEventBus().getListenerCount(NexoraCustomItemUseEvent.class);
        result(player, "Custom item event listener", listeners > 0, "listeners=" + listeners);
        player.sendMessage("§7Hold the Diagnostic Crystal and right-click to fire the event test.");
    }

    private void testStatus(CommandSender sender) {
        sender.sendMessage("§7API version: §f" + NEXORAAPI.API_VERSION);
        sender.sendMessage("§7Loaded worlds: §f" + api.getWorlds().getLoadedWorlds().size());
        sender.sendMessage("§7Registered services: §f" + api.getServiceManager().size());
    }

    private void result(NexoraPlayer player, String name, boolean ok, String detail) {
        player.sendMessage((ok ? "§a[PASS] " : "§c[FAIL] ") + name + " §7— " + detail);
    }
}
