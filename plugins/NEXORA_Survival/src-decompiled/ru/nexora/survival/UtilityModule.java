package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerChatEvent;
import cn.nukkit.event.player.PlayerCommandPreprocessEvent;
import cn.nukkit.event.player.PlayerDeathEvent;
import cn.nukkit.event.player.PlayerMoveEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.event.player.PlayerTeleportEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.level.Location;
import cn.nukkit.item.Item;
import cn.nukkit.item.ItemFirework;
import cn.nukkit.item.ItemElytra;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.inventory.InventoryPickupItemEvent;
import cn.nukkit.potion.Effect;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Random;
import java.lang.reflect.Method;
import cn.nukkit.math.Vector3;

/** Everyday player utilities: private messages, ignore, AFK, repair and player conveniences. */
final class UtilityModule implements Listener {
    private static final String PREFIX = NEXORASurvival.PREFIX;
    private final NEXORASurvival plugin;
    private final Store store;
    private final Map<UUID, UUID> replies = new HashMap<>();
    private final Map<UUID, Location> lastLocations = new HashMap<>();
    private final Set<UUID> afk = new HashSet<>();
    private final Set<UUID> skipBackCapture = new HashSet<>();
    private final Set<UUID> flightEnabled = new HashSet<>();
    private final Map<UUID, Long> fireworkCooldowns = new HashMap<>();
    private static final int FIREWORK_ROCKET_ID = 401;
    private final Set<UUID> godEnabled = new HashSet<>();
    private final Set<UUID> vanished = new HashSet<>();
    private final Map<UUID, Long> onlineSince = new HashMap<>();
    private final Random random = new Random();

    UtilityModule(NEXORASurvival plugin) {
        this.plugin = plugin;
        this.store = new Store(new File(plugin.getDataFolder(), "utilities.yml"));
    }

    void flush() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> entry : onlineSince.entrySet()) {
            String playPath = "playtime." + entry.getKey();
            store.cfg.set(playPath, store.cfg.getLong(playPath, 0L) + Math.max(0L, now - entry.getValue()));
            entry.setValue(now);
            store.touch();
        }
        store.flush();
    }

    @EventHandler
    public void onEnderChestCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (message == null) return;
        String trimmed = message.trim();
        if (!trimmed.startsWith("/")) return;
        String[] parts = trimmed.substring(1).split("\\s+", 2);
        if (parts.length == 0) return;
        String command = parts[0].toLowerCase(Locale.ROOT);
        if (!command.equals("ec") && !command.equals("enderchest")) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!NEXORASurvival.isAdmin(player)
                && !plugin.rankBridge().hasCommand(player.getUniqueId(), "enderchest")) {
            player.sendMessage(PREFIX + "§cЭта команда доступна начиная с привилегии §bПРЕМИУМ§c.");
            return;
        }
        enderChest(player);
    }
    boolean handle(CommandSender sender, String command, String[] args) {
        switch (command.toLowerCase(Locale.ROOT)) {
            case "msg":
            case "tell":
            case "w":
            case "whisper":
                privateMessage(sender, args);
                return true;
            case "reply":
            case "r":
                reply(sender, args);
                return true;
            case "ignore":
                ignore(sender, args);
                return true;
            case "afk":
                toggleAfk(sender);
                return true;
            case "back":
                back(sender);
                return true;
            case "heal":
                heal(sender, args);
                return true;
            case "feed":
                feed(sender, args);
                return true;
            case "rtp":
                randomTeleport(sender);
                return true;
            case "vrtp":
                teleportNearPlayer(sender);
                return true;
            case "enderchest":
            case "ec":
                enderChest(sender);
                return true;
            case "trash":
                trash(sender);
                return true;
            case "playtime":
                playtime(sender, args);
                return true;
            case "seen":
                seen(sender, args);
                return true;
            case "rules":
                rules(sender);
                return true;
            case "ping":
                ping(sender, args);
                return true;
            case "near":
                near(sender, args);
                return true;
            case "fly":
                fly(sender);
                return true;
            case "god":
                god(sender);
                return true;
            case "v":
            case "vanish":
                vanish(sender, args);
                return true;
            case "suicide":
                suicide(sender);
                return true;
            case "hat":
                hat(sender);
                return true;
            case "repair":
                repair(sender, args);
                return true;
            case "craft":
                openUtilityWindow(sender, "openWorkbench", "верстак");
                return true;
            case "anvil":
                openUtilityWindow(sender, "openAnvil", "наковальня");
                return true;
            case "top":
                teleportTop(sender);
                return true;
            case "ext":
                extinguish(sender);
                return true;
            default:
                return false;
        }
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player p) return p;
        sender.sendMessage("§cЭта команда доступна только игроку.");
        return null;
    }

    private Player find(String name) {
        if (name == null) return null;
        for (Player online : plugin.getServer().getOnlinePlayers().values()) {
            if (online.getName().equalsIgnoreCase(name)) return online;
        }
        return null;
    }

    /** Use the same central command policy as NEXORA_Donate for donor and staff ranks. */
    private boolean hasGrieferAccess(Player player) {
        return NEXORASurvival.isAdmin(player)
                || plugin.rankBridge().hasCommand(player.getUniqueId(), "god");
    }

    private void god(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        if (!hasGrieferAccess(p)) {
            p.sendMessage(PREFIX + "§cКоманда доступна с привилегии §4ГРИФЕР§c и выше.");
            return;
        }
        UUID id = p.getUniqueId();
        boolean enabled = !godEnabled.contains(id);
        if (enabled) godEnabled.add(id); else godEnabled.remove(id);
        p.sendMessage(PREFIX + (enabled ? "§aБессмертие включено." : "§eБессмертие выключено."));
    }

    @EventHandler
    public void onGodDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player p && godEnabled.contains(p.getUniqueId())) event.setCancelled(true);
    }

    private void vanish(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        if (!hasGrieferAccess(p)) {
            p.sendMessage(PREFIX + "§cКоманда доступна с привилегии §4ГРИФЕР§c и выше.");
            return;
        }

        UUID id = p.getUniqueId();
        boolean turnOff = args.length > 0 && args[0].equalsIgnoreCase("off");
        boolean enabled = vanished.contains(id);
        if (turnOff) {
            if (enabled) {
                vanished.remove(id);
                p.removeEffect(Effect.INVISIBILITY);
            }
            p.sendMessage(PREFIX + "§eНевидимость выключена.");
            return;
        }

        if (enabled) {
            vanished.remove(id);
            p.removeEffect(Effect.INVISIBILITY);
            p.sendMessage(PREFIX + "§eНевидимость выключена. Используй §f/v §eдля повторного включения.");
        } else {
            Effect invisibility = Effect.getEffect(Effect.INVISIBILITY);
            if (invisibility == null) {
                p.sendMessage(PREFIX + "§cЭффект невидимости недоступен на этом ядре.");
                return;
            }
            invisibility.setDuration(Integer.MAX_VALUE);
            invisibility.setAmplifier(0);
            invisibility.setVisible(false);
            p.addEffect(invisibility);
            vanished.add(id);
            p.sendMessage(PREFIX + "§aНевидимость включена. Выключить: §f/v off");
        }
    }

    private void fly(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        if (!NEXORASurvival.isAdmin(p)
                && !plugin.rankBridge().hasCommand(p.getUniqueId(), "fly")) {
            p.sendMessage(PREFIX + "§cПолёт доступен начиная с привилегии §6КОРОЛЬ§c.");
            return;
        }
        UUID id = p.getUniqueId();
        boolean enabled;
        if (flightEnabled.remove(id)) {
            enabled = false;
        } else {
            enabled = true;
            flightEnabled.add(id);
        }
        p.setAllowFlight(enabled);
        p.sendMessage(PREFIX + (enabled ? "§aПолёт включён." : "§eПолёт выключен."));
    }

    private void hat(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        Item held = p.getInventory().getItemInHand();
        if (held == null || held.getId() == 0 || held.getCount() <= 0) {
            p.sendMessage(PREFIX + "§cВозьми предмет в руку, чтобы надеть его на голову.");
            return;
        }
        Item helmet = p.getInventory().getHelmet();
        p.getInventory().setHelmet(held.clone());
        p.getInventory().setItemInHand(helmet == null || helmet.getId() == 0 ? Item.get(0) : helmet);
        p.getInventory().sendContents(p);
        p.sendMessage(PREFIX + "§aПредмет надет на голову.");
    }

    /** Repair the held item, or held item + worn armor with /repair all. */
    private void repair(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        boolean all = args.length > 0 && args[0].equalsIgnoreCase("all");
        if (args.length > 0 && !all) {
            p.sendMessage(PREFIX + "§e/repair §7— предмет в руке; §e/repair all §7— предмет и броня.");
            return;
        }
        int repaired = 0;
        Item held = p.getInventory().getItemInHand();
        if (repairItem(held)) {
            p.getInventory().setItemInHand(held);
            repaired++;
        }
        if (all) {
            Item[] armor = {
                p.getInventory().getHelmet(),
                p.getInventory().getChestplate(),
                p.getInventory().getLeggings(),
                p.getInventory().getBoots()
            };
            for (int i = 0; i < armor.length; i++) {
                if (repairItem(armor[i])) {
                    switch (i) {
                        case 0 -> p.getInventory().setHelmet(armor[i]);
                        case 1 -> p.getInventory().setChestplate(armor[i]);
                        case 2 -> p.getInventory().setLeggings(armor[i]);
                        case 3 -> p.getInventory().setBoots(armor[i]);
                    }
                    repaired++;
                }
            }
        }
        p.getInventory().sendContents(p);
        p.getInventory().sendArmorContents(p);
        p.sendMessage(PREFIX + (repaired == 0
            ? "§7Нет повреждённых предметов для починки."
            : "§aПочинено предметов: §e" + repaired + "§a."));
    }

    private boolean repairItem(Item item) {
        if (item == null || item.getId() == 0 || item.getCount() <= 0) return false;
        try {
            Method getDamage = item.getClass().getMethod("getDamage");
            Object damage = getDamage.invoke(item);
            if (!(damage instanceof Number number) || number.intValue() <= 0) return false;
            Method setter;
            try {
                setter = item.getClass().getMethod("setDamage", int.class);
                setter.invoke(item, 0);
            } catch (NoSuchMethodException ignored) {
                setter = item.getClass().getMethod("setDamage", Integer.class);
                setter.invoke(item, Integer.valueOf(0));
            }
            return true;
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Не удалось починить предмет: " + ex.getMessage());
            return false;
        }
    }

    /** Open the server-provided utility inventory without depending on one API signature. */
    private void openUtilityWindow(CommandSender sender, String methodName, String displayName) {
        Player p = player(sender);
        if (p == null) return;
        try {
            Method method;
            try {
                method = p.getClass().getMethod(methodName, Vector3.class, boolean.class);
                method.invoke(p, p.getPosition(), true);
            } catch (NoSuchMethodException ignored) {
                method = p.getClass().getMethod(methodName, Vector3.class);
                method.invoke(p, p.getPosition());
            }
        } catch (ReflectiveOperationException ex) {
            p.sendMessage(PREFIX + "§cНа этом ядре не удалось открыть " + displayName + ".");
            plugin.getLogger().warning("API " + methodName + " недоступен: " + ex.getMessage());
        }
    }

    private void teleportTop(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        int x = (int) Math.floor(p.getX());
        int z = (int) Math.floor(p.getZ());
        var level = p.getLevel();
        int y = level.getHighestBlockAt(x, z);
        if (y < 1 || y >= 250) {
            p.sendMessage(PREFIX + "§cНе удалось найти безопасную точку над тобой.");
            return;
        }
        int ground = level.getBlockIdAt(x, y, z);
        int feet = level.getBlockIdAt(x, y + 1, z);
        int head = level.getBlockIdAt(x, y + 2, z);
        if (feet != 0 || head != 0 || ground == 8 || ground == 9 || ground == 10 || ground == 11) {
            p.sendMessage(PREFIX + "§cНад этим местом нет безопасной площадки.");
            return;
        }
        if (p.teleport(new Location(x + 0.5, y + 1.0, z + 0.5, p.getYaw(), p.getPitch(), level))) {
            p.sendMessage(PREFIX + "§aТы поднят на верхнюю безопасную точку.");
        } else {
            p.sendMessage(PREFIX + "§cНе удалось телепортироваться.");
        }
    }

    private void extinguish(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        try {
            Method method = p.getClass().getMethod("extinguish");
            method.invoke(p);
        } catch (ReflectiveOperationException ignored) {
            try {
                Method method = p.getClass().getMethod("setOnFire", int.class);
                method.invoke(p, 0);
            } catch (ReflectiveOperationException ex) {
                p.sendMessage(PREFIX + "§cНе удалось потушить персонажа на этом ядре.");
                return;
            }
        }
        p.sendMessage(PREFIX + "§aТы потушен.");
    }

    private void suicide(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        NEXORASurvival.choose(p, "§l§0NEXORA · ПОДТВЕРЖДЕНИЕ",
                "§cТы действительно хочешь совершить самоубийство?\n§7Предметы могут выпасть после смерти.",
                java.util.List.of("§cДа, умереть", "§8Отмена"), index -> {
                    if (index == 0 && p.isOnline()) {
                        p.sendMessage(PREFIX + "§eТы решил возродиться.");
                        p.setHealth(0f);
                    }
                });
    }


    /** Teleports to a safe surface 8-16 blocks from the nearest other player in the same world. */
    private void teleportNearPlayer(CommandSender sender) {
        Player player = player(sender);
        if (player == null) return;

        Player nearest = null;
        double nearestDistanceSquared = Double.MAX_VALUE;
        for (Player online : plugin.getServer().getOnlinePlayers().values()) {
            if (online == player || !online.isOnline() || online.getLevel() != player.getLevel()) continue;
            double dx = online.getX() - player.getX();
            double dy = online.getY() - player.getY();
            double dz = online.getZ() - player.getZ();
            double distanceSquared = dx * dx + dy * dy + dz * dz;
            if (distanceSquared < nearestDistanceSquared) {
                nearestDistanceSquared = distanceSquared;
                nearest = online;
            }
        }
        if (nearest == null) {
            player.sendMessage(PREFIX + "§cВ твоём мире нет других игроков для телепортации.");
            return;
        }

        int minDistance = Math.max(4, Math.min(64, plugin.getConfig().getInt("utilities.vrtp-min-distance", 8)));
        int maxDistance = Math.max(minDistance, Math.min(96, plugin.getConfig().getInt("utilities.vrtp-max-distance", 16)));
        cn.nukkit.level.Level level = nearest.getLevel();

        for (int attempt = 0; attempt < 120; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = minDistance + random.nextDouble() * (maxDistance - minDistance);
            int x = (int) Math.floor(nearest.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(nearest.getZ() + Math.sin(angle) * distance);
            int y = level.getHighestBlockAt(x, z);
            if (!isSafeVrtpSpot(level, x, y, z)) continue;

            Location destination = new Location(x + 0.5, y + 1.0, z + 0.5,
                    player.getYaw(), player.getPitch(), level);
            if (player.teleport(destination)) {
                player.sendMessage(PREFIX + "§aТы телепортирован рядом с игроком §f" + nearest.getName()
                        + " §7на безопасное место.");
                return;
            }
        }
        player.sendMessage(PREFIX + "§cНе удалось найти безопасное место рядом с игроком. Попробуй позже.");
    }

    /** Requires a solid safe floor and two completely empty blocks for the player's body. */
    private boolean isSafeVrtpSpot(cn.nukkit.level.Level level, int x, int y, int z) {
        if (y < 1 || y > 250) return false;
        int groundId = level.getBlockIdAt(x, y, z);
        int feetId = level.getBlockIdAt(x, y + 1, z);
        int headId = level.getBlockIdAt(x, y + 2, z);
        if (feetId != 0 || headId != 0) return false;

        // Never place a player on fluids, fire, cactus, portals or other known unsafe blocks.
        if (groundId == 0 || groundId == 8 || groundId == 9 || groundId == 10 || groundId == 11
                || groundId == 51 || groundId == 81 || groundId == 90 || groundId == 119
                || groundId == 213) return false;
        try {
            return level.getBlock(x, y, z).isSolid();
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private void randomTeleport(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        int radius = Math.max(100, Math.min(10000, plugin.getConfig().getInt("utilities.rtp-radius", 2500)));
        int minRadius = Math.max(0, Math.min(radius - 1, plugin.getConfig().getInt("utilities.rtp-min-radius", 250)));
        var level = p.getLevel();
        for (int attempt = 0; attempt < 40; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int distance = minRadius + random.nextInt(Math.max(1, radius - minRadius + 1));
            int x = (int) Math.floor(p.getX() + Math.cos(angle) * distance);
            int z = (int) Math.floor(p.getZ() + Math.sin(angle) * distance);
            int y = level.getHighestBlockAt(x, z);
            if (y < 1 || y > 250) continue;
            int ground = level.getBlockIdAt(x, y, z);
            int feet = level.getBlockIdAt(x, y + 1, z);
            int head = level.getBlockIdAt(x, y + 2, z);
            if (feet != 0 || head != 0 || ground == 8 || ground == 9 || ground == 10 || ground == 11
                    || ground == 51 || ground == 81 || ground == 213) continue;
            Location destination = new Location(x + 0.5, y + 1.0, z + 0.5, p.getYaw(), p.getPitch(), level);
            if (p.teleport(destination)) {
                p.sendMessage(PREFIX + "§aТы телепортирован в случайное безопасное место.");
                return;
            }
        }
        p.sendMessage(PREFIX + "§cНе удалось найти безопасное место. Попробуй ещё раз.");
    }


    /** Where the temporary ender chest of a player stands (the client needs a real chest block to open the window). */
    private final Map<UUID, int[]> enderSpots = new HashMap<>();

    /** Puts a real ender chest block into free air above the player, opens the player's ender chest on it and removes it on close. */
    private void enderChest(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        try {
            cn.nukkit.inventory.Inventory inventory = p.getEnderChestInventory();
            if (p.getWindowId(inventory) > 0) {
                p.removeWindow(inventory);
            }
            removeEnderSpot(p.getUniqueId(), p.getLevel());
            cn.nukkit.level.Level level = p.getLevel();
            int x = p.getFloorX();
            int z = p.getFloorZ();
            Vector3 spot = null;
            for (int up = 3; up <= 7 && spot == null; up++) {
                int y = p.getFloorY() + up;
                if (y > 250) break;
                Vector3 candidate = new Vector3(x, y, z);
                if (level.getBlock(candidate).getId() == cn.nukkit.block.BlockID.AIR) spot = candidate;
            }
            for (int down = 2; down <= 4 && spot == null; down++) {
                int y = p.getFloorY() - down;
                if (y < -60) break;
                Vector3 candidate = new Vector3(x, y, z);
                if (level.getBlock(candidate).getId() == cn.nukkit.block.BlockID.AIR) spot = candidate;
            }
            if (spot == null) {
                p.sendMessage(PREFIX + "§cЗдесь нет места для сундука Края. Отойди на открытое место.");
                return;
            }
            level.setBlock(spot, new cn.nukkit.block.BlockEnderChest(), true, false);
            enderSpots.put(p.getUniqueId(), new int[]{spot.getFloorX(), spot.getFloorY(), spot.getFloorZ()});
            Vector3 where = spot;
            // let the client receive the block and close the chat screen before the window opens on it
            plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
                if (!p.isOnline()) {
                    removeEnderSpot(p.getUniqueId(), level);
                    return;
                }
                if (level.getBlock(where) instanceof cn.nukkit.block.BlockEnderChest chest) {
                    p.setViewingEnderChest(chest);
                }
                p.addWindow(inventory);
            }, 12);
        } catch (RuntimeException error) {
            plugin.getLogger().warning("/ec не открылся у " + p.getName() + ": " + error);
            p.sendMessage(PREFIX + "§cНе удалось открыть сундук Края, попробуй ещё раз.");
        }
    }

    private void removeEnderSpot(UUID id, cn.nukkit.level.Level level) {
        int[] spot = enderSpots.remove(id);
        if (spot == null || level == null) return;
        Vector3 where = new Vector3(spot[0], spot[1], spot[2]);
        if (level.getBlock(where).getId() == cn.nukkit.block.BlockID.ENDER_CHEST) {
            level.setBlock(where, cn.nukkit.block.Block.get(cn.nukkit.block.BlockID.AIR), true, false);
        }
    }

    /** Takes the temporary block away when the window closes. */
    @EventHandler
    public void onEnderClosed(cn.nukkit.event.inventory.InventoryCloseEvent event) {
        Player p = event.getPlayer();
        if (!(event.getInventory() instanceof cn.nukkit.inventory.PlayerEnderChestInventory)) return;
        cn.nukkit.level.Level level = p.getLevel();
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> removeEnderSpot(p.getUniqueId(), level), 3);
    }

    private void trash(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        Item held = p.getInventory().getItemInHand();
        if (held == null || held.getId() == 0 || held.getCount() <= 0) {
            p.sendMessage(PREFIX + "§cВозьми предмет в руку, чтобы выбросить его в мусор.");
            return;
        }
        String itemName = held.hasCustomName() ? held.getCustomName() : held.getName();
        int count = held.getCount();
        NEXORASurvival.choose(p, "§l§0NEXORA · МУСОР", "§7Удалить безвозвратно предмет из руки?\n\n§f" + itemName + " §7× §e" + count
                + "\n\n§cЭто действие нельзя отменить.", java.util.List.of("§cУдалить предмет", "§8Отмена"), index -> {
            if (index == 0) {
                p.getInventory().setItemInHand(Item.get(0));
                p.sendMessage(PREFIX + "§aПредмет удалён.");
            }
        });
    }

    private void playtime(CommandSender sender, String[] args) {
        Player target;
        if (args.length == 0) {
            target = player(sender);
            if (target == null) return;
        } else {
            target = find(args[0]);
            if (target == null) {
                sender.sendMessage(PREFIX + "§cИгрок должен быть в сети, чтобы показать его время.");
                return;
            }
        }
        long total = store.cfg.getLong("playtime." + target.getUniqueId(), 0L);
        Long started = onlineSince.get(target.getUniqueId());
        if (started != null) total += Math.max(0L, System.currentTimeMillis() - started);
        sender.sendMessage(PREFIX + "§7Время в игре §f" + target.getName() + "§7: §e" + formatDuration(total));
    }

    private void seen(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(PREFIX + "§e/seen <игрок>");
            return;
        }
        Player online = find(args[0]);
        if (online != null) {
            sender.sendMessage(PREFIX + "§aИгрок §f" + online.getName() + " §aсейчас на сервере.");
            return;
        }
        String wanted = args[0].toLowerCase(Locale.ROOT);
        long timestamp = store.cfg.getLong("seen." + wanted, 0L);
        if (timestamp <= 0L) {
            sender.sendMessage(PREFIX + "§cНет данных о выходе игрока §f" + args[0] + "§c.");
            return;
        }
        sender.sendMessage(PREFIX + "§7Игрок §f" + args[0] + " §7последний раз был на сервере: §e" + new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm").format(new java.util.Date(timestamp)));
    }

    private void ping(CommandSender sender, String[] args) {
        Player target;
        if (args.length == 0) {
            target = player(sender);
            if (target == null) return;
        } else {
            target = find(args[0]);
            if (target == null) {
                sender.sendMessage(PREFIX + "§cИгрок не найден или не в сети.");
                return;
            }
        }
        int ping = Math.max(0, target.getPing());
        String color = ping < 100 ? "§a" : ping < 200 ? "§e" : "§c";
        sender.sendMessage(PREFIX + "§7Задержка §f" + target.getName() + "§7: " + color + ping + " ms");
    }

    private void near(CommandSender sender, String[] args) {
        Player p = player(sender);
        if (p == null) return;
        int radius = 100;
        if (args.length > 0) {
            try {
                radius = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                p.sendMessage(PREFIX + "§e/near [радиус 1-256]");
                return;
            }
        }
        radius = Math.max(1, Math.min(256, radius));
        java.util.List<String> nearby = new java.util.ArrayList<>();
        for (Player other : plugin.getServer().getOnlinePlayers().values()) {
            if (other.getUniqueId().equals(p.getUniqueId()) || other.getLevel() != p.getLevel()) continue;
            double dx = other.getX() - p.getX();
            double dy = other.getY() - p.getY();
            double dz = other.getZ() - p.getZ();
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance <= radius) {
                nearby.add("§f" + other.getName() + " §7— §e" + Math.round(distance) + " м");
            }
        }
        p.sendMessage("§6§l✦ ИГРОКИ РЯДОМ");
        if (nearby.isEmpty()) {
            p.sendMessage("§7В радиусе §e" + radius + " §7блоков никого нет.");
            return;
        }
        for (String line : nearby) p.sendMessage(line);
    }

    private void rules(CommandSender sender) {
        java.util.List<String> lines = plugin.getConfig().getStringList("utilities.rules");
        sender.sendMessage("§6§l✦ ПРАВИЛА NEXORA");
        if (lines.isEmpty()) {
            sender.sendMessage("§7Правила пока не настроены администрацией.");
            return;
        }
        for (int i = 0; i < lines.size(); i++) {
            sender.sendMessage("§e" + (i + 1) + ". §f" + lines.get(i));
        }
    }

    private String formatDuration(long millis) {
        long seconds = millis / 1000L;
        long days = seconds / 86400L;
        long hours = (seconds % 86400L) / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        return (days > 0 ? days + "д " : "") + hours + "ч " + minutes + "м";
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        onlineSince.put(player.getUniqueId(), System.currentTimeMillis());
        loadBack(player);
        // Keep a name -> UUID index so /ignore also works when the target is offline.
        store.cfg.set("known." + player.getName().toLowerCase(Locale.ROOT), player.getUniqueId().toString());
        store.touch();
        store.flush();
    }

    private void privateMessage(CommandSender sender, String[] args) {
        Player from = player(sender);
        if (from == null) return;
        if (args.length < 2) {
            from.sendMessage(PREFIX + "§e/msg <игрок> <сообщение>");
            return;
        }
        Player target = find(args[0]);
        if (target == null || !target.isOnline()) {
            from.sendMessage(PREFIX + "§cИгрок не найден или не в сети.");
            return;
        }
        if (target.getUniqueId().equals(from.getUniqueId())) {
            from.sendMessage(PREFIX + "§cНельзя отправить сообщение самому себе.");
            return;
        }
        if (isIgnoring(target, from.getUniqueId())) {
            from.sendMessage(PREFIX + "§cЭтот игрок отключил личные сообщения от тебя.");
            return;
        }
        String message = NEXORASurvival.clean(String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
        if (message.isEmpty()) return;
        from.sendMessage("§8[§dЯ §7→ §f" + target.getName() + "§8] §f" + message);
        target.sendMessage("§8[§f" + from.getName() + " §7→ §dТебе§8] §f" + message);
        replies.put(from.getUniqueId(), target.getUniqueId());
        replies.put(target.getUniqueId(), from.getUniqueId());
        resetAfk(from);
        resetAfk(target);
    }

    private void reply(CommandSender sender, String[] args) {
        Player from = player(sender);
        if (from == null) return;
        UUID targetId = replies.get(from.getUniqueId());
        if (targetId == null) {
            from.sendMessage(PREFIX + "§cНекому отвечать. Используй §e/msg <игрок> <сообщение>§c.");
            return;
        }
        Player target = null;
        for (Player online : plugin.getServer().getOnlinePlayers().values()) {
            if (online.getUniqueId().equals(targetId)) {
                target = online;
                break;
            }
        }
        if (target == null || !target.isOnline()) {
            from.sendMessage(PREFIX + "§cИгрок уже вышел с сервера.");
            replies.remove(from.getUniqueId());
            return;
        }
        if (args.length == 0) {
            from.sendMessage(PREFIX + "§e/r <сообщение>");
            return;
        }
        if (isIgnoring(target, from.getUniqueId())) {
            from.sendMessage(PREFIX + "§cЭтот игрок отключил личные сообщения от тебя.");
            return;
        }
        String message = NEXORASurvival.clean(String.join(" ", args));
        if (message.isEmpty()) return;
        from.sendMessage("§8[§dЯ §7→ §f" + target.getName() + "§8] §f" + message);
        target.sendMessage("§8[§f" + from.getName() + " §7→ §dТебе§8] §f" + message);
        replies.put(from.getUniqueId(), target.getUniqueId());
        replies.put(target.getUniqueId(), from.getUniqueId());
        resetAfk(from);
        resetAfk(target);
    }

    private void ignore(CommandSender sender, String[] args) {
        Player from = player(sender);
        if (from == null) return;
        if (args.length == 0) {
            from.sendMessage(PREFIX + "§e/ignore <игрок> §7| §e/ignore list §7| §e/ignore clear");
            return;
        }
        if (args[0].equalsIgnoreCase("list")) {
            Object knownObject = store.cfg.get("known");
            int shown = 0;
            if (knownObject instanceof Map<?, ?> known) {
                for (Map.Entry<?, ?> entry : known.entrySet()) {
                    String name = String.valueOf(entry.getKey());
                    try {
                        UUID id = UUID.fromString(String.valueOf(entry.getValue()));
                        if (store.cfg.getBoolean("ignored." + from.getUniqueId() + "." + id, false)) {
                            from.sendMessage("§8- §f" + name);
                            shown++;
                        }
                    } catch (IllegalArgumentException ignored) {
                        // Ignore malformed legacy entries.
                    }
                }
            }
            from.sendMessage(PREFIX + (shown == 0 ? "§7Список игнорирования пуст." : "§7Игнорируемых игроков: §e" + shown));
            return;
        }
        if (args[0].equalsIgnoreCase("clear")) {
            Object knownObject = store.cfg.get("known");
            int cleared = 0;
            if (knownObject instanceof Map<?, ?> known) {
                for (Object value : known.values()) {
                    try {
                        UUID id = UUID.fromString(String.valueOf(value));
                        String path = "ignored." + from.getUniqueId() + "." + id;
                        if (store.cfg.getBoolean(path, false)) {
                            store.cfg.set(path, false);
                            cleared++;
                        }
                    } catch (IllegalArgumentException ignored) {
                        // Ignore malformed legacy entries.
                    }
                }
            }
            if (cleared > 0) {
                store.touch();
                store.flush();
            }
            from.sendMessage(PREFIX + "§aСписок очищен. Снято игнорирование: §e" + cleared);
            return;
        }
        String targetName = args[0];
        Player target = find(targetName);
        UUID targetId = target == null ? null : target.getUniqueId();
        if (targetId == null) {
            String knownId = store.cfg.getString("known." + targetName.toLowerCase(Locale.ROOT), "");
            if (!knownId.isEmpty()) {
                try {
                    targetId = UUID.fromString(knownId);
                } catch (IllegalArgumentException ignored) {
                    targetId = null;
                }
            }
        }
        if (targetId == null) {
            from.sendMessage(PREFIX + "§cИгрок не найден. Он должен хотя бы один раз зайти на сервер.");
            return;
        }
        if (targetId.equals(from.getUniqueId())) {
            from.sendMessage(PREFIX + "§cНельзя игнорировать самого себя.");
            return;
        }
        String path = "ignored." + from.getUniqueId() + "." + targetId;
        boolean nowIgnored = !store.cfg.getBoolean(path, false);
        store.cfg.set(path, nowIgnored);
        store.touch();
        store.flush();
        from.sendMessage(PREFIX + (nowIgnored
                ? "§aЛичные сообщения игрока §f" + targetName + " §aтеперь скрыты, даже когда он не в сети."
                : "§aИгрок §f" + targetName + " §aбольше не игнорируется."));
    }

    private boolean isIgnoring(Player target, UUID sender) {
        return store.cfg.getBoolean("ignored." + target.getUniqueId() + "." + sender, false);
    }

    private void toggleAfk(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        UUID id = p.getUniqueId();
        if (afk.remove(id)) {
            p.sendMessage(PREFIX + "§aТы больше не AFK.");
            plugin.getServer().broadcastMessage("§8[§aAFK§8] §f" + p.getName() + " §7вернулся.");
        } else {
            afk.add(id);
            p.sendMessage(PREFIX + "§eТы отмечен как AFK.");
            plugin.getServer().broadcastMessage("§8[§eAFK§8] §f" + p.getName() + " §7сейчас отошёл.");
        }
    }

    private void resetAfk(Player p) {
        if (afk.remove(p.getUniqueId())) {
            plugin.getServer().broadcastMessage("§8[§aAFK§8] §f" + p.getName() + " §7вернулся.");
        }
    }

    private void back(CommandSender sender) {
        Player p = player(sender);
        if (p == null) return;
        UUID id = p.getUniqueId();
        Location destination = lastLocations.get(id);
        if (destination == null || destination.getLevel() == null) {
            p.sendMessage(PREFIX + "§cНет сохранённой точки возврата.");
            return;
        }
        skipBackCapture.add(id);
        if (!p.teleport(destination)) {
            skipBackCapture.remove(id);
            p.sendMessage(PREFIX + "§cНе удалось вернуться в прошлую точку.");
            return;
        }
        lastLocations.remove(id);
        clearBack(id);
        p.sendMessage(PREFIX + "§aТы вернулся в предыдущую точку.");
    }

    private void heal(CommandSender sender, String[] args) {
        Player target;
        if (args.length == 0) {
            target = player(sender);
        } else {
            if (!NEXORASurvival.isAdmin(sender)) {
                sender.sendMessage(PREFIX + "§cНужно право администратора, чтобы лечить других игроков.");
                return;
            }
            target = find(args[0]);
            if (target == null) {
                sender.sendMessage(PREFIX + "§cИгрок не найден.");
                return;
            }
        }
        if (target == null) return;
        target.setHealth(target.getMaxHealth());
        target.sendMessage(PREFIX + "§aЗдоровье восстановлено.");
        if (!target.equals(sender)) sender.sendMessage(PREFIX + "§aТы восстановил здоровье игроку §f" + target.getName() + "§a.");
    }

    private void feed(CommandSender sender, String[] args) {
        Player target;
        if (args.length == 0) {
            target = player(sender);
        } else {
            if (!NEXORASurvival.isAdmin(sender)) {
                sender.sendMessage(PREFIX + "§cНужно право администратора, чтобы кормить других игроков.");
                return;
            }
            target = find(args[0]);
            if (target == null) {
                sender.sendMessage(PREFIX + "§cИгрок не найден.");
                return;
            }
        }
        if (target == null) return;
        target.getFoodData().setLevel(20, 20);
        target.sendMessage(PREFIX + "§aГолод восстановлен.");
        if (!target.equals(sender)) sender.sendMessage(PREFIX + "§aТы восстановил сытость игроку §f" + target.getName() + "§a.");
    }

    private Location copy(Location location) {
        return new Location(location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch(), location.getLevel());
    }

    private void saveBack(UUID id, Location location) {
        if (location == null || location.getLevel() == null) return;
        String path = "back." + id;
        store.cfg.set(path + ".world", location.getLevel().getName());
        store.cfg.set(path + ".x", location.getX());
        store.cfg.set(path + ".y", location.getY());
        store.cfg.set(path + ".z", location.getZ());
        store.cfg.set(path + ".yaw", location.getYaw());
        store.cfg.set(path + ".pitch", location.getPitch());
        store.touch();
    }

    private void loadBack(Player player) {
        String path = "back." + player.getUniqueId();
        String world = store.cfg.getString(path + ".world", "");
        if (world.isEmpty()) return;
        var level = plugin.getServer().getLevelByName(world);
        if (level == null) return;
        Location location = new Location(
                store.cfg.getDouble(path + ".x"),
                store.cfg.getDouble(path + ".y"),
                store.cfg.getDouble(path + ".z"),
                (float) store.cfg.getDouble(path + ".yaw"),
                (float) store.cfg.getDouble(path + ".pitch"),
                level);
        lastLocations.put(player.getUniqueId(), location);
    }

    private void clearBack(UUID id) {
        String path = "back." + id;
        store.cfg.set(path + ".world", "");
        store.touch();
        store.flush();
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        if (skipBackCapture.remove(id)) return;
        if (event.getFrom() != null && event.getFrom().getLevel() != null) {
            Location previous = copy(event.getFrom());
            lastLocations.put(id, previous);
            saveBack(id, previous);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player p = event.getEntity();
        Location death = new Location(p.getX(), p.getY(), p.getZ(),
                p.getYaw(), p.getPitch(), p.getLevel());
        lastLocations.put(p.getUniqueId(), death);
        saveBack(p.getUniqueId(), death);
    }

    /** Players with /fly enabled are protected from every damage source and cannot pick up drops. */
    @EventHandler
    public void onFlyDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player
                && flightEnabled.contains(player.getUniqueId())) {
            event.setCancelled();
        }
    }

    /** Nukkit-MOT fires this event immediately before a dropped item enters the player's inventory. */
    @EventHandler
    public void onFlyPickup(InventoryPickupItemEvent event) {
        if (event.getInventory() instanceof cn.nukkit.inventory.PlayerInventory inventory) {
            Player player = inventory.getHolder() instanceof Player holder ? holder : null;
            if (player != null && flightEnabled.contains(player.getUniqueId())) {
                event.setCancelled();
                player.sendTip("§cВо время режима /fly нельзя подбирать предметы.");
            }
        }
    }

    /**
     * Enforce the elytra rocket cooldown before ItemFirework.onClickAir runs.
     * PvP uses HIGHEST priority; MONITOR lets us see its cancellation first,
     * so combat-blocked rockets do not consume the separate elytra cooldown.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onElytraFireworkUse(PlayerInteractEvent event) {
        if (event.isCancelled()) return;
        if (event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_AIR) return;

        Item held = event.getItem();
        if (!(held instanceof ItemFirework)
                && (held == null || held.getId() != FIREWORK_ROCKET_ID)) {
            return;
        }

        Player player = event.getPlayer();
        if (!player.isGliding() || !(player.getInventory().getChestplate() instanceof ItemElytra)) {
            return;
        }

        UUID id = player.getUniqueId();
        long now = System.currentTimeMillis();
        fireworkCooldowns.entrySet().removeIf(entry -> entry.getValue() <= now);
        long until = fireworkCooldowns.getOrDefault(id, 0L);
        if (until > now) {
            long seconds = (until - now + 999L) / 1000L;
            event.setCancelled(true);
            player.sendTip("§cФейерверк перезаряжается: §e" + seconds + "с");
            return;
        }

        int cooldownSeconds = Math.max(0,
                plugin.getConfig().getInt("elytra.firework-cooldown-seconds", 10));
        if (cooldownSeconds > 0) {
            fireworkCooldowns.put(id, now + cooldownSeconds * 1000L);
            player.sendTip("§aУскорение элитр активировано §8• §7КД фейерверка §e" + cooldownSeconds + "с");
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.getFrom().getFloorX() != event.getTo().getFloorX()
                || event.getFrom().getFloorY() != event.getTo().getFloorY()
                || event.getFrom().getFloorZ() != event.getTo().getFloorZ()) {
            resetAfk(event.getPlayer());
        }
    }

    @EventHandler
    public void onChat(PlayerChatEvent event) {
        resetAfk(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Long started = onlineSince.remove(id);
        if (started != null) {
            String playPath = "playtime." + id;
            store.cfg.set(playPath, store.cfg.getLong(playPath, 0L) + Math.max(0L, System.currentTimeMillis() - started));
            store.touch();
        }
        store.cfg.set("seen." + event.getPlayer().getName().toLowerCase(Locale.ROOT), System.currentTimeMillis());
        store.touch();
        store.flush();
        afk.remove(id);
        replies.remove(id);
        skipBackCapture.remove(id);
        flightEnabled.remove(id);
        godEnabled.remove(id);
        vanished.remove(id);
    }
}
