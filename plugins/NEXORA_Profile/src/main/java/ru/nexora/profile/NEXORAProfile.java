package ru.nexora.profile;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerDeathEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.event.player.PlayerFormRespondedEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.scheduler.AsyncTask;
import cn.nukkit.Server;
import cn.nukkit.utils.Config;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.atomic.AtomicBoolean;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/** Persistent player statistics, profile and leaderboards for NEXORA. */
public final class NEXORAProfile extends PluginBase implements Listener {
    private static final String PROFILE_TITLE = "NEXORA | ПРОФИЛЬ";
    private static final String TOP_TITLE = "NEXORA | ТОП ИГРОКОВ";
    private final Map<UUID, Stats> stats = new ConcurrentHashMap<>();
    private final Map<UUID, Long> sessions = new ConcurrentHashMap<>();
    private Config storage;
    private File statsFile;
    private final AtomicBoolean saveInProgress = new AtomicBoolean();
    private volatile boolean shuttingDown;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        statsFile = new File(getDataFolder(), "stats.yml");
        storage = new Config(statsFile, Config.YAML);
        loadStats();
        getServer().getPluginManager().registerEvents(this, this);
        for (Player player : getServer().getOnlinePlayers().values()) beginSession(player);
        getServer().getScheduler().scheduleRepeatingTask(this, this::saveAll, 1200);
        getLogger().info("NEXORA_Profile включён: /profile и /top.");
    }

    @Override
    public void onDisable() {
        shuttingDown = true;
        for (Player player : getServer().getOnlinePlayers().values()) finishSession(player);
        saveAllSync();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        beginSession(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        finishSession(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Stats victimStats = get(victim.getUniqueId(), victim.getName());
        victimStats.deaths++;
        Player killer = findKiller(victim);
        if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
            Stats killerStats = get(killer.getUniqueId(), killer.getName());
            killerStats.kills++;
        }
    }

    @EventHandler
    public void onForm(PlayerFormRespondedEvent event) {
        if (!(event.getWindow() instanceof FormWindowSimple form) || form.getResponse() == null) return;
        if (PROFILE_TITLE.equals(form.getTitle()) && form.getResponse().getClickedButtonId() == 0) {
            openTop(event.getPlayer(), "kills");
        } else if (TOP_TITLE.equals(form.getTitle()) && form.getResponse().getClickedButtonId() == 0) {
            openProfile(event.getPlayer(), event.getPlayer().getName());
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        if (cmd.equals("top")) {
            String category = args.length == 0 ? "kills" : args[0].toLowerCase(Locale.ROOT);
            if (!Set.of("kills", "deaths", "playtime", "kd").contains(category)) {
                sender.sendMessage("§bNEXORA §8» §fИспользуй: §b/top [kills|deaths|playtime|kd]");
                return true;
            }
            if (sender instanceof Player player) openTop(player, category);
            else sendTopToConsole(sender, category);
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эту команду можно использовать только в игре.");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("top")) {
            openTop(player, args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "kills");
        } else {
            openProfile(player, args.length > 0 ? args[0] : player.getName());
        }
        return true;
    }

    private void beginSession(Player player) {
        Stats value = get(player.getUniqueId(), player.getName());
        value.name = player.getName();
        sessions.putIfAbsent(player.getUniqueId(), System.currentTimeMillis());
    }

    private void finishSession(Player player) {
        Long start = sessions.remove(player.getUniqueId());
        if (start != null) {
            long seconds = Math.max(0, (System.currentTimeMillis() - start) / 1000L);
            get(player.getUniqueId(), player.getName()).playtime += seconds;
        }
    }

    private Player findKiller(Player victim) {
        try {
            Method method = victim.getClass().getMethod("getKiller");
            Object result = method.invoke(victim);
            return result instanceof Player player ? player : null;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private Stats get(UUID uuid, String name) {
        Stats value = stats.computeIfAbsent(uuid, ignored -> new Stats());
        if (name != null && !name.isBlank()) value.name = name;
        return value;
    }

    private void loadStats() {
        Object raw = storage.getAll().get("players");
        if (!(raw instanceof Map<?, ?> players)) return;
        for (Map.Entry<?, ?> entry : players.entrySet()) {
            try {
                UUID uuid = UUID.fromString(String.valueOf(entry.getKey()));
                if (!(entry.getValue() instanceof Map<?, ?> row)) continue;
                Stats value = new Stats();
                value.name = string(row.get("name"), "Unknown");
                value.kills = number(row.get("kills"));
                value.deaths = number(row.get("deaths"));
                value.playtime = number(row.get("playtime"));
                stats.put(uuid, value);
            } catch (IllegalArgumentException ignored) {
                getLogger().warning("Пропущена некорректная запись статистики: " + entry.getKey());
            }
        }
    }

    private void saveAll() {
        updateSessionPlaytime();
        if (!saveInProgress.compareAndSet(false, true)) return;

        Map<UUID, StatsSnapshot> snapshot = new HashMap<>();
        for (Map.Entry<UUID, Stats> entry : stats.entrySet()) {
            Stats value = entry.getValue();
            snapshot.put(entry.getKey(), new StatsSnapshot(value.name, value.kills, value.deaths, value.playtime));
        }

        File tempFile = new File(getDataFolder(), "stats.yml.tmp");
        try {
            getServer().getScheduler().scheduleAsyncTask(this, new AsyncTask() {
                private volatile String failure;

                @Override
                public void onRun() {
                    try {
                        if (tempFile.exists() && !tempFile.delete()) {
                            throw new IOException("Не удалось очистить временный файл статистики");
                        }
                        Config output = new Config(tempFile, Config.YAML);
                        for (Map.Entry<UUID, StatsSnapshot> entry : snapshot.entrySet()) {
                            String path = "players." + entry.getKey() + ".";
                            StatsSnapshot value = entry.getValue();
                            output.set(path + "name", value.name());
                            output.set(path + "kills", value.kills());
                            output.set(path + "deaths", value.deaths());
                            output.set(path + "playtime", value.playtime());
                        }
                        output.save();
                    } catch (Throwable error) {
                        failure = error.toString();
                    }
                }

                @Override
                public void onCompletion(Server server) {
                    try {
                        if (failure != null) {
                            getLogger().warning("Не удалось сохранить статистику в фоне: " + failure);
                            tempFile.delete();
                            return;
                        }
                        if (shuttingDown || !isEnabled()) {
                            tempFile.delete();
                            return;
                        }
                        try {
                            Files.move(tempFile.toPath(), statsFile.toPath(),
                                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                        } catch (AtomicMoveNotSupportedException ignored) {
                            Files.move(tempFile.toPath(), statsFile.toPath(),
                                    StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (IOException error) {
                        getLogger().warning("Не удалось применить сохранённую статистику: " + error.getMessage());
                        tempFile.delete();
                    } finally {
                        saveInProgress.set(false);
                    }
                }
            });
        } catch (RuntimeException error) {
            saveInProgress.set(false);
            getLogger().warning("Не удалось запустить фоновое сохранение статистики: " + error.getMessage());
        }
    }

    private void updateSessionPlaytime() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, Long> entry : sessions.entrySet()) {
            long elapsed = Math.max(0, (now - entry.getValue()) / 1000L);
            if (elapsed > 0 && sessions.replace(entry.getKey(), entry.getValue(), now)) {
                Stats value = stats.get(entry.getKey());
                if (value != null) value.playtime += elapsed;
            }
        }
    }

    private void saveAllSync() {
        updateSessionPlaytime();
        for (Map.Entry<UUID, Stats> entry : stats.entrySet()) {
            Stats value = entry.getValue();
            String path = "players." + entry.getKey() + ".";
            storage.set(path + "name", value.name);
            storage.set(path + "kills", value.kills);
            storage.set(path + "deaths", value.deaths);
            storage.set(path + "playtime", value.playtime);
        }
        storage.save();
    }

    private void openProfile(Player viewer, String requestedName) {
        Map.Entry<UUID, Stats> found = stats.entrySet().stream()
                .filter(e -> e.getValue().name.equalsIgnoreCase(requestedName))
                .findFirst().orElse(null);
        Player online = getServer().getPlayerExact(requestedName);
        if (online != null) {
            found = Map.entry(online.getUniqueId(), get(online.getUniqueId(), online.getName()));
        }
        if (found == null) {
            viewer.sendMessage("§bNEXORA §8» §cИгрок пока не найден в статистике.");
            return;
        }
        UUID uuid = found.getKey();
        Stats value = found.getValue();
        String rank = pluginString("NEXORA_Donate", "getPrefix", uuid);
        if (rank.isBlank()) rank = "§7Игрок";
        String staff = pluginString("NEXORA_AdminRanks", "getPrefix", uuid);
        if (staff.isBlank()) staff = "§8Нет";
        String balance = pluginNumber("NEXORA_Survival", "getBalance", uuid);
        String body = "§7ПРОФИЛЬ ИГРОКА NEXORA\n\n"
                + "§fНик: §b" + value.name
                + "\n§fПривилегия: " + rank
                + "\n§fДолжность: " + staff
                + "\n§fБаланс: §e" + balance
                + "\n\n§fУбийства: §a" + value.kills
                + "\n§fСмерти: §c" + value.deaths
                + "\n§fK/D: §b" + kd(value)
                + "\n§fНаиграно: §b" + formatTime(currentPlaytime(uuid, value))
                + "\n\n§8Статистика сохраняется автоматически.";
        FormWindowSimple form = new FormWindowSimple(PROFILE_TITLE, body);
        form.addButton(new ElementButton("§bОткрыть топ игроков"));
        viewer.showFormWindow(form);
    }

    private void openTop(Player viewer, String category) {
        if (!Set.of("kills", "deaths", "playtime", "kd").contains(category)) category = "kills";
        String key = category;
        List<Map.Entry<UUID, Stats>> ranked = stats.entrySet().stream()
                .sorted((a, b) -> compare(b, a, key))
                .limit(Math.max(1, getConfig().getInt("top-size", 10)))
                .collect(Collectors.toList());
        String label = switch (key) {
            case "deaths" -> "МИНИМУМ СМЕРТЕЙ";
            case "playtime" -> "НАИГРАННОЕ ВРЕМЯ";
            case "kd" -> "РЕЙТИНГ K/D";
            default -> "ПО УБИЙСТВАМ";
        };
        StringBuilder body = new StringBuilder("§7РЕЙТИНГ NEXORA • ").append(label).append("\n\n");
        if (ranked.isEmpty()) body.append("§7Пока нет записей.");
        int place = 1;
        for (Map.Entry<UUID, Stats> entry : ranked) {
            Stats s = entry.getValue();
            String score = switch (key) {
                case "deaths" -> String.valueOf(s.deaths);
                case "playtime" -> formatTime(currentPlaytime(entry.getKey(), s));
                case "kd" -> kd(s);
                default -> String.valueOf(s.kills);
            };
            String color = place == 1 ? "§6" : place == 2 ? "§f" : place == 3 ? "§e" : "§7";
            body.append(color).append(place++).append(". §f").append(s.name)
                    .append(" §8» §b").append(score).append("\n");
        }
        body.append("\n§8Команды: /top kills, /top deaths, /top playtime, /top kd");
        FormWindowSimple form = new FormWindowSimple(TOP_TITLE, body.toString());
        form.addButton(new ElementButton("§cМой профиль"));
        viewer.showFormWindow(form);
    }

    private int compare(Map.Entry<UUID, Stats> a, Map.Entry<UUID, Stats> b, String key) {
        Stats x = a.getValue(), y = b.getValue();
        return switch (key) {
            case "deaths" -> Long.compare(x.deaths, y.deaths);
            case "playtime" -> Long.compare(x.playtime, y.playtime);
            case "kd" -> Double.compare(kdValue(x), kdValue(y));
            default -> Long.compare(x.kills, y.kills);
        };
    }

    private void sendTopToConsole(CommandSender sender, String category) {
        List<Map.Entry<UUID, Stats>> ranked = stats.entrySet().stream()
                .sorted((a, b) -> compare(b, a, category)).limit(10).toList();
        sender.sendMessage("§bNEXORA §8» §fТоп " + category + ":");
        int place = 1;
        for (Map.Entry<UUID, Stats> entry : ranked) {
            Stats s = entry.getValue();
            sender.sendMessage("§7" + place++ + ". §f" + s.name + " §8» §b" + score(s, category));
        }
    }

    private String score(Stats s, String category) {
        return switch (category) {
            case "deaths" -> String.valueOf(s.deaths);
            case "playtime" -> formatTime(s.playtime);
            case "kd" -> kd(s);
            default -> String.valueOf(s.kills);
        };
    }

    private long currentPlaytime(UUID uuid, Stats value) {
        Long start = sessions.get(uuid);
        return value.playtime + (start == null ? 0 : Math.max(0, (System.currentTimeMillis() - start) / 1000L));
    }

    private String kd(Stats value) {
        return String.format(Locale.US, "%.2f", kdValue(value));
    }

    private double kdValue(Stats value) {
        return value.deaths == 0 ? value.kills : (double) value.kills / value.deaths;
    }

    private String formatTime(long seconds) {
        long days = seconds / 86400, hours = (seconds % 86400) / 3600, minutes = (seconds % 3600) / 60;
        if (days > 0) return days + "д " + hours + "ч";
        if (hours > 0) return hours + "ч " + minutes + "м";
        return minutes + "м";
    }

    private String pluginString(String pluginName, String methodName, UUID uuid) {
        Object value = invoke(pluginName, methodName, uuid);
        return value instanceof String text ? text : "";
    }

    private String pluginNumber(String pluginName, String methodName, UUID uuid) {
        Object value = invoke(pluginName, methodName, uuid);
        return value instanceof Number number ? String.format(Locale.US, "%,d", number.longValue()) : "0";
    }

    private Object invoke(String pluginName, String methodName, UUID uuid) {
        Plugin plugin = getServer().getPluginManager().getPlugin(pluginName);
        if (plugin == null || !plugin.isEnabled()) return null;
        try {
            return plugin.getClass().getMethod(methodName, UUID.class).invoke(plugin, uuid);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    private long number(Object value) {
        return value instanceof Number n ? Math.max(0, n.longValue()) : 0;
    }

    private String string(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }

    private record StatsSnapshot(String name, long kills, long deaths, long playtime) {}

    private static final class Stats {
        private String name = "Unknown";
        private long kills;
        private long deaths;
        private long playtime;
    }
}
