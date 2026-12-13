package ru.nexora.prefix;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Persistent custom prefixes, exposed to other NEXORA plugins through getPrefix(UUID). */
public final class NEXORAPrefix extends PluginBase {
    private static final Pattern COLOR = Pattern.compile("(?i)&([0-9a-fk-or])");
    private static final Pattern FORMAT = Pattern.compile("(?i)§[0-9a-fk-or]");
    private Config players;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        players = new Config(new File(getDataFolder(), "players.yml"), Config.YAML);
        getLogger().info("NEXORA_Prefix включён. Команда: /prefix");
    }

    @Override
    public void onDisable() {
        if (players != null) players.save();
    }

    private boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender.isOp()) return true;
        if (sender instanceof cn.nukkit.Player player) {
            cn.nukkit.plugin.Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
            if (donate != null && donate.isEnabled()) {
                try {
                    Object allowed = donate.getClass()
                            .getMethod("hasPermission", java.util.UUID.class, String.class)
                            .invoke(donate, player.getUniqueId(), permission);
                    if (allowed instanceof Boolean) return (Boolean) allowed;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Fall back to the native permission system.
                }
            }
        }
        return sender.hasPermission(permission);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("prefix")) return false;
        if (!hasUnifiedPermission(sender, "nexora.prefix.manage")) {
            sender.sendMessage("§cНедостаточно прав. Управлять префиксами может администрация.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            help(sender);
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("list") || action.equals("список")) {
            list(sender);
            return true;
        }
        if ((action.equals("remove") || action.equals("удалить") || action.equals("reset")) && args.length >= 2) {
            Player target = getServer().getPlayer(args[1]);
            if (target == null) {
                sender.sendMessage("§cИгрок должен быть онлайн.");
                return true;
            }
            players.remove(path(target.getUniqueId()));
            players.save();
            refresh(target);
            sender.sendMessage("§aПрефикс игрока §f" + target.getName() + " §aснят.");
            target.sendMessage("§eТвой дополнительный префикс был снят.");
            return true;
        }
        if ((action.equals("set") || action.equals("установить")) && args.length >= 3) {
            setPrefix(sender, args[1], join(args, 2));
            return true;
        }
        // Short form: /prefix <player> <prefix text>
        if (args.length >= 2) {
            setPrefix(sender, args[0], join(args, 1));
            return true;
        }
        help(sender);
        return true;
    }

    private void setPrefix(CommandSender sender, String playerName, String rawPrefix) {
        Player target = getServer().getPlayer(playerName);
        if (target == null) {
            sender.sendMessage("§cИгрок должен быть онлайн.");
            return;
        }
        String value = COLOR.matcher(rawPrefix.trim()).replaceAll("§$1");
        value = value.replace("\\n", " ").replace("\\r", " ");
        String plain = FORMAT.matcher(value).replaceAll("");
        if (plain.isBlank()) {
            sender.sendMessage("§cПрефикс не может быть пустым.");
            return;
        }
        if (plain.length() > getConfig().getInt("max-visible-length", 20)) {
            sender.sendMessage("§cПрефикс слишком длинный. Максимум: " + getConfig().getInt("max-visible-length", 20) + " символов.");
            return;
        }
        players.set(path(target.getUniqueId()) + ".prefix", value);
        players.set(path(target.getUniqueId()) + ".name", target.getName());
        players.save();
        refresh(target);
        sender.sendMessage("§aПрефикс игрока §f" + target.getName() + " §aизменён: " + value);
        target.sendMessage("§aТебе установлен префикс: " + value);
    }

    /** Returns the player's custom prefix, or an empty string when none is set. */
    public String getPrefix(UUID uuid) {
        if (uuid == null || players == null) return "";
        return players.getString("players." + uuid + ".prefix", "");
    }

    private void refresh(Player player) {
        Plugin survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null || !survival.isEnabled()) return;
        try {
            survival.getClass().getMethod("refreshRankDisplay", Player.class).invoke(survival, player);
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("Не удалось обновить отображение префикса: " + error.getMessage());
        }
    }

    private String path(UUID uuid) {
        return "players." + uuid;
    }

    private String join(String[] args, int start) {
        return String.join(" ", java.util.Arrays.copyOfRange(args, start, args.length));
    }

    private void list(CommandSender sender) {
        List<String> entries = new ArrayList<>();
        for (String key : players.getSection("players").getKeys(false)) {
            String prefix = players.getString("players." + key + ".prefix", "");
            String name = players.getString("players." + key + ".name", key);
            entries.add("§f" + name + " §8» " + prefix);
        }
        sender.sendMessage("§l§6NEXORA §8| §fПРЕФИКСЫ");
        if (entries.isEmpty()) sender.sendMessage("§7Пока нет установленных префиксов.");
        else for (String entry : entries) sender.sendMessage(entry);
    }

    private void help(CommandSender sender) {
        sender.sendMessage("§l§6NEXORA §8| §fПРЕФИКСЫ");
        sender.sendMessage("§e/prefix set <игрок> <префикс> §7— установить");
        sender.sendMessage("§e/prefix remove <игрок> §7— снять");
        sender.sendMessage("§e/prefix list §7— список");
        sender.sendMessage("§7Цвета: &a, &b, &c, &6 и другие.");
        sender.sendMessage("§7Короткая форма: /prefix <игрок> <префикс>");
    }
}
