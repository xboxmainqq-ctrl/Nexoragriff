/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.Listener
 *  cn.nukkit.form.element.ElementButton
 *  cn.nukkit.form.handler.FormResponseHandler
 *  cn.nukkit.form.window.FormWindow
 *  cn.nukkit.form.window.FormWindowSimple
 *  cn.nukkit.item.Item
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.utils.Config
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.seller;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.Listener;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class NEXORASeller
extends PluginBase
implements Listener {
    private Config economy;
    private Plugin survival;
    private File balanceFile;
    private Config balances;
    private static final List<Category> CATEGORIES = List.of(new Category("food", "\u00a7l\u00a76\ud83c\udf56 \u0415\u0414\u0410", "\u041c\u044f\u0441\u043e, \u0445\u043b\u0435\u0431, \u0440\u044b\u0431\u0430 \u0438 \u0433\u043e\u0442\u043e\u0432\u0430\u044f \u0435\u0434\u0430"), new Category("ores", "\u00a7l\u00a7b\ud83d\udc8e \u0420\u0423\u0414\u0410", "\u0421\u043b\u0438\u0442\u043a\u0438, \u0434\u0440\u0430\u0433\u043e\u0446\u0435\u043d\u043d\u043e\u0441\u0442\u0438 \u0438 \u043c\u0438\u043d\u0435\u0440\u0430\u043b\u044b"), new Category("blocks", "\u00a7l\u00a77\u25a3 \u0411\u041b\u041e\u041a\u0418", "\u041a\u0430\u043c\u0435\u043d\u044c, \u043f\u0435\u0441\u043e\u043a, \u0434\u0435\u0440\u0435\u0432\u043e \u0438 \u0441\u0442\u0440\u043e\u0439\u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u044b"), new Category("farm", "\u00a7l\u00a7a\u2740 \u0424\u0415\u0420\u041c\u0410", "\u0423\u0440\u043e\u0436\u0430\u0439, \u0441\u0435\u043c\u0435\u043d\u0430 \u0438 \u0440\u0430\u0441\u0442\u0435\u043d\u0438\u044f"), new Category("drops", "\u00a7l\u00a7c\u2726 \u0414\u041e\u0411\u042b\u0427\u0410", "\u0422\u0440\u043e\u0444\u0435\u0438 \u0441 \u043c\u043e\u0431\u043e\u0432 \u0438 \u043f\u043e\u043b\u0435\u0437\u043d\u044b\u0435 \u043c\u0430\u0442\u0435\u0440\u0438\u0430\u043b\u044b"));

    public void onEnable() {
        this.saveDefaultConfig();
        this.survival = this.getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (this.survival == null) {
            this.balanceFile = new File(this.getDataFolder(), "seller-balances.yml");
            this.balances = new Config(this.balanceFile, 2);
        }
        this.economy = this.survival != null ? this.survival.getConfig() : this.getConfig();
        this.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getLogger().info("NEXORA_Seller \u0432\u043a\u043b\u044e\u0447\u0451\u043d. \u0421\u043a\u0443\u043f\u0449\u0438\u043a \u0432\u044b\u043d\u0435\u0441\u0435\u043d \u0432 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u044b\u0439 \u043f\u043b\u0430\u0433\u0438\u043d.");
    }

    public void onDisable() {
        if (this.balances != null) {
            this.balances.save();
        }
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "sell": {
                if (!(sender instanceof Player)) {
                    sender.sendMessage("\u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
                    return true;
                }
                Player player = (Player)sender;
                if (args.length == 0) {
                    this.openRoot(player);
                    break;
                }
                if (args[0].equalsIgnoreCase("all")) {
                    this.sellAll(player);
                    this.openRoot(player);
                    break;
                }
                if (args[0].equalsIgnoreCase("hand")) {
                    this.sellHand(player, args);
                    break;
                }
                player.sendMessage("\u00a7e/sell hand [\u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e] \u00a77\u0438\u043b\u0438 \u00a7e/sell all");
                break;
            }
            case "seller": {
                if (sender instanceof Player) {
                    Player player = (Player)sender;
                    this.openRoot(player);
                    break;
                }
                sender.sendMessage("\u00a7c\u0421\u043a\u0443\u043f\u0449\u0438\u043a \u0434\u043e\u0441\u0442\u0443\u043f\u0435\u043d \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
                break;
            }
            case "prices": {
                if (sender instanceof Player) {
                    Player player = (Player)sender;
                    this.openPrices(player);
                    break;
                }
                sender.sendMessage(this.priceText());
                break;
            }
            default: {
                return false;
            }
        }
        return true;
    }

    private String currency() {
        return this.economy.getString("economy.currency", "\u043c\u043e\u043d\u0435\u0442");
    }

    private String money(long amount) {
        return "\u00a7e" + amount + " \u00a76" + this.currency();
    }

    private ConfigSection prices() {
        return this.economy.getSection("economy.sell-prices");
    }

    private int price(Item item) {
        if (item == null || item.isNull() || item.hasCustomName() || item.hasEnchantments()) {
            return 0;
        }
        return this.economy.getInt("economy.sell-prices." + item.getId() + ".price", 0);
    }

    private long balance(UUID id) {
        if (this.survival != null) {
            try {
                return ((Number)this.survival.getClass().getMethod("getBalance", UUID.class).invoke((Object)this.survival, id)).longValue();
            }
            catch (ReflectiveOperationException ex) {
                this.getLogger().error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u043f\u043e\u043b\u0443\u0447\u0438\u0442\u044c \u0431\u0430\u043b\u0430\u043d\u0441 \u0438\u0437 NEXORA_Survival", (Throwable)ex);
            }
        }
        return this.balances.getLong("balances." + String.valueOf(id), this.economy.getLong("economy.start-balance", 100L));
    }

    private void deposit(Player player, long amount) {
        UUID id = player.getUniqueId();
        if (this.survival != null) {
            try {
                this.survival.getClass().getMethod("deposit", UUID.class, Long.TYPE).invoke((Object)this.survival, id, amount);
                return;
            }
            catch (ReflectiveOperationException ex) {
                this.getLogger().error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0437\u0430\u0447\u0438\u0441\u043b\u0438\u0442\u044c \u0434\u0435\u043d\u044c\u0433\u0438 \u0432 NEXORA_Survival", (Throwable)ex);
            }
        }
        this.balances.set("balances." + String.valueOf(id), (Object)(this.balance(id) + amount));
        this.balances.set("names." + String.valueOf(id), (Object)player.getName());
        this.balances.save();
    }

    private String categoryOf(String id) {
        return switch (id) {
            case "260", "297", "320", "363", "364", "349", "350", "393", "400" -> "food";
            case "263", "265", "266", "264", "388", "331", "351", "406" -> "ores";
            case "1", "4", "5", "12", "13", "17", "45", "49", "82", "87", "121" -> "blocks";
            case "295", "296", "391", "392", "338", "360", "361", "362", "86", "103" -> "farm";
            case "287", "288", "289", "334", "341", "352", "367", "375" -> "drops";
            default -> "other";
        };
    }

    private int count(Player p, String category) {
        int n = 0;
        for (Item i : p.getInventory().getContents().values()) {
            if (this.price(i) <= 0 || category != null && !category.equals(this.categoryOf(String.valueOf(i.getId())))) continue;
            n += i.getCount();
        }
        return n;
    }

    private long value(Player p, String category) {
        long n = 0L;
        for (Item i : p.getInventory().getContents().values()) {
            if (this.price(i) <= 0 || category != null && !category.equals(this.categoryOf(String.valueOf(i.getId())))) continue;
            n += (long)this.price(i) * (long)i.getCount();
        }
        return n;
    }

    private void openRoot(Player p) {
        FormWindowSimple f = new FormWindowSimple("\u00a7l\u00a70\u2726 NEXORA \u00b7 \u0421\u041a\u0423\u041f\u0429\u0418\u041a", "\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\n\u00a77\u0412\u044b\u0431\u0438\u0440\u0430\u0439 \u043e\u0442\u0434\u0435\u043b \u0438\u043b\u0438 \u043f\u0440\u043e\u0434\u0430\u0432\u0430\u0439 \u0432\u0441\u0451 \u0441\u0440\u0430\u0437\u0443.\n\u00a78\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\u2501\n\u00a7e\u0411\u0430\u043b\u0430\u043d\u0441: \u00a7f" + this.balance(p.getUniqueId()) + " " + this.currency() + "\n\u00a7a\u041c\u043e\u0436\u043d\u043e \u043f\u0440\u043e\u0434\u0430\u0442\u044c: \u00a7f" + this.count(p, null) + " \u0448\u0442.\n\u00a76\u041e\u0446\u0435\u043d\u043a\u0430 \u0438\u043d\u0432\u0435\u043d\u0442\u0430\u0440\u044f: \u00a7f" + this.value(p, null) + " " + this.currency());
        for (Category c : CATEGORIES) {
            f.addButton(new ElementButton(c.title() + "\n\u00a78" + c.description() + "\n\u00a7e\u0412 \u043d\u0430\u043b\u0438\u0447\u0438\u0438: \u00a7f" + this.count(p, c.id()) + " \u0448\u0442."));
        }
        f.addButton(new ElementButton("\u00a7l\u00a7a\u2726 \u041f\u0420\u041e\u0414\u0410\u0422\u042c \u0412\u0421\u0401\n\u00a78" + this.count(p, null) + " \u0448\u0442. \u00b7 " + this.value(p, null) + " " + this.currency()));
        f.addButton(new ElementButton("\u00a77\u041f\u0440\u0430\u0439\u0441-\u043b\u0438\u0441\u0442"));
        f.addButton(new ElementButton("\u00a78\u0417\u0430\u043a\u0440\u044b\u0442\u044c"));
        f.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (f.wasClosed()) {
                return;
            }
            int i = f.getResponse().getClickedButtonId();
            if (i >= 0 && i < CATEGORIES.size()) {
                this.openCategory(p, CATEGORIES.get(i));
            } else if (i == CATEGORIES.size()) {
                this.sellAll(p);
                this.openRoot(p);
            } else if (i == CATEGORIES.size() + 1) {
                this.openPrices(p);
            }
        }));
        p.showFormWindow((FormWindow)f);
    }

    private void openCategory(Player p, Category c) {
        ConfigSection section = this.prices();
        ArrayList<String> ids = new ArrayList<String>();
        FormWindowSimple f = new FormWindowSimple("\u00a7l\u00a70\u0421\u041a\u0423\u041f\u0429\u0418\u041a \u00b7 " + c.title(), "\u00a78" + c.description() + "\n\u00a77\u0412 \u043e\u0442\u0434\u0435\u043b\u0435: \u00a7f" + this.count(p, c.id()) + " \u0448\u0442.\n\u00a77\u0421\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c: \u00a7e" + this.value(p, c.id()) + " " + this.currency());
        for (String id : section.getKeys(false)) {
            if (!c.id().equals(this.categoryOf(id))) continue;
            ids.add(id);
            f.addButton(new ElementButton("\u00a7f" + this.economy.getString("economy.sell-prices." + id + ".name", id) + "\n\u00a77\u0423 \u0442\u0435\u0431\u044f: \u00a7f" + this.countId(p, Integer.parseInt(id)) + " \u0448\u0442. \u00a78| \u00a7e" + this.economy.getInt("economy.sell-prices." + id + ".price", 0) + " \u043c\u043e\u043d./\u0448\u0442."));
        }
        f.addButton(new ElementButton("\u00a7l\u00a7a\u2726 \u041f\u0420\u041e\u0414\u0410\u0422\u042c \u0412\u0415\u0421\u042c \u041e\u0422\u0414\u0415\u041b"));
        f.addButton(new ElementButton("\u00a7c\ud83d\udfe5 \u0421\u0422\u0415\u041a\u041b\u041e \u00b7 \u041d\u0410\u0417\u0410\u0414 \u041a \u041e\u0422\u0414\u0415\u041b\u0410\u041c"));
        f.addButton(new ElementButton("\u00a78\u2b1b \u0417\u0410\u041a\u0420\u042b\u0422\u042c \u041c\u0415\u041d\u042e"));
        f.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (f.wasClosed()) {
                return;
            }
            int i = f.getResponse().getClickedButtonId();
            if (i >= 0 && i < ids.size()) {
                this.sellId(p, Integer.parseInt((String)ids.get(i)), c);
            } else if (i == ids.size()) {
                this.sellCategory(p, c);
                this.openCategory(p, c);
            } else if (i == ids.size() + 1) {
                this.openRoot(p);
            }
        }));
        p.showFormWindow((FormWindow)f);
    }

    private int countId(Player p, int id) {
        int n = 0;
        for (Item i : p.getInventory().getContents().values()) {
            if (i.getId() != id || this.price(i) <= 0) continue;
            n += i.getCount();
        }
        return n;
    }

    private void sellId(Player p, int id, Category c) {
        int unit = this.economy.getInt("economy.sell-prices." + id + ".price", 0);
        int n = 0;
        long total = 0L;
        HashMap copy = new HashMap(p.getInventory().getContents());
        for (Map.Entry e : copy.entrySet()) {
            Item it = (Item)e.getValue();
            if (it.getId() != id || this.price(it) <= 0) continue;
            n += it.getCount();
            total += (long)unit * (long)it.getCount();
            p.getInventory().clear(((Integer)e.getKey()).intValue());
        }
        if (total > 0L) {
            this.deposit(p, total);
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041f\u0440\u043e\u0434\u0430\u043d\u043e \u00a7f" + n + " \u0448\u0442. \u00a7a\u0437\u0430 " + this.money(total));
        } else {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0423 \u0442\u0435\u0431\u044f \u043d\u0435\u0442 \u044d\u0442\u043e\u0433\u043e \u0442\u043e\u0432\u0430\u0440\u0430.");
        }
        this.openCategory(p, c);
    }

    private void sellCategory(Player p, Category c) {
        long total = 0L;
        int n = 0;
        HashMap copy = new HashMap(p.getInventory().getContents());
        for (Map.Entry e : copy.entrySet()) {
            Item it = (Item)e.getValue();
            if (this.price(it) <= 0 || !c.id().equals(this.categoryOf(String.valueOf(it.getId())))) continue;
            n += it.getCount();
            total += (long)this.price(it) * (long)it.getCount();
            p.getInventory().clear(((Integer)e.getKey()).intValue());
        }
        if (total > 0L) {
            this.deposit(p, total);
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041e\u0442\u0434\u0435\u043b \u043f\u0440\u0438\u043d\u044f\u043b \u00a7f" + n + " \u0448\u0442. \u00a7a\u0437\u0430 " + this.money(total));
        } else {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0412 \u044d\u0442\u043e\u043c \u043e\u0442\u0434\u0435\u043b\u0435 \u043d\u0435\u0447\u0435\u0433\u043e \u043f\u0440\u043e\u0434\u0430\u0432\u0430\u0442\u044c.");
        }
    }

    private void sellAll(Player p) {
        long total = 0L;
        int n = 0;
        HashMap copy = new HashMap(p.getInventory().getContents());
        for (Map.Entry e : copy.entrySet()) {
            Item it = (Item)e.getValue();
            int v = this.price(it);
            if (v <= 0) continue;
            n += it.getCount();
            total += (long)v * (long)it.getCount();
            p.getInventory().clear(((Integer)e.getKey()).intValue());
        }
        if (total > 0L) {
            this.deposit(p, total);
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041f\u0440\u043e\u0434\u0430\u043d\u043e \u043f\u0440\u0435\u0434\u043c\u0435\u0442\u043e\u0432: \u00a7f" + n + " \u00a7a\u0437\u0430 " + this.money(total));
        } else {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0412 \u0438\u043d\u0432\u0435\u043d\u0442\u0430\u0440\u0435 \u043d\u0435\u0442 \u0442\u043e\u0432\u0430\u0440\u043e\u0432 \u0434\u043b\u044f \u043f\u0440\u043e\u0434\u0430\u0436\u0438.");
        }
    }

    private void sellHand(Player p, String[] args) {
        Item it = p.getInventory().getItemInHand();
        int unit = this.price(it);
        if (unit <= 0) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u042d\u0442\u043e\u0442 \u043f\u0440\u0435\u0434\u043c\u0435\u0442 \u043d\u0435\u043b\u044c\u0437\u044f \u043f\u0440\u043e\u0434\u0430\u0442\u044c. \u00a7e/prices");
            return;
        }
        int n = it.getCount();
        if (args.length > 1) {
            try {
                n = Math.min(n, Math.max(0, Integer.parseInt(args[1])));
            }
            catch (NumberFormatException ex) {
                p.sendMessage("\u00a7c\u0423\u043a\u0430\u0436\u0438 \u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e \u0447\u0438\u0441\u043b\u043e\u043c.");
                return;
            }
        }
        if (n <= 0) {
            return;
        }
        if (n >= it.getCount()) {
            p.getInventory().setItemInHand(Item.get((int)0, (Integer)0, (int)0));
        } else {
            it.setCount(it.getCount() - n);
            p.getInventory().setItemInHand(it);
        }
        long total = (long)unit * (long)n;
        this.deposit(p, total);
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041f\u0440\u043e\u0434\u0430\u043d\u043e \u00a7f" + n + " \u0448\u0442. \u00a7a\u0437\u0430 " + this.money(total));
    }

    private String priceText() {
        StringBuilder b = new StringBuilder("\u00a77\u0426\u0435\u043d\u0430 \u0437\u0430 1 \u0448\u0442\u0443\u043a\u0443:\n");
        for (String id : this.prices().getKeys(false)) {
            b.append("\n\u00a7f").append(this.economy.getString("economy.sell-prices." + id + ".name", id)).append(" \u00a78\u2014 ").append(this.money(this.economy.getInt("economy.sell-prices." + id + ".price", 0)));
        }
        return b.toString();
    }

    private void openPrices(Player p) {
        FormWindowSimple f = new FormWindowSimple("\u00a7l\u00a70\u0426\u0415\u041d\u042b \u0421\u041a\u0423\u041f\u041a\u0418", this.priceText());
        f.addButton(new ElementButton("\u00a7c\ud83d\udfe5 \u0421\u0422\u0415\u041a\u041b\u041e \u00b7 \u041d\u0410\u0417\u0410\u0414 \u041a \u0421\u041a\u0423\u041f\u0429\u0418\u041a\u0423"));
        f.addButton(new ElementButton("\u00a78\u2b1b \u0417\u0410\u041a\u0420\u042b\u0422\u042c \u041c\u0415\u041d\u042e"));
        f.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (!f.wasClosed() && f.getResponse().getClickedButtonId() == 0) {
                this.openRoot(p);
            }
        }));
        p.showFormWindow((FormWindow)f);
    }

    private record Category(String id, String title, String description) {
    }
}

