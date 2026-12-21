package ru.nexora.scoreboard;

import cn.nukkit.Player;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerDeathEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.network.protocol.types.DisplaySlot;
import cn.nukkit.network.protocol.types.SortOrder;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.scoreboard.scoreboard.IScoreboard;
import cn.nukkit.scoreboard.scoreboard.Scoreboard;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.BossBarColor;
import cn.nukkit.utils.DummyBossBar;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Collections;

final class HudModule implements Listener {
    // Plain Unicode symbols: Bedrock draws them itself, no client resource pack is needed.
    // Every icon can be replaced in config.yml (section "icons").
    private static final Map<String, String> DEFAULT_ICONS = Map.ofEntries(
            Map.entry("player", "&b✦"),
            Map.entry("rank", "&e♛"),
            Map.entry("coins", "&6◆"),
            Map.entry("nexcoins", "&b❖"),
            Map.entry("kills", "&c⚔"),
            Map.entry("deaths", "&7☠"),
            Map.entry("kd", "&a✧"),
            Map.entry("combat", "&4⚡"),
            Map.entry("online", "&a●"),
            Map.entry("world", "&3⌂")
    );

    private static final List<String> DEFAULT_GRADIENT = List.of("&b", "&3", "&9", "&d", "&5");

    /** Colours of the moving title, in the order they flow through the letters (a rainbow loop). */
    private static final List<String> DEFAULT_WAVE = List.of("&c", "&6", "&e", "&a", "&b", "&9", "&d");

    private final NEXORAScoreboard plugin;
    private final Map<UUID, IScoreboard> boards = new HashMap<>();
    private final Map<UUID, DummyBossBar> combatBars = new HashMap<>();
    /** Title each player's board was created with; the board is rebuilt when the title changes. */
    private final Map<UUID, String> titles = new HashMap<>();
    /** Last rows sent to each player, so the moving title can rebuild the board without asking other plugins again. */
    private final Map<UUID, List<String>> lastLines = new HashMap<>();
    /** Animation frame of the moving title. */
    private long frame;

    HudModule(NEXORAScoreboard plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        show(player);
        if (cfg().getBoolean("notifications.join", true)) {
            plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () ->
                    plugin.getServer().broadcastTitle(
                            color(cfg().getString("notifications.join-title", "&bДобро пожаловать")),
                            color(cfg().getString("notifications.join-subtitle", "&fна сервер &bNEXORA")),
                            5, 35, 10, Collections.singletonList(player)), 10);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        if (!cfg().getBoolean("notifications.death", true)) {
            return;
        }
        Player player = event.getEntity();
        plugin.getServer().broadcastTitle(
                color(cfg().getString("notifications.death-title", "&cВы погибли")),
                color(cfg().getString("notifications.death-subtitle", "&7Не сдавайся!")),
                3, 30, 8, Collections.singletonList(player));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        hide(event.getPlayer());
    }

    void refreshAll() {
        for (Player player : plugin.getServer().getOnlinePlayers().values()) {
            show(player);
        }
    }

    void show(Player player) {
        UUID id = player.getUniqueId();
        IScoreboard board = ensureBoard(player, buildTitle());

        int combatSeconds = number(callPlugin("NEXORA_PvP", "getCombatSeconds", id), 0);
        int kills = number(callPlugin("NEXORA_PvP", "getKills", id), 0);
        int deaths = number(callPlugin("NEXORA_PvP", "getDeaths", id), 0);
        long coins = longNumber(callPlugin("NEXORA_Survival", "getBalance", id), -1L);
        String nexCoins = readNexCoins(id);
        int online = plugin.getServer().getOnlinePlayers().size();

        int ping = Math.max(0, player.getPing());

        // Top to bottom, the classic NEXORA board: one icon per row, grey label, coloured value.
        List<String> lines = new ArrayList<>();
        int maxPlayers = plugin.getServer().getMaxPlayers();
        lines.add("§r §c⚑ §7Режим: §c" + cfg().getString("mode-name", "Гриф"));
        lines.add("§r §e▲ §7Пинг: " + pingColor(ping) + ping + " §7мс");
        lines.add("§r §a● §7Онлайн: §a" + online + "§7/" + maxPlayers);
        lines.add("§r §e♛ §7Ранг: " + readRank(id));
        lines.add("§r §3⌂ §7Мир: §b" + player.getLevel().getName());
        lines.add("§r §a♣ §7Уровень: §a" + player.getExperienceLevel());
        lines.add("§r §c⚔ §7Убийств: §c" + kills + " §8│ §7☠ §f" + deaths);
        lines.add("§r §a✧ §7K/D: §a" + kdRatio(kills, deaths));
        lines.add("§r §6$ §f§lБаланс: §6§l" + (coins < 0 ? "—" : String.valueOf(coins)));
        lines.add("§r §b◆ §7NexCoin: §b" + nexCoins);
        if (combatSeconds > 0) {
            lines.add("§r §4⚡ §c§lВ БОЮ §f§l" + combatSeconds + "с");
        }
        java.util.Collections.reverse(lines);
        lastLines.put(id, lines);
        board.setLines(lines);
        updateActionBar(player, ping, combatSeconds);
        updateCombatBossBar(player, combatSeconds);
    }

    private void updateActionBar(Player player, int ping, int combatSeconds) {
        if (!cfg().getBoolean("actionbar.enabled", true)) {
            return;
        }
        String template = cfg().getString("actionbar.format",
                "&c❤ &f{health}/{max_health}  &b⌖ &f{x} {y} {z}  &e⌁ &f{ping}ms");
        String message = template
                .replace("{health}", String.valueOf(Math.max(0, Math.round(player.getHealth()))))
                .replace("{max_health}", String.valueOf(Math.max(1, Math.round(player.getMaxHealth()))))
                .replace("{x}", String.valueOf(player.getFloorX()))
                .replace("{y}", String.valueOf(player.getFloorY()))
                .replace("{z}", String.valueOf(player.getFloorZ()))
                .replace("{ping}", String.valueOf(ping))
                .replace("{world}", player.getLevel().getName())
                .replace("{level}", String.valueOf(player.getExperienceLevel()))
                .replace("{combat}", combatSeconds > 0 ? "БОЙ" : "мир")
                .replace("{combat_seconds}", String.valueOf(Math.max(0, combatSeconds)));
        plugin.getServer().broadcastActionBar(color(message), 1, 25, 2,
                Collections.singletonList(player));
    }

    /** Shows a per-player red boss bar only while the PvP plugin reports active combat. */
    private void updateCombatBossBar(Player player, int combatSeconds) {
        UUID id = player.getUniqueId();
        if (!cfg().getBoolean("combat-bossbar.enabled", true) || combatSeconds <= 0) {
            DummyBossBar old = combatBars.remove(id);
            if (old != null) {
                old.destroy();
            }
            return;
        }

        int duration = Math.max(1, cfg().getInt("combat-bossbar.duration-seconds", 15));
        float progress = Math.max(0f, Math.min(100f, combatSeconds * 100f / duration));
        String title = color(cfg().getString("combat-bossbar.format", "&c⚔ В БОЮ &f• &c{seconds}с")
                .replace("{seconds}", String.valueOf(combatSeconds)));

        DummyBossBar bar = combatBars.get(id);
        if (bar == null) {
            bar = new DummyBossBar.Builder(player)
                    .text(title)
                    .length(progress)
                    .color(BossBarColor.RED)
                    .build();
            combatBars.put(id, bar);
            bar.create();
        } else {
            bar.setText(title);
            bar.setLength(progress);
            bar.updateBossEntityPosition();
        }
    }

    /** An empty row. Every row of a board must be different, so each spacer ends in its own invisible colour code. */
    private static String spacer(int n) {
        return "§r §" + "0123456789abcdef".charAt(n & 15);
    }

    private static String kdRatio(int kills, int deaths) {
        double ratio = deaths <= 0 ? kills : kills / (double) deaths;
        return String.format(java.util.Locale.ROOT, "%.2f", ratio);
    }

    private static String pingColor(int ping) {
        return ping < 80 ? "§a" : ping < 160 ? "§e" : "§c";
    }

    private String gameModeName(int mode) {
        return switch (mode) {
            case 1 -> "Творческий";
            case 2 -> "Приключение";
            case 3 -> "Наблюдатель";
            default -> "Выживание";
        };
    }

    /**
     * Returns the player's board, creating it, or rebuilding it when the title changed. Nukkit's
     * Scoreboard has no way to rename an existing board, so a new title means a new board.
     */
    private IScoreboard ensureBoard(Player player, String title) {
        UUID id = player.getUniqueId();
        IScoreboard board = boards.get(id);
        if (board != null && title.equals(titles.get(id))) {
            return board;
        }
        if (board != null) {
            board.removeViewer(player, DisplaySlot.SIDEBAR);
        }
        String objective = "nexora_" + id.toString().replace("-", "");
        board = new Scoreboard(objective, title, "dummy", SortOrder.DESCENDING);
        boards.put(id, board);
        titles.put(id, title);
        board.addViewer(player, DisplaySlot.SIDEBAR);
        return board;
    }

    /** One step of the moving title: shifts the colours and rebuilds the boards whose title changed. */
    void animateTitles() {
        frame++;
        String title = buildTitle();
        for (Player player : plugin.getServer().getOnlinePlayers().values()) {
            UUID id = player.getUniqueId();
            List<String> lines = lastLines.get(id);
            if (lines == null || !boards.containsKey(id) || title.equals(titles.get(id))) {
                continue;
            }
            ensureBoard(player, title).setLines(lines);
        }
    }

    private Config cfg() {
        return plugin.getConfig();
    }

    /** Converts '&' colour codes from config.yml into section-sign codes. */
    private static String color(String text) {
        return text == null ? "" : text.replace('&', '§');
    }

    private String icon(String key) {
        return color(cfg().getString("icons." + key, DEFAULT_ICONS.getOrDefault(key, "&7•")));
    }

    /**
     * Scoreboard title, chosen by "title-style" in config.yml:
     * "wave" (default) - bold NEXORA whose letters change colour all the time, so a rainbow seems to
     * flow through the name; the colours rotate every "title-wave-ticks" ticks (see animateTitles);
     * "text" - the same name with a fixed colour per letter ("title-gradient").
     * Bedrock text has no hex colours, so both use the 16 standard colour codes.
     */
    private String buildTitle() {
        String mode = cfg().getString("title-mode", "rgb");
        if ("glyph".equalsIgnoreCase(mode)) {
            // NEXORA wordmark from the resource pack NEXORA_Scoreboard: U+E106 N E X O R A U+E107.
            return "§r§f\uE106\uE100\uE101\uE102\uE103\uE104\uE105\uE107";
        }
        String name = cfg().getString("title-name", "NEXORA");
        String bold = cfg().getBoolean("title-bold-letters", true) ? "§l" : "";
        StringBuilder title = new StringBuilder("§r");
        if ("rgb".equalsIgnoreCase(mode)) {
            // Plain letters whose colours run through the rainbow like an RGB strip: every step shifts all letters by one colour.
            List<String> rainbow = cfg().getStringList("rgb-colors");
            if (rainbow == null || rainbow.isEmpty()) {
                rainbow = List.of("&c", "&6", "&e", "&a", "&b", "&9", "&d");
            }
            title.append(color(cfg().getString("title-decor-left", "&b◆ ")));
            for (int i = 0; i < name.length(); i++) {
                int index = (int) ((i + frame) % rainbow.size());
                title.append(color(rainbow.get(index))).append(bold).append(name.charAt(i));
            }
            title.append("§r").append(color(cfg().getString("title-decor-right", " &d◆")));
            return title.toString();
        }
        List<String> palette = cfg().getStringList("title-colors");
        if (palette == null || palette.isEmpty()) {
            palette = List.of("&b", "&3", "&9", "&5", "&d", "&d");
        }
        int length = name.length();
        for (int i = 0; i < length; i++) {
            int index = length <= 1 ? 0 : Math.round(i * (palette.size() - 1) / (float) (length - 1));
            title.append(color(palette.get(index))).append(bold).append(name.charAt(i));
        }
        return title.toString();
    }

    private String readRank(UUID id) {
        Object staff = callPlugin("NEXORA_AdminRanks", "getPrefix", id);
        if (staff instanceof String value && !value.isBlank()) {
            return value;
        }
        Object donate = callPlugin("NEXORA_Donate", "getPrefix", id);
        if (donate instanceof String value && !value.isBlank()) {
            return value;
        }
        return "§7Игрок";
    }

    private String readNexCoins(UUID id) {
        // NEXCoins wallet is hosted by NEXORA_Donate, not a separate plugin.
        Object value = callPlugin("NEXORA_Donate", "getNexCoins", id);
        return value instanceof Number number ? formatCompact(number.longValue()) : "—";
    }

    private Object callPlugin(String pluginName, String methodName, UUID id) {
        Plugin target = plugin.getServer().getPluginManager().getPlugin(pluginName);
        if (target == null) {
            // PluginManager names can be case-sensitive; resolve the loaded plugin by its descriptor too.
            for (Plugin candidate : plugin.getServer().getPluginManager().getPlugins().values()) {
                if (candidate.getName().equalsIgnoreCase(pluginName)
                        || candidate.getClass().getSimpleName().equalsIgnoreCase(pluginName)) {
                    target = candidate;
                    break;
                }
            }
        }
        if (target == null || !target.isEnabled()) {
            return null;
        }
        try {
            Method method = target.getClass().getMethod(methodName, UUID.class);
            return method.invoke(target, id);
        } catch (ReflectiveOperationException ignored) {
            try {
                Method method = target.getClass().getMethod(methodName, String.class);
                return method.invoke(target, id.toString());
            } catch (ReflectiveOperationException ignoredAgain) {
                return null;
            }
        }
    }

    private int number(Object value, int fallback) {
        return value instanceof Number number ? number.intValue() : fallback;
    }

    private long longNumber(Object value, long fallback) {
        return value instanceof Number number ? number.longValue() : fallback;
    }

    private String formatCompact(long value) {
        if (value < 0) {
            return "—";
        }
        if (value < 1_000L) {
            return String.valueOf(value);
        }
        String[] suffixes = {"к", "м", "млрд", "трлн"};
        double compact = value;
        int suffix = -1;
        while (compact >= 1_000d && suffix < suffixes.length - 1) {
            compact /= 1_000d;
            suffix++;
        }
        java.math.BigDecimal rounded = java.math.BigDecimal.valueOf(compact)
                .setScale(compact >= 100 ? 0 : 1, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros();
        return rounded.toPlainString().replace('.', ',') + suffixes[suffix];
    }

    private void hide(Player player) {
        titles.remove(player.getUniqueId());
        DummyBossBar combatBar = combatBars.remove(player.getUniqueId());
        if (combatBar != null) {
            combatBar.destroy();
        }
        lastLines.remove(player.getUniqueId());
        IScoreboard board = boards.remove(player.getUniqueId());
        if (board != null) {
            board.removeViewer(player, DisplaySlot.SIDEBAR);
        }
    }

    void close() {
        for (Player player : plugin.getServer().getOnlinePlayers().values()) {
            hide(player);
        }
        boards.clear();
        titles.clear();
        lastLines.clear();
        combatBars.clear();
    }
}
