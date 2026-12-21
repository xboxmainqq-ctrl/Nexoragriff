package ru.nexora.arena;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.block.BlockPlaceEvent;
import cn.nukkit.event.player.PlayerMoveEvent;
import cn.nukkit.event.player.PlayerCommandPreprocessEvent;
import cn.nukkit.event.player.PlayerTeleportEvent;
import cn.nukkit.level.Level;
import cn.nukkit.level.Location;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.scheduler.Task;
import cn.nukkit.utils.Config;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.lang.reflect.Field;

/**
 * NEXORA_Arena: большая круглая арена с невидимым барьером.
 * Игроки не могут ни выйти за границу, ни вылететь вверх, ни войти внутрь иначе чем через /arena join.
 */
public class ArenaPlugin extends PluginBase implements Listener {
    private static final String PREFIX = "§c⚔ NEXORA §8» ";
    private static final int STEPS_PER_TICK = 2;
    private static final String PERM_ADMIN = "nexora.arena.admin";
    private static final String PERM_BYPASS = "nexora.arena.bypass";

    private final Random random = new Random();
    private final Map<UUID, Location> previous = new HashMap<>();
    private final Map<UUID, Long> lastWarn = new HashMap<>();
    /** Игроки, которым сейчас разрешён переход границы (join/leave). */
    private final Set<UUID> crossing = new HashSet<>();

    private boolean building = false;

    private boolean active = false;
    private String world = "";
    private int cx, cy, cz;
    private int radius = ArenaGenerator.BARRIER_R;
    private int ceiling = ArenaGenerator.CEILING;
    private boolean spawnSet = false;
    private String spawnWorld = "";
    private double spawnX, spawnY, spawnZ;

    @Override
    public void onEnable() {
        loadArena();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NEXORA_Arena enabled. Arena " + (active ? "active in world " + world : "not built yet"));
    }

    // ------------------------------------------------------------- настройки

    private void loadArena() {
        Config cfg = getConfig();
        world = cfg.getString("world", "");
        cx = cfg.getInt("x", 0);
        cy = cfg.getInt("y", 0);
        cz = cfg.getInt("z", 0);
        radius = cfg.getInt("radius", ArenaGenerator.BARRIER_R);
        ceiling = cfg.getInt("ceiling", ArenaGenerator.CEILING);
        active = cfg.getBoolean("active", false) && !world.isEmpty();
        spawnSet = cfg.getBoolean("spawn-set", false);
        spawnWorld = cfg.getString("spawn-world", "");
        spawnX = cfg.getDouble("spawn-x", 0);
        spawnY = cfg.getDouble("spawn-y", 0);
        spawnZ = cfg.getDouble("spawn-z", 0);
    }

    private void saveArena() {
        Config cfg = getConfig();
        cfg.set("world", world);
        cfg.set("x", cx);
        cfg.set("y", cy);
        cfg.set("z", cz);
        cfg.set("radius", radius);
        cfg.set("ceiling", ceiling);
        cfg.set("active", active);
        cfg.set("spawn-set", spawnSet);
        cfg.set("spawn-world", spawnWorld);
        cfg.set("spawn-x", spawnX);
        cfg.set("spawn-y", spawnY);
        cfg.set("spawn-z", spawnZ);
        saveConfig();
    }

    // ----------------------------------------------------------------- команды

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("arena")) return false;
        String sub = args.length > 0 ? args[0].toLowerCase() : "info";
        switch (sub) {
            case "join":
                return join(sender);
            case "setspawn":
                return setSpawn(sender);
            case "leave":
                return leave(sender);
            case "build":
                return build(sender, args);
            case "on":
            case "off":
                return toggle(sender, sub.equals("on"));
            default:
                return info(sender);
        }
    }

    private boolean info(CommandSender s) {
        if (!active) {
            s.sendMessage(PREFIX + "§7Арена пока не построена. Админ: §f/arena build");
        } else {
            s.sendMessage(PREFIX + "§aАрена в мире §f" + world + " §7(" + cx + ", " + cy + ", " + cz + "), барьер радиусом §f"
                    + radius + "§7, потолок §f" + ceiling + " §7блоков над полем.");
            s.sendMessage(PREFIX + "§7Команды: §f/arena join§7, §f/arena leave");
        }
        return true;
    }

    private boolean toggle(CommandSender s, boolean on) {
        if (!s.hasPermission(PERM_ADMIN)) {
            s.sendMessage(PREFIX + "§cНет прав.");
            return true;
        }
        if (world.isEmpty()) {
            s.sendMessage(PREFIX + "§cСначала постройте арену: /arena build");
            return true;
        }
        active = on;
        saveArena();
        s.sendMessage(PREFIX + (on ? "§aБарьер арены включён." : "§eБарьер арены выключен."));
        return true;
    }

    private boolean setSpawn(CommandSender s) {
        if (!(s instanceof Player)) {
            s.sendMessage(PREFIX + "§cТолько в игре.");
            return true;
        }
        Player p = (Player) s;
        if (!p.hasPermission(PERM_ADMIN)) {
            p.sendMessage(PREFIX + "§cНет прав.");
            return true;
        }
        if (!active || !sameWorld(p.getLocation()) || !inside(p.getLocation())) {
            p.sendMessage(PREFIX + "§cУстановить спавн можно только внутри активной арены.");
            return true;
        }
        Location loc = p.getLocation();
        spawnWorld = loc.getLevel().getName();
        spawnX = loc.x;
        spawnY = loc.y;
        spawnZ = loc.z;
        spawnSet = true;
        saveArena();
        p.sendMessage(PREFIX + "§aТочка появления арены сохранена! §7Игроки будут попадать сюда через §f/arena join§7.");
        return true;
    }

    private boolean join(CommandSender s) {
        if (!(s instanceof Player)) {
            s.sendMessage(PREFIX + "§cТолько в игре.");
            return true;
        }
        Player p = (Player) s;
        Level level = active ? getServer().getLevelByName(world) : null;
        if (level == null) {
            p.sendMessage(PREFIX + "§cАрена недоступна.");
            return true;
        }
        if (inside(p.getLocation())) {
            p.sendMessage(PREFIX + "§eВы уже на арене.");
            return true;
        }
        // Do not allow entering while /fly or /god is active in NEXORA_Survival.
        AbilityState abilities = readAbilityState(p);
        if (abilities == null) {
            p.sendMessage(PREFIX + "§cНе удалось проверить /fly и /god. Вход временно запрещён — сообщите администрации.");
            getLogger().warning("Не удалось проверить состояние /fly и /god для " + p.getName() + "; вход на арену заблокирован.");
            return true;
        }
        if (abilities.fly || abilities.god || p.getAllowFlight()) {
            p.sendMessage(PREFIX + "§cСначала выключи §e/fly §cи §e/god§c, затем используй §f/arena join§c.");
            return true;
        }
        previous.put(p.getUniqueId(), p.getLocation().clone());
        Location destination;
        if (spawnSet && spawnWorld.equals(world)) {
            destination = new Location(spawnX, spawnY, spawnZ, p.getYaw(), p.getPitch(), level);
        } else {
            double ang = random.nextDouble() * Math.PI * 2;
            double r = 12 + random.nextDouble() * 28;
            double x = cx + 0.5 + Math.cos(ang) * r;
            double z = cz + 0.5 + Math.sin(ang) * r;
            destination = new Location(x, cy + 1, z, 0, 0, level);
        }
        teleportAllowed(p, destination);
        p.sendMessage(PREFIX + "§aВы на арене! Выйти: §f/arena leave");
        return true;
    }

    private boolean leave(CommandSender s) {
        if (!(s instanceof Player)) {
            s.sendMessage(PREFIX + "§cТолько в игре.");
            return true;
        }
        Player p = (Player) s;
        if (!active || !inside(p.getLocation())) {
            p.sendMessage(PREFIX + "§eВы не на арене.");
            return true;
        }
        Level level = getServer().getLevelByName(world);
        Location back = previous.remove(p.getUniqueId());
        if (back == null || (back.getLevel() != null && back.getLevel().getName().equals(world) && insideXZ(back.x, back.z))) {
            // запасной выход — перед восточными воротами снаружи
            back = new Location(cx + radius + 4.5, cy + 1, cz + 0.5, 0, 0, level);
        }
        teleportAllowed(p, back);
        p.sendMessage(PREFIX + "§7Вы покинули арену.");
        return true;
    }

    private static final class AbilityState {
        final boolean fly;
        final boolean god;
        AbilityState(boolean fly, boolean god) { this.fly = fly; this.god = god; }
    }

    /**
     * Read the authoritative toggles maintained by NEXORA_Survival.
     * Fail closed when Survival is missing or its state cannot be inspected.
     */
    @SuppressWarnings("unchecked")
    private AbilityState readAbilityState(Player player) {
        try {
            var survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
            if (survival == null || !survival.isEnabled()) return null;

            Field utilitiesField = survival.getClass().getDeclaredField("utilities");
            utilitiesField.setAccessible(true);
            Object utilities = utilitiesField.get(survival);
            if (utilities == null) return null;

            Field flyField = utilities.getClass().getDeclaredField("flightEnabled");
            Field godField = utilities.getClass().getDeclaredField("godEnabled");
            flyField.setAccessible(true);
            godField.setAccessible(true);

            Set<UUID> flySet = (Set<UUID>) flyField.get(utilities);
            Set<UUID> godSet = (Set<UUID>) godField.get(utilities);
            UUID id = player.getUniqueId();
            return new AbilityState(flySet.contains(id), godSet.contains(id));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            getLogger().warning("Не удалось получить состояние /fly и /god из NEXORA_Survival: " + ex.getMessage());
            return null;
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onArenaAbilityCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!inside(player.getLocation())) return;
        String message = event.getMessage();
        if (message == null) return;
        String command = message.trim().toLowerCase(java.util.Locale.ROOT);
        if (command.equals("/fly") || command.startsWith("/fly ")
                || command.equals("/god") || command.startsWith("/god ")) {
            event.setCancelled(true);
            player.sendMessage(PREFIX + "§cНа арене команды §e/fly §cи §e/god §cотключены.");
        }
    }

    /** Телепорт через границу, разрешённый плагином. Окно в секунду — чтобы первое движение после телепорта не откатилось. */
    private void teleportAllowed(Player p, Location to) {
        final UUID id = p.getUniqueId();
        crossing.add(id);
        getServer().getScheduler().scheduleDelayedTask(this, new Task() {
            @Override
            public void onRun(int currentTick) {
                crossing.remove(id);
            }
        }, 20);
        p.teleport(to);
    }

    private boolean build(CommandSender s, String[] args) {
        if (!(s instanceof Player)) {
            s.sendMessage(PREFIX + "§cТолько в игре.");
            return true;
        }
        Player p = (Player) s;
        if (!p.hasPermission(PERM_ADMIN)) {
            p.sendMessage(PREFIX + "§cНет прав.");
            return true;
        }
        if (building) {
            p.sendMessage(PREFIX + "§eАрена уже строится, подождите.");
            return true;
        }
        Level level = p.getLevel();
        final int ox = p.getFloorX();
        final int gy = p.getFloorY() - 1;
        final int oz = p.getFloorZ();
        int half = ArenaGenerator.HALF;

        if (gy < ArenaGenerator.DEPTH_NEEDED + 4 || gy + ArenaGenerator.HEIGHT_NEEDED > 250) {
            p.sendMessage(PREFIX + "§cСлишком низко или высоко (нужно " + ArenaGenerator.HEIGHT_NEEDED
                    + " блоков свободно вверх). Встаньте на землю на высоте 10–180.");
            return true;
        }
        boolean confirm = args.length > 1 && args[1].equalsIgnoreCase("confirm");
        if (!confirm) {
            p.sendMessage(PREFIX + "§eАрена займёт квадрат §f" + (half * 2 + 1) + "×" + (half * 2 + 1)
                    + " §eблоков вокруг вас: от §f" + (ox - half) + ", " + (oz - half) + " §eдо §f"
                    + (ox + half) + ", " + (oz + half) + "§e.");
            p.sendMessage(PREFIX + "§cВсё в этой области будет стёрто! Сделайте копию мира.");
            p.sendMessage(PREFIX + "§aВстаньте в центр будущей арены и введите §f/arena build confirm");
            return true;
        }

        building = true;
        // пока строим, старый барьер (если был) не должен мешать
        active = false;
        p.sendMessage(PREFIX + "§aНачинаю строительство арены... Это займёт около минуты.");

        final BlockSink sink = new LevelSink(level);
        final List<Runnable> steps = new ArenaGenerator(sink, ox, gy, oz).steps();
        final int total = steps.size();
        final int[] index = {0};
        final int[] lastPercent = {0};
        final String name = p.getName();
        final String levelName = level.getName();

        getServer().getScheduler().scheduleRepeatingTask(this, new Task() {
            @Override
            public void onRun(int currentTick) {
                try {
                    for (int i = 0; i < STEPS_PER_TICK && index[0] < total; i++) {
                        steps.get(index[0]++).run();
                    }
                } catch (Throwable t) {
                    getLogger().error("Ошибка при строительстве арены", t);
                    building = false;
                    Player pl = getServer().getPlayerExact(name);
                    if (pl != null) pl.sendMessage(PREFIX + "§cОшибка при строительстве, смотрите консоль.");
                    getHandler().cancel();
                    return;
                }
                int percent = index[0] * 100 / total;
                if (percent >= lastPercent[0] + 20 && percent < 100) {
                    lastPercent[0] = percent;
                    Player pl = getServer().getPlayerExact(name);
                    if (pl != null) pl.sendMessage(PREFIX + "§7Готово " + percent + "%");
                }
                if (index[0] >= total) {
                    finishBuild(levelName, ox, gy, oz, name);
                    getHandler().cancel();
                }
            }
        }, 1);
        return true;
    }

    private void finishBuild(String levelName, int ox, int gy, int oz, String name) {
        building = false;
        world = levelName;
        cx = ox;
        cy = gy;
        cz = oz;
        radius = ArenaGenerator.BARRIER_R;
        ceiling = ArenaGenerator.CEILING;
        active = true;
        saveArena();
        Player pl = getServer().getPlayerExact(name);
        if (pl != null) {
            pl.sendMessage(PREFIX + "§aАрена построена! Барьер включён: выйти за стены и вылететь вверх нельзя.");
            pl.sendMessage(PREFIX + "§7Игроки заходят командой §f/arena join§7, выходят §f/arena leave§7.");
            teleportAllowed(pl, new Location(ox + 0.5, gy + 4, oz + 8.5, 0, 0, pl.getLevel()));
        }
        getLogger().info("Arena built at " + levelName + " " + ox + ", " + gy + ", " + oz);
    }

    // ------------------------------------------------------------------ барьер

    private boolean sameWorld(Location l) {
        return l != null && l.getLevel() != null && l.getLevel().getName().equals(world);
    }

    private boolean insideXZ(double x, double z) {
        double dx = x - (cx + 0.5);
        double dz = z - (cz + 0.5);
        return dx * dx + dz * dz <= (double) radius * radius;
    }

    private boolean inside(Location l) {
        return active && sameWorld(l) && insideXZ(l.x, l.z);
    }

    private void warn(Player p, String text) {
        long now = System.currentTimeMillis();
        Long last = lastWarn.get(p.getUniqueId());
        if (last != null && now - last < 1500) return;
        lastWarn.put(p.getUniqueId(), now);
        p.sendTip(text);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!active) return;
        Player p = e.getPlayer();
        Location from = e.getFrom();
        Location to = e.getTo();
        if (from == null || to == null) return;
        if (!sameWorld(to) && !sameWorld(from)) return;
        if (p.hasPermission(PERM_BYPASS)) return;

        boolean fi = inside(from);
        boolean ti = inside(to);
        if (fi != ti) {
            if (crossing.contains(p.getUniqueId())) return;
            e.setCancelled();
            warn(p, fi ? "§cГраница арены: выйти нельзя (§f/arena leave§c)" : "§cВход на арену — только §f/arena join");
            return;
        }
        if (ti && to.y > cy + ceiling && to.y > from.y) {
            e.setCancelled();
            warn(p, "§cГраница арены: выше нельзя");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (!active) return;
        Player p = e.getPlayer();
        if (p.hasPermission(PERM_BYPASS)) return;
        if (crossing.contains(p.getUniqueId())) return;
        Location from = e.getFrom();
        Location to = e.getTo();
        if (from == null || to == null) return;
        if (inside(from) != inside(to)) {
            e.setCancelled();
            warn(p, inside(from) ? "§cС арены нельзя телепортироваться (§f/arena leave§c)" : "§cНа арену — только §f/arena join");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (inside(e.getBlock().getLocation()) && !p.hasPermission(PERM_BYPASS)) {
            e.setCancelled();
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (inside(e.getBlock().getLocation()) && !p.hasPermission(PERM_BYPASS)) {
            e.setCancelled();
        }
    }

    // --------------------------------------------------------------- запись

    private static final class LevelSink implements BlockSink {
        private final Level level;

        LevelSink(Level level) {
            this.level = level;
        }

        @Override
        public void set(int x, int y, int z, int id, int meta) {
            level.setBlock(new Vector3(x, y, z), Block.get(id, meta), false, false);
        }

        @Override
        public int get(int x, int y, int z) {
            return level.getBlockIdAt(x, y, z);
        }
    }
}
