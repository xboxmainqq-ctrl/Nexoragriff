package ru.nexora.donate;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.utils.Config;
import java.io.File;
import java.util.UUID;

/** Separate premium currency wallet. Never shares balances with Survival coins. */
final class NexCoinsModule implements Listener {
    private final NEXORADonate plugin;
    private final Config data;

    NexCoinsModule(NEXORADonate plugin) {
        this.plugin = plugin;
        this.data = new Config(new File(plugin.getDataFolder(), "nexcoins.yml"), Config.YAML);
    }

    long balance(UUID uuid) {
        return Math.max(0L, data.getLong("balances." + uuid, 0L));
    }

    boolean deposit(UUID uuid, long amount) {
        if (uuid == null || amount <= 0L) return false;
        long current = balance(uuid);
        if (amount > Long.MAX_VALUE - current) return false;
        data.set("balances." + uuid, current + amount);
        data.save();
        return true;
    }

    boolean withdraw(UUID uuid, long amount) {
        if (uuid == null || amount <= 0L) return false;
        long current = balance(uuid);
        if (current < amount) return false;
        data.set("balances." + uuid, current - amount);
        data.save();
        return true;
    }

    void flush() { data.save(); }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        data.set("names." + player.getUniqueId(), player.getName());
        data.save();
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        if (command.equals("nexcoins")) {
            if (!(sender instanceof Player) && args.length == 0) {
                sender.sendMessage("§eИспользуй: /nexcoins <игрок>");
                return true;
            }
            if (args.length == 0) {
                Player player = (Player) sender;
                sender.sendMessage("§8[§b✦ §lNEXORA§8] §7Твой баланс: §b§l" + balance(player.getUniqueId()) + " NEXCoins");
                return true;
            }
            if (!isManager(sender)) {
                sender.sendMessage("§cНедостаточно прав.");
                return true;
            }
            Player target = plugin.getServer().getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage("§cИгрок должен быть онлайн.");
                return true;
            }
            sender.sendMessage("§8[§b✦ §lNEXORA§8] §7Баланс §f" + target.getName() + "§7: §b§l" + balance(target.getUniqueId()) + " NEXCoins");
            return true;
        }

        if (!isManager(sender)) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        if (args.length != 3) {
            sender.sendMessage("§e/nexcoin <give|take|set> <игрок> <количество>");
            return true;
        }
        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("§cИгрок должен быть онлайн.");
            return true;
        }
        long amount;
        try {
            amount = Long.parseLong(args[2]);
        } catch (NumberFormatException exception) {
            amount = -1L;
        }
        if (amount < 0L || amount > 1_000_000_000L || (amount == 0L && !args[0].equalsIgnoreCase("set"))) {
            sender.sendMessage("§cУкажи корректное количество от 1 до 1 000 000 000 (для set можно 0).");
            return true;
        }
        boolean success;
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "give" -> success = deposit(target.getUniqueId(), amount);
            case "take" -> success = withdraw(target.getUniqueId(), amount);
            case "set" -> {
                data.set("balances." + target.getUniqueId(), amount);
                data.save();
                success = true;
            }
            default -> {
                sender.sendMessage("§e/nexcoin <give|take|set> <игрок> <количество>");
                return true;
            }
        }
        if (!success) {
            sender.sendMessage("§cОперация не выполнена: проверь баланс или лимит.");
            return true;
        }
        sender.sendMessage("§aБаланс NEXCoins игрока §f" + target.getName() + "§a: §b" + balance(target.getUniqueId()));
        target.sendMessage("§8[§b✦ §lNEXORA§8] §7Твой баланс NEXCoins: §b§l" + balance(target.getUniqueId()));
        return true;
    }

    private boolean isManager(CommandSender sender) {
        if (sender.isOp()) return true;
        if (sender instanceof Player player) {
            return plugin.hasPermission(player.getUniqueId(), "nexora.donate.manage");
        }
        return sender.hasPermission("nexora.donate.manage");
    }
}
