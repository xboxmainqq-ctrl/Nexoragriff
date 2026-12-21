/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.player.PlayerChatEvent
 *  cn.nukkit.event.player.PlayerJoinEvent
 *  cn.nukkit.plugin.Plugin
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerChatEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.plugin.Plugin;
import java.io.File;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ru.nexora.survival.NEXORASurvival;
import ru.nexora.survival.Store;

final class ModerationModule
implements Listener {
    private final NEXORASurvival plugin;
    private final Store store;

    ModerationModule(NEXORASurvival plugin) {
        this.plugin = plugin;
        this.store = new Store(new File(plugin.getDataFolder(), "moderation.yml"));
    }

    void flush() {
        this.store.flush();
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        switch (command) {
            case "kick": {
                this.kick(sender, args);
                break;
            }
            case "ban": {
                this.punish(sender, args, true);
                break;
            }
            case "mute": {
                this.punish(sender, args, false);
                break;
            }
            case "unban": {
                this.pardon(sender, args, true);
                break;
            }
            case "unmute": {
                this.pardon(sender, args, false);
                break;
            }
            default: {
                return false;
            }
        }
        return true;
    }

    private boolean requireAdmin(CommandSender sender, String command, String permission) {
        // Console remains able to administer the server. Players must have the
        // exact command grant or its matching permission node on their staff rank.
        if (!(sender instanceof Player player) || sender.isOp()) return true;
        RankBridge ranks = plugin.rankBridge();
        boolean allowed = ranks != null && (
                ranks.hasCommand(player.getUniqueId(), command)
                || ranks.hasPermission(player.getUniqueId(), permission));
        if (allowed) return true;
        sender.sendMessage(NEXORASurvival.PREFIX + "§cУ тебя нет прав на /" + command + ".");
        return false;
    }

    private boolean mayManageTarget(CommandSender sender, Player target) {
        if (!(sender instanceof Player actor)) return true;
        if (sender.isOp()) return true;
        if (target.isOp()) return false;
        RankBridge ranks = plugin.rankBridge();
        if (ranks == null) return false;
        int actorLevel = staffLevel(ranks.rankId(actor.getUniqueId()));
        int targetLevel = staffLevel(ranks.rankId(target.getUniqueId()));
        return targetLevel < 0 || actorLevel > targetLevel;
    }

    private int staffLevel(String rank) {
        return switch (rank == null ? "" : rank.toLowerCase(Locale.ROOT)) {
            case "junior_helper" -> 0;
            case "helper" -> 1;
            case "senior_helper" -> 2;
            case "junior_moder" -> 3;
            case "moder" -> 4;
            case "senior_moder" -> 5;
            case "admin" -> 6;
            case "staff" -> 7;
            default -> -1;
        };
    }

    private String reason(String[] args, int from) {
        if (args.length <= from) {
            return "\u041d\u0430\u0440\u0443\u0448\u0435\u043d\u0438\u0435 \u043f\u0440\u0430\u0432\u0438\u043b \u0441\u0435\u0440\u0432\u0435\u0440\u0430";
        }
        String value = NEXORASurvival.clean(String.join((CharSequence)" ", Arrays.copyOfRange(args, from, args.length)));
        if (value.isEmpty()) {
            return "\u041d\u0430\u0440\u0443\u0448\u0435\u043d\u0438\u0435 \u043f\u0440\u0430\u0432\u0438\u043b \u0441\u0435\u0440\u0432\u0435\u0440\u0430";
        }
        return value.length() > 100 ? value.substring(0, 100) : value;
    }

    private void kick(CommandSender sender, String[] args) {
        if (!this.requireAdmin(sender, "kick", "nexora.staff.kick")) {
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/kick <\u0438\u0433\u0440\u043e\u043a> <\u043f\u0440\u0438\u0447\u0438\u043d\u0430>");
            return;
        }
        Player target = this.plugin.getServer().getPlayerExact(args[0]);
        if (target == null) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        if (!this.mayManageTarget(sender, target)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u043a\u0438\u043a\u043d\u0443\u0442\u044c \u043e\u043f\u0435\u0440\u0430\u0442\u043e\u0440\u0430.");
            return;
        }
        String why = this.reason(args, 1);
        target.kick(this.kickScreen(why), false);
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0418\u0433\u0440\u043e\u043a \u00a7f" + target.getName() + " \u00a7a\u0438\u0441\u043a\u043b\u044e\u0447\u0451\u043d. \u00a77\u041f\u0440\u0438\u0447\u0438\u043d\u0430: \u00a7f" + why);
    }

    private void punish(CommandSender sender, String[] args, boolean ban) {
        if (!this.requireAdmin(sender, ban ? "ban" : "mute", ban ? "nexora.moderation.ban" : "nexora.staff.mute")) {
            return;
        }
        if (args.length < 2) {
            sender.sendMessage(ban ? "\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/ban <\u0438\u0433\u0440\u043e\u043a> [\u0432\u0440\u0435\u043c\u044f] <\u043f\u0440\u0438\u0447\u0438\u043d\u0430>" : "\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/mute <\u0438\u0433\u0440\u043e\u043a> [\u0432\u0440\u0435\u043c\u044f] <\u043f\u0440\u0438\u0447\u0438\u043d\u0430>");
            sender.sendMessage("\u00a77\u0412\u0440\u0435\u043c\u044f: \u00a7f30s, 5m, 2h, 7d, 2w, 1d12h \u00a78| \u00a7fperm \u00a77\u2014 \u043d\u0430\u0432\u0441\u0435\u0433\u0434\u0430");
            return;
        }
        String name = NEXORASurvival.clean(args[0]);
        if (!name.matches("[A-Za-z0-9_]{3,16}")) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u043a\u043e\u0440\u0440\u0435\u043a\u0442\u043d\u044b\u0439 \u043d\u0438\u043a \u0438\u0433\u0440\u043e\u043a\u0430.");
            return;
        }
        Player online = this.plugin.getServer().getPlayerExact(name);
        if (online != null && !this.mayManageTarget(sender, online)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u043d\u0430\u043a\u0430\u0437\u0430\u0442\u044c \u043e\u043f\u0435\u0440\u0430\u0442\u043e\u0440\u0430.");
            return;
        }
        int reasonAt = 1;
        long expires = 0L;
        String duration = "\u043d\u0430\u0432\u0441\u0435\u0433\u0434\u0430";
        if (args.length >= 3) {
            long parsed = this.parseDuration(args[1]);
            if (parsed > 0L) {
                expires = System.currentTimeMillis() + parsed;
                duration = this.prettyDuration(parsed);
                reasonAt = 2;
            } else if (args[1].equalsIgnoreCase("perm") || args[1].equalsIgnoreCase("permanent")) {
                reasonAt = 2;
            } else if (args[1].matches(".*\\d.*")) {
                sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u0432\u0435\u0440\u043d\u044b\u0439 \u0441\u0440\u043e\u043a \u043d\u0430\u043a\u0430\u0437\u0430\u043d\u0438\u044f: \u00a7f" + args[1]);
                sender.sendMessage("\u00a77\u041f\u0440\u0438\u043c\u0435\u0440\u044b: \u00a7f30s, 5m, 2h, 7d, 2w, 1d12h30m, perm");
                return;
            }
        }
        String why = this.reason(args, reasonAt);
        String key = name.toLowerCase(Locale.ROOT);
        String base = (ban ? "bans." : "mutes.") + key;
        this.store.cfg.set(base + ".name", (Object)name);
        this.store.cfg.set(base + ".reason", (Object)why);
        this.store.cfg.set(base + ".by", (Object)sender.getName());
        this.store.cfg.set(base + ".created", (Object)System.currentTimeMillis());
        this.store.cfg.set(base + ".expires", (Object)expires);
        this.store.touch();
        this.store.flush();
        if (online != null) {
            if (ban) {
                online.kick(this.banScreen(why, duration), false);
            } else {
                online.sendMessage(this.muteScreen(why, duration));
            }
        }
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb " + (ban ? "\u00a7c\u0411\u0430\u043d \u0432\u044b\u0434\u0430\u043d \u0438\u0433\u0440\u043e\u043a\u0443 \u00a7f" : "\u00a7e\u041c\u0443\u0442 \u0432\u044b\u0434\u0430\u043d \u0438\u0433\u0440\u043e\u043a\u0443 \u00a7f") + name + " \u00a78| \u00a77\u0421\u0440\u043e\u043a: \u00a7f" + duration + " \u00a78| \u00a77\u041f\u0440\u0438\u0447\u0438\u043d\u0430: \u00a7f" + why);
    }

    private void pardon(CommandSender sender, String[] args, boolean ban) {
        String key;
        if (!this.requireAdmin(sender, ban ? "unban" : "unmute", ban ? "nexora.moderation.unban" : "nexora.staff.unmute")) {
            return;
        }
        if (args.length < 1) {
            sender.sendMessage(ban ? "\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/unban <\u0438\u0433\u0440\u043e\u043a>" : "\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/unmute <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        String base = (ban ? "bans." : "mutes.") + (key = NEXORASurvival.clean(args[0]).toLowerCase(Locale.ROOT));
        if (!this.store.cfg.exists(base + ".name")) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0414\u043b\u044f \u044d\u0442\u043e\u0433\u043e \u0438\u0433\u0440\u043e\u043a\u0430 \u043d\u0435\u0442 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0433\u043e " + (ban ? "\u0431\u0430\u043d\u0430." : "\u043c\u0443\u0442\u0430."));
            return;
        }
        this.store.cfg.remove(base);
        this.store.touch();
        this.store.flush();
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a" + (ban ? "\u0411\u0430\u043d" : "\u041c\u0443\u0442") + " \u0438\u0433\u0440\u043e\u043a\u0430 \u00a7f" + args[0] + " \u00a7a\u0441\u043d\u044f\u0442.");
        Player online = this.plugin.getServer().getPlayerExact(args[0]);
        if (online != null && !ban) {
            online.sendMessage("\u00a7a\u00a7lNEXORA \u00a78\u00bb \u00a7r\u00a7a\u0422\u0432\u043e\u0439 \u043c\u0443\u0442 \u0441\u043d\u044f\u0442 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u0435\u0439.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        String key = player.getName().toLowerCase(Locale.ROOT);
        String base = "bans." + key;
        if (!this.store.cfg.exists(base + ".name")) {
            return;
        }
        long expires = this.store.cfg.getLong(base + ".expires", 0L);
        if (expires > 0L && System.currentTimeMillis() >= expires) {
            this.store.cfg.remove(base);
            this.store.touch();
            this.store.flush();
            return;
        }
        String why = this.store.cfg.getString(base + ".reason", "\u041d\u0430\u0440\u0443\u0448\u0435\u043d\u0438\u0435 \u043f\u0440\u0430\u0432\u0438\u043b \u0441\u0435\u0440\u0432\u0435\u0440\u0430");
        long remaining = expires == 0L ? 0L : expires - System.currentTimeMillis();
        String duration = remaining == 0L ? "\u043d\u0430\u0432\u0441\u0435\u0433\u0434\u0430" : this.prettyDuration(remaining);
        event.setJoinMessage("");
        this.plugin.getServer().getScheduler().scheduleDelayedTask((Plugin)this.plugin, () -> {
            Player current = this.plugin.getServer().getPlayerExact(player.getName());
            if (current != null) {
                current.kick(this.banScreen(why, duration), false);
            }
        }, 1);
    }

    @EventHandler
    public void onChat(PlayerChatEvent event) {
        Player player = event.getPlayer();
        String base = "mutes." + player.getName().toLowerCase(Locale.ROOT);
        if (!this.store.cfg.exists(base + ".name")) {
            return;
        }
        long expires = this.store.cfg.getLong(base + ".expires", 0L);
        if (expires > 0L && System.currentTimeMillis() >= expires) {
            this.store.cfg.remove(base);
            this.store.touch();
            this.store.flush();
            return;
        }
        event.setCancelled(true);
        String why = this.store.cfg.getString(base + ".reason", "\u041d\u0430\u0440\u0443\u0448\u0435\u043d\u0438\u0435 \u043f\u0440\u0430\u0432\u0438\u043b \u0441\u0435\u0440\u0432\u0435\u0440\u0430");
        long remaining = expires == 0L ? 0L : expires - System.currentTimeMillis();
        player.sendMessage(this.muteScreen(why, remaining == 0L ? "\u043d\u0430\u0432\u0441\u0435\u0433\u0434\u0430" : this.prettyDuration(remaining)));
    }

    private String kickScreen(String why) {
        return "\u00a7c\u00a7lNEXORA \u00a78| \u00a7f\u0412\u042b \u0418\u0421\u041a\u041b\u042e\u0427\u0415\u041d\u042b\n\n\u00a77\u0410\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u044f \u043e\u0442\u043a\u043b\u044e\u0447\u0438\u043b\u0430 \u0432\u0430\u0441 \u043e\u0442 \u0441\u0435\u0440\u0432\u0435\u0440\u0430.\n\u00a77\u041f\u0440\u0438\u0447\u0438\u043d\u0430: \u00a7f" + why + "\n\n\u00a78\u0415\u0441\u043b\u0438 \u0441\u0447\u0438\u0442\u0430\u0435\u0442\u0435 \u043d\u0430\u043a\u0430\u0437\u0430\u043d\u0438\u0435 \u043e\u0448\u0438\u0431\u043e\u0447\u043d\u044b\u043c \u2014 \u043e\u0431\u0440\u0430\u0442\u0438\u0442\u0435\u0441\u044c \u043a \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u0438.";
    }

    private String banScreen(String why, String duration) {
        return "\u00a7c\u00a7lNEXORA \u00a78| \u00a74\u0411\u041b\u041e\u041a\u0418\u0420\u041e\u0412\u041a\u0410 \u0414\u041e\u0421\u0422\u0423\u041f\u0410\n\n\u00a77\u0414\u043e\u0441\u0442\u0443\u043f \u043a \u0441\u0435\u0440\u0432\u0435\u0440\u0443 \u0432\u0440\u0435\u043c\u0435\u043d\u043d\u043e \u043e\u0433\u0440\u0430\u043d\u0438\u0447\u0435\u043d.\n\u00a77\u041f\u0440\u0438\u0447\u0438\u043d\u0430: \u00a7f" + why + "\n\u00a77\u0421\u0440\u043e\u043a: \u00a7f" + duration + "\n\n\u00a78\u041f\u043e \u0432\u043e\u043f\u0440\u043e\u0441\u0430\u043c \u043e\u0431\u0440\u0430\u0449\u0430\u0439\u0442\u0435\u0441\u044c \u043a \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u0438.";
    }

    private String muteScreen(String why, String duration) {
        return "\u00a76\u00a7lNEXORA \u00a78| \u00a7e\u0427\u0410\u0422 \u041e\u0413\u0420\u0410\u041d\u0418\u0427\u0415\u041d\n\u00a77\u0422\u044b \u043d\u0435 \u043c\u043e\u0436\u0435\u0448\u044c \u043e\u0442\u043f\u0440\u0430\u0432\u043b\u044f\u0442\u044c \u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u044f.\n\u00a77\u041f\u0440\u0438\u0447\u0438\u043d\u0430: \u00a7f" + why + "\n\u00a77\u0421\u0440\u043e\u043a: \u00a7f" + duration;
    }

    private long parseDuration(String value) {
        String v = value.toLowerCase(Locale.ROOT);
        if (v.equals("perm") || v.equals("permanent")) {
            return 0L;
        }
        if (v.isEmpty()) {
            return -1L;
        }
        Pattern part = Pattern.compile("(\\d+)([smhdw])");
        Matcher matcher = part.matcher(v);
        long total = 0L;
        int end = 0;
        try {
            while (matcher.find()) {
                if (matcher.start() != end) {
                    return -1L;
                }
                long amount = Long.parseLong(matcher.group(1));
                if (amount <= 0L) {
                    return -1L;
                }
                long unit = switch (matcher.group(2).charAt(0)) {
                    case 's' -> 1000L;
                    case 'm' -> 60000L;
                    case 'h' -> 3600000L;
                    case 'd' -> 86400000L;
                    case 'w' -> 604800000L;
                    default -> -1L;
                };
                total = Math.addExact(total, Math.multiplyExact(amount, unit));
                if (total > 315360000000L) {
                    return -1L;
                }
                end = matcher.end();
            }
        }
        catch (ArithmeticException | NumberFormatException ex) {
            return -1L;
        }
        return end == v.length() && end > 0 ? total : -1L;
    }

    private String prettyDuration(long millis) {
        long minutes = Math.max(1L, millis / 60000L);
        if (minutes % 10080L == 0L) {
            return minutes / 10080L + " \u043d\u0435\u0434.";
        }
        if (minutes % 1440L == 0L) {
            return minutes / 1440L + " \u0434\u043d.";
        }
        if (minutes % 60L == 0L) {
            return minutes / 60L + " \u0447.";
        }
        return minutes + " \u043c\u0438\u043d.";
    }
}

