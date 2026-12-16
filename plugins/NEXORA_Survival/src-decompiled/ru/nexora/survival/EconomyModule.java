/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.player.PlayerJoinEvent
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import ru.nexora.survival.NEXORASurvival;
import ru.nexora.survival.Store;

final class EconomyModule
implements Listener {
    private final NEXORASurvival plugin;
    private final Store store;

    EconomyModule(NEXORASurvival plugin) {
        this.plugin = plugin;
        this.store = new Store(new File(plugin.getDataFolder(), "economy.yml"));
    }

    void flush() {
        this.store.flush();
    }

    long balance(UUID id) {
        return this.store.cfg.getLong("balances." + String.valueOf(id), this.plugin.getConfig().getLong("economy.start-balance", 100L));
    }

    private void put(UUID id, long value) {
        this.store.cfg.set("balances." + String.valueOf(id), (Object)Math.max(0L, value));
        this.store.touch();
    }

    void deposit(UUID id, long amount) {
        if (amount <= 0L) {
            return;
        }
        this.put(id, this.balance(id) + amount);
        this.store.flush();
    }

    boolean withdraw(UUID id, long amount) {
        long current = this.balance(id);
        if (amount < 0L || current < amount) {
            return false;
        }
        this.put(id, current - amount);
        this.store.flush();
        return true;
    }

    boolean depositOnce(UUID id, String transactionId, long amount) {
        if (id == null || transactionId == null
                || !transactionId.matches("[A-Za-z0-9_-]{1,128}") || amount <= 0L) {
            return false;
        }
        String transaction = "transactions." + transactionId;
        if (this.store.cfg.exists(transaction + ".state")) {
            return "done".equals(this.store.cfg.getString(transaction + ".state", ""))
                    && id.toString().equals(this.store.cfg.getString(transaction + ".player", ""))
                    && amount == this.store.cfg.getLong(transaction + ".amount", 0L);
        }

        long current = this.balance(id);
        if (current < 0L || Long.MAX_VALUE - current < amount) {
            return false;
        }
        this.store.cfg.set(transaction + ".player", id.toString());
        this.store.cfg.set(transaction + ".amount", amount);
        this.store.cfg.set(transaction + ".state", "done");
        this.store.cfg.set("balances." + id, current + amount);
        this.store.touch();
        this.store.flush();
        this.store.reload();

        return "done".equals(this.store.cfg.getString(transaction + ".state", ""))
                && id.toString().equals(this.store.cfg.getString(transaction + ".player", ""))
                && amount == this.store.cfg.getLong(transaction + ".amount", 0L);
    }

    private boolean transfer(UUID from, UUID to, long amount) {
        long current = this.balance(from);
        if (amount <= 0L || current < amount) {
            return false;
        }
        this.put(from, current - amount);
        this.put(to, this.balance(to) + amount);
        this.store.flush();
        return true;
    }

    String money(long value) {
        return "\u00a7e" + value + " \u00a76" + this.plugin.getConfig().getString("economy.currency", "\u043c\u043e\u043d\u0435\u0442");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        this.store.cfg.set("names." + String.valueOf(id), (Object)player.getName());
        if (!this.store.cfg.exists("balances." + String.valueOf(id))) {
            this.put(id, this.plugin.getConfig().getLong("economy.start-balance", 100L));
        }
        this.store.touch();
    }

    boolean handle(CommandSender sender, String name, String[] args) {
        switch (name) {
            case "balance": {
                this.balanceCommand(sender, args);
                break;
            }
            case "pay": {
                this.pay(sender, args);
                break;
            }
            case "baltop": {
                this.baltop(sender);
                break;
            }
            case "eco": {
                this.eco(sender, args);
                break;
            }
            default: {
                return false;
            }
        }
        return true;
    }

    private void balanceCommand(CommandSender sender, String[] args) {
        if (args.length > 0) {
            Player target = this.plugin.getServer().getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
                return;
            }
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0411\u0430\u043b\u0430\u043d\u0441 \u00a7f" + target.getName() + "\u00a77: " + this.money(this.balance(target.getUniqueId())));
            return;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a7c/balance <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player player = (Player)sender;
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0422\u0432\u043e\u0439 \u0431\u0430\u043b\u0430\u043d\u0441: " + this.money(this.balance(player.getUniqueId())));
    }

    private void pay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("\u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
            return;
        }
        Player player = (Player)sender;
        if (args.length < 2) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/pay <\u0438\u0433\u0440\u043e\u043a> <\u0441\u0443\u043c\u043c\u0430>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[0]);
        if (target == null) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0421\u0435\u0431\u0435 \u043f\u0435\u0440\u0435\u0432\u043e\u0434\u0438\u0442\u044c \u043d\u0435\u043b\u044c\u0437\u044f.");
            return;
        }
        long amount = NEXORASurvival.parseAmount(args[1], false);
        if (amount < 0L) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0421\u0443\u043c\u043c\u0430 \u0434\u043e\u043b\u0436\u043d\u0430 \u0431\u044b\u0442\u044c \u0446\u0435\u043b\u044b\u043c \u043f\u043e\u043b\u043e\u0436\u0438\u0442\u0435\u043b\u044c\u043d\u044b\u043c \u0447\u0438\u0441\u043b\u043e\u043c.");
            return;
        }
        if (!this.transfer(player.getUniqueId(), target.getUniqueId(), amount)) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435 \u0445\u0432\u0430\u0442\u0430\u0435\u0442 \u0434\u0435\u043d\u0435\u0433. \u0423 \u0442\u0435\u0431\u044f: " + this.money(this.balance(player.getUniqueId())));
            return;
        }
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041f\u0435\u0440\u0435\u0432\u043e\u0434 \u00a7f" + target.getName() + "\u00a7a: " + this.money(amount));
        target.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7f" + player.getName() + " \u00a7a\u043e\u0442\u043f\u0440\u0430\u0432\u0438\u043b \u0442\u0435\u0431\u0435 " + this.money(amount));
    }

    private void baltop(CommandSender sender) {
        ConfigSection section = this.store.cfg.getSection("balances");
        ArrayList<Map.Entry<String, Long>> rows = new ArrayList<Map.Entry<String, Long>>();
        for (String key : section.getKeys(false)) {
            rows.add(Map.entry(key, this.store.cfg.getLong("balances." + key, 0L)));
        }
        rows.sort((a, b) -> Long.compare((Long)b.getValue(), (Long)a.getValue()));
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a76\u0421\u0430\u043c\u044b\u0435 \u0431\u043e\u0433\u0430\u0442\u044b\u0435 \u0438\u0433\u0440\u043e\u043a\u0438:");
        int place = 1;
        for (Map.Entry entry : rows) {
            if (place > 10) break;
            String shown = this.store.cfg.getString("names." + (String)entry.getKey(), ((String)entry.getKey()).substring(0, 8));
            sender.sendMessage("\u00a78" + place + ". \u00a7f" + shown + " \u00a78\u2014 " + this.money((Long)entry.getValue()));
            ++place;
        }
        if (rows.isEmpty()) {
            sender.sendMessage("\u00a77\u041f\u043e\u043a\u0430 \u043d\u0438\u043a\u043e\u0433\u043e \u043d\u0435\u0442.");
        }
    }

    private void eco(CommandSender sender, String[] args) {
        if (!NEXORASurvival.isAdmin(sender)) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
            return;
        }
        if (args.length < 3) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/eco <give|take|set> <\u0438\u0433\u0440\u043e\u043a> <\u0441\u0443\u043c\u043c\u0430>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        long amount = NEXORASurvival.parseAmount(args[2], action.equals("set"));
        if (amount < 0L) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u0432\u0435\u0440\u043d\u0430\u044f \u0441\u0443\u043c\u043c\u0430.");
            return;
        }
        UUID id = target.getUniqueId();
        switch (action) {
            case "give": {
                this.deposit(id, amount);
                break;
            }
            case "take": {
                this.put(id, this.balance(id) - amount);
                break;
            }
            case "set": {
                this.put(id, amount);
                break;
            }
            default: {
                sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/eco <give|take|set> <\u0438\u0433\u0440\u043e\u043a> <\u0441\u0443\u043c\u043c\u0430>");
                return;
            }
        }
        this.store.flush();
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0411\u0430\u043b\u0430\u043d\u0441 \u00a7f" + target.getName() + "\u00a7a: " + this.money(this.balance(id)));
    }
}

