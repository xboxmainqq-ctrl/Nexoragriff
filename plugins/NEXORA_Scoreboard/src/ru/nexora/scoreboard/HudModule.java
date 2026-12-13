package ru.nexora.scoreboard;

import cn.nukkit.Player;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.network.protocol.types.DisplaySlot;
import cn.nukkit.network.protocol.types.SortOrder;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.scoreboard.scoreboard.IScoreboard;
import cn.nukkit.scoreboard.scoreboard.Scoreboard;
import cn.nukkit.utils.Config;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
        show(event.getPlayer());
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
        String rank = readRank(id);
        int online = plugin.getServer().getOnlinePlayers().size();

        int ping = Math.max(0, player.getPing());

        // Top to bottom. Bedrock shows at most 15 rows: 15 normally, and the footer is dropped while in combat.
        // The UI resource pack hides the row numbers and the background, so the text carries the whole look.
        String bar = color(cfg().getString("tree-bar", "&8│"));
        List<String> lines = new ArrayList<>();
        lines.add(color(cfg().getString("divider", "&8▬▬▬▬▬▬▬▬▬▬▬▬▬▬")));
        lines.add("§r " + icon("player") + " §f§l" + player.getName());
        lines.add("§r " + icon("rank") + " " + rank);
        lines.add(spacer(0));
        lines.add("§r " + icon("coins") + " §7Монеты " + bar + " §6§l" + formatCompact(coins));
        lines.add("§r " + icon("nexcoins") + " §7NexCoins " + bar + " §b§l" + nexCoins);
        lines.add(spacer(1));
        lines.add("§r " + icon("kills") + " §7Убийства " + bar + " §c§l" + kills);
        lines.add("§r " + icon("deaths") + " §7Смерти " + bar + " §f§l" + deaths);
        lines.add("§r " + icon("kd") + " §7K/D " + bar + " §a§l" + kdRatio(kills, deaths));
        if (combatSeconds > 0) {
            lines.add("§r " + icon("combat") + " §c§lВ БОЮ " + bar + " §f§l" + combatSeconds + "с");
        }
        lines.add(spacer(2));
        lines.add("§r " + icon("online") + " §7Онлайн §a§l" + online + " " + bar + " §7Пинг " + pingColor(ping) + "§l" + ping);
        lines.add("§r " + icon("world") + " §b" + player.getLevel().getName() + " " + bar + " §a" + gameModeName(player.getGamemode()));
        String footer = cfg().getString("footer", "&b✦ &7Приятной игры &b✦");
        if (!footer.isBlank() && combatSeconds <= 0) {
            lines.add(spacer(3));
            lines.add("§r " + color(footer));
        }
        java.util.Collections.reverse(lines);
        lastLines.put(id, lines);
        board.setLines(lines);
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
        boolean animated = !"text".equalsIgnoreCase(cfg().getString("title-style", "wave"));
        List<String> palette = cfg().getStringList(animated ? "title-wave" : "title-gradient");
        if (palette == null || palette.isEmpty()) {
            palette = animated ? DEFAULT_WAVE : DEFAULT_GRADIENT;
        }
        String bold = cfg().getBoolean("title-bold", true) ? "§l" : "";
        String name = cfg().getString("server-name", "NEXORA");
        StringBuilder title = new StringBuilder("§r");
        title.append(color(cfg().getString("title-decor-left", "&b◆ ")));
        int length = name.length();
        for (int i = 0; i < length; i++) {
            int index;
            if (animated) {
                // The colour of a letter moves one step along the palette with every frame.
                index = (int) Math.floorMod((long) i - frame, (long) palette.size());
            } else {
                index = length <= 1 ? 0 : Math.round(i * (palette.size() - 1) / (float) (length - 1));
            }
            title.append(color(palette.get(index))).append(bold).append(name.charAt(i));
        }
        title.append("§r").append(color(cfg().getString("title-decor-right", " &d◆")));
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
    }
}
