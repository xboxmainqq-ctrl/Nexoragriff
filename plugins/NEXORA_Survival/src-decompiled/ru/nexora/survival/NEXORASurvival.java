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
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.Listener;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.IntConsumer;
import ru.nexora.survival.ClanModule;
import ru.nexora.survival.GearModule;
import ru.nexora.survival.ModerationModule;
import ru.nexora.survival.RankBridge;
import ru.nexora.survival.ReportModule;
import ru.nexora.survival.ShopModule;
import ru.nexora.survival.SocialModule;
import ru.nexora.survival.TeleportModule;

public final class NEXORASurvival
extends PluginBase {
    static final String PREFIX = "\u00a76\u2726 NEXORA \u00a78\u00bb ";
    private static final long MAX_AMOUNT = 1000000000L;
    private EconomyBridge economy;
    private TeleportModule teleports;
    private SocialModule social;
    private GearModule gear;
    private ShopModule shop;
    private ClanModule clans;
    private ReportModule reports;
    private ModerationModule moderation;
    private RankBridge rankBridge;
    private UtilityModule utilities;
    private AdminPanelModule adminPanel;

    public void onEnable() {
        if (!this.getDataFolder().exists() && !this.getDataFolder().mkdirs()) {
            this.getLogger().error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0430\u043f\u043a\u0443 NEXORA_Survival.");
            this.getServer().getPluginManager().disablePlugin((Plugin)this);
            return;
        }
        this.saveDefaultConfig();
        // Preserve the configured high enchantment levels in donor kits on Nukkit-MOT.
        this.getServer().forcedSafetyEnchant = false;
        this.rankBridge = new RankBridge(this);
        this.economy = new EconomyBridge(this);
        this.teleports = new TeleportModule(this);
        this.social = new SocialModule(this);
        this.gear = new GearModule(this);
        this.shop = new ShopModule(this);
        this.clans = new ClanModule(this);
        this.reports = new ReportModule(this);
        this.moderation = new ModerationModule(this);
        this.utilities = new UtilityModule(this);
        this.adminPanel = new AdminPanelModule(this);
        this.rankBridge.migrateLegacy();
        for (Listener listener : new Listener[]{this.teleports, this.social, this.gear, this.clans, this.moderation, this.utilities}) {
            this.getServer().getPluginManager().registerEvents(listener, (Plugin)this);
        }
        this.getServer().getScheduler().scheduleRepeatingTask((Plugin)this, this::flushAll, 1200);
        // Another plugin or the core may own /fly, /god and /v (often op-only). Once every plugin is up,
        // point those names at our own commands so regular players with the right rank can use them.
        this.getServer().getScheduler().scheduleDelayedTask((Plugin)this, this::claimCommands, 20);
        this.getLogger().info("NEXORA_Survival \u0432\u043a\u043b\u044e\u0447\u0451\u043d: \u044d\u043a\u043e\u043d\u043e\u043c\u0438\u043a\u0430, \u0442\u0435\u043b\u0435\u043f\u043e\u0440\u0442\u044b, \u043a\u043b\u0430\u043d\u044b \u0438 \u0447\u0430\u0442. \u0420\u0430\u043d\u0433\u0438 \u043f\u043e\u0434\u043a\u043b\u044e\u0447\u0435\u043d\u044b \u0438\u0437 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u044b\u0445 \u043f\u043b\u0430\u0433\u0438\u043d\u043e\u0432.");
    }

    private void claimCommands() {
        for (String name : new String[]{"fly", "god", "v", "vanish", "adminpanel", "kick", "mute", "unmute", "ban", "unban", "report", "reports"}) {
            Object found = this.getCommand(name);
            if (!(found instanceof Command)) continue;
            Command ours = (Command) found;
            Command current = this.getServer().getCommandMap().getCommand(name);
            if (current != ours) {
                this.getServer().getCommandMap().getCommands().put(name, ours);
                this.getLogger().info("Команда /" + name + " перехвачена у "
                        + (current == null ? "никого" : current.getClass().getName()) + ".");
            }
        }
        for (Player online : this.getServer().getOnlinePlayers().values()) {
            online.sendCommandData();
        }
    }

    public void onDisable() {
        if (this.shop != null) {
            this.shop.shutdown();
        }
        this.flushAll();
    }

    private void flushAll() {
        if (this.teleports != null) {
            this.teleports.flush();
        }
        if (this.clans != null) {
            this.clans.flush();
        }
        if (this.reports != null) {
            this.reports.flush();
        }
        if (this.moderation != null) {
            this.moderation.flush();
        }
        if (this.utilities != null) {
            this.utilities.flush();
        }
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        return this.adminPanel.handle(sender, name, args) || this.teleports.handle(sender, name, args) || this.clans.handle(sender, name, args) || this.reports.handle(sender, name, args) || this.moderation.handle(sender, name, args) || this.utilities.handle(sender, name, args) || this.shop.handle(sender, name, args) || this.gear.handle(sender, name, args);
    }

    /** Public bridge used by NEXORA_Menus after the player selects the shop chest button. */
    public boolean menuOpenShop(Player player) {
        if (player == null || !player.isOnline() || this.shop == null) return false;
        this.shop.openRoot(player);
        return true;
    }

    public long getBalance(UUID id) {
        return this.economy.balance(id);
    }

    public void deposit(UUID id, long amount) {
        this.economy.deposit(id, amount);
    }

    EconomyBridge economy() {
        return this.economy;
    }

    TeleportModule teleports() {
        return this.teleports;
    }

    SocialModule social() {
        return this.social;
    }

    RankBridge rankBridge() {
        return this.rankBridge;
    }

    ClanModule clans() {
        return this.clans;
    }

    public void refreshRankDisplay(Player player) {
        if (player != null && this.social != null && this.clans != null) {
            this.social.refreshDisplay(player);
        }
    }

    static boolean isAdmin(CommandSender sender) {
        if (sender.isOp()) return true;
        if (sender instanceof Player player) {
            cn.nukkit.Server server = cn.nukkit.Server.getInstance();
            cn.nukkit.plugin.Plugin staff = server.getPluginManager().getPlugin("NEXORA_AdminRanks");
            if (staff != null && staff.isEnabled()) {
                try {
                    Object rank = staff.getClass()
                            .getMethod("getAdminRankId", java.util.UUID.class)
                            .invoke(staff, player.getUniqueId());
                    if (rank instanceof String value && !value.isBlank()) return true;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Continue with donor and native permission checks.
                }
            }
            cn.nukkit.plugin.Plugin donate = server.getPluginManager().getPlugin("NEXORA_Donate");
            if (donate != null && donate.isEnabled()) {
                try {
                    Object allowed = donate.getClass()
                            .getMethod("hasPermission", java.util.UUID.class, String.class)
                            .invoke(donate, player.getUniqueId(), "nexora.survival.admin");
                    if (Boolean.TRUE.equals(allowed)) return true;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Fall back to the native permission system.
                }
            }
        }
        return sender.hasPermission("nexora.survival.admin");
    }

    static String clean(String text) {
        if (text == null) {
            return "";
        }
                return text.replaceAll("(?i)§[0-9a-fk-or]", "").replaceAll("\\p{Cntrl}", "").trim();
    }

    static long parseAmount(String text, boolean allowZero) {
        try {
            long value = Long.parseLong(text.trim());
            if (value < 0L || value > 1000000000L || value == 0L && !allowZero) {
                return -1L;
            }
            return value;
        }
        catch (NumberFormatException ex) {
            return -1L;
        }
    }

    static void choose(Player player, String title, String body, List<String> labels, IntConsumer onPick) {
        FormWindowSimple form = new FormWindowSimple(title, body);
        for (String label : labels) {
            form.addButton(new ElementButton(label));
        }
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int index = form.getResponse().getClickedButtonId();
            if (index >= 0 && index < labels.size()) {
                onPick.accept(index);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }
}

