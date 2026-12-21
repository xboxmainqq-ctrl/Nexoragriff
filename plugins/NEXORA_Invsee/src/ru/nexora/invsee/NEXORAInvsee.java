package ru.nexora.invsee;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.inventory.InventoryType;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import me.iwareq.fakeinventories.FakeInventory;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class NEXORAInvsee extends PluginBase implements Listener {
    private final Map<UUID, Session> sessions = new HashMap<>();
    private Plugin donate;

    @Override
    public void onEnable() {
        donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().scheduleRepeatingTask(this, this::refreshViews, 10);
        getLogger().info("NEXORA_Invsee включён: отдельное окно просмотра инвентаря.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("invsee")) return false;
        if (!(sender instanceof Player viewer)) {
            sender.sendMessage("§cКоманда доступна только игроку.");
            return true;
        }
        if (!viewer.isOp() && !viewer.hasPermission("nexora.invsee.use") && !hasGrieferOrHigher(viewer.getUniqueId())) {
            viewer.sendMessage("§6✦ NEXORA §8» §cДоступно с привилегии ГРИФЕР.");
            return true;
        }
        if (args.length != 1) {
            viewer.sendMessage("§eИспользование: /invsee <игрок|off>");
            return true;
        }
        if (args[0].equalsIgnoreCase("off") || args[0].equalsIgnoreCase("close")) {
            closeView(viewer.getUniqueId());
            viewer.sendMessage("§aПросмотр инвентаря закрыт.");
            return true;
        }

        Player target = getServer().getPlayerExact(args[0]);
        if (target == null || !target.isOnline()) {
            viewer.sendMessage("§cИгрок должен быть в сети.");
            return true;
        }
        if (target.getUniqueId().equals(viewer.getUniqueId())) {
            viewer.sendMessage("§cНельзя открыть собственный инвентарь через /invsee.");
            return true;
        }

        closeView(viewer.getUniqueId());
        FakeInventory window = new FakeInventory(InventoryType.CHEST, "§l§6Инвентарь: §f" + target.getName());
        window.setDefaultItemHandler((item, event) -> event.setCancelled());
        Session session = new Session(target.getUniqueId(), window);
        sessions.put(viewer.getUniqueId(), session);

        // Снимок обновляется отдельно; клики всегда отменяются, поэтому предметы нельзя забрать.
        copyInventory(target, window);
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (!viewer.isOnline() || sessions.get(viewer.getUniqueId()) != session) return;
            if (getServer().getPlayer(target.getUniqueId()).isEmpty()) {
                closeView(viewer.getUniqueId());
                viewer.sendMessage("§cИгрок вышел с сервера.");
                return;
            }
            int id = viewer.addWindow(window);
            if (id < 0) {
                sessions.remove(viewer.getUniqueId());
                viewer.sendMessage("§cНе удалось открыть окно инвентаря.");
                return;
            }
            viewer.sendMessage("§6✦ NEXORA §8» §aОткрыт инвентарь §f" + target.getName() + "§a. §7Только просмотр.");
        }, 15);
        return true;
    }

    private boolean hasGrieferOrHigher(UUID uuid) {
        if (donate == null || !donate.isEnabled()) return false;
        try {
            Method method = donate.getClass().getMethod("getRankId", UUID.class);
            Object result = method.invoke(donate, uuid);
            String rank = result == null ? "" : result.toString().toLowerCase();
            return switch (rank) {
                case "griefer", "solvex", "phantom", "elite",
                     "magister", "eclyra", "sovereign",
                     "creator", "nexorion", "infinity", "legend" -> true;
                default -> false;
            };
        } catch (ReflectiveOperationException exception) {
            getLogger().warning("Не удалось проверить донат-ранг для /invsee: " + exception.getMessage());
            return false;
        }
    }

    private void copyInventory(Player target, FakeInventory window) {
        for (int slot = 0; slot < 36; slot++) {
            Item item = target.getInventory().getItem(slot);
            window.setItem(slot, item == null ? Item.get(0) : item.clone());
        }
        Item[] armor = target.getInventory().getArmorContents();
        for (int slot = 0; slot < 4; slot++) {
            Item item = slot < armor.length ? armor[slot] : Item.get(0);
            window.setItem(36 + slot, item == null ? Item.get(0) : item.clone());
        }
    }

    private void refreshViews() {
        for (Map.Entry<UUID, Session> entry : new HashMap<>(sessions).entrySet()) {
            Player viewer = getServer().getPlayer(entry.getKey()).orElse(null);
            Player target = getServer().getPlayer(entry.getValue().target).orElse(null);
            if (viewer == null || !viewer.isOnline()) {
                sessions.remove(entry.getKey());
                continue;
            }
            // Старый MOT-вариант FakeInventories не имеет setCloseHandler:
            // определяем закрытие окна по его window id.
            if (viewer.getWindowId(entry.getValue().window) < 0) {
                sessions.remove(entry.getKey());
                continue;
            }
            if (target == null || !target.isOnline()) {
                closeView(entry.getKey());
                viewer.sendMessage("§eИгрок вышел. Окно просмотра закрыто.");
                continue;
            }
            copyInventory(target, entry.getValue().window);
        }
    }

    private void closeView(UUID viewerId) {
        Session session = sessions.remove(viewerId);
        if (session == null) return;
        Player viewer = getServer().getPlayer(viewerId).orElse(null);
        if (viewer != null && viewer.isOnline() && viewer.getWindowId(session.window) >= 0) {
            viewer.removeWindow(session.window);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        closeView(id);
        for (Map.Entry<UUID, Session> entry : new HashMap<>(sessions).entrySet()) {
            if (entry.getValue().target.equals(id)) {
                closeView(entry.getKey());
                Player viewer = getServer().getPlayer(entry.getKey()).orElse(null);
                if (viewer != null) viewer.sendMessage("§eИгрок вышел. Окно просмотра закрыто.");
            }
        }
    }

    @Override
    public void onDisable() {
        for (UUID id : new HashMap<>(sessions).keySet()) closeView(id);
        sessions.clear();
    }

    private static final class Session {
        private final UUID target;
        private final FakeInventory window;
        private Session(UUID target, FakeInventory window) {
            this.target = target;
            this.window = window;
        }
    }
}