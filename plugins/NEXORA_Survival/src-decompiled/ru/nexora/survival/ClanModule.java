/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.player.PlayerJoinEvent
 *  cn.nukkit.form.element.ElementButton
 *  cn.nukkit.form.handler.FormResponseHandler
 *  cn.nukkit.form.window.FormWindow
 *  cn.nukkit.form.window.FormWindowSimple
 *  cn.nukkit.utils.ConfigSection
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.utils.ConfigSection;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import ru.nexora.survival.NEXORASurvival;
import ru.nexora.survival.Store;

final class ClanModule
implements Listener {
    private static final int MAX_MEMBERS = 20;
    private static final long INVITE_TTL = 300000L;
    private final NEXORASurvival plugin;
    private final Store store;
    private static final String CLAN_CHARSET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz\u0410\u0411\u0412\u0413\u0414\u0415\u0401\u0416\u0417\u0418\u0419\u041a\u041b\u041c\u041d\u041e\u041f\u0420\u0421\u0422\u0423\u0424\u0425\u0426\u0427\u0428\u0429\u042a\u042b\u042c\u042d\u042e\u042f\u0430\u0431\u0432\u0433\u0434\u0435\u0451\u0436\u0437\u0438\u0439\u043a\u043b\u043c\u043d\u043e\u043f\u0440\u0441\u0442\u0443\u0444\u0445\u0446\u0447\u0448\u0449\u044a\u044b\u044c\u044d\u044e\u044f0123456789_-";
    private static final int GLYPH_BASE = 58112;
    private static final int GRADIENT_STEPS = 10;
    private static final String[] SOLID_NAMES = new String[]{"\u041a\u0440\u0430\u0441\u043d\u044b\u0439", "\u041a\u043e\u0440\u0430\u043b\u043b\u043e\u0432\u044b\u0439", "\u041e\u0440\u0430\u043d\u0436\u0435\u0432\u044b\u0439", "\u0417\u043e\u043b\u043e\u0442\u043e\u0439", "\u0416\u0451\u043b\u0442\u044b\u0439", "\u041b\u0430\u0439\u043c\u043e\u0432\u044b\u0439", "\u0417\u0435\u043b\u0451\u043d\u044b\u0439", "\u0418\u0437\u0443\u043c\u0440\u0443\u0434\u043d\u044b\u0439", "\u0411\u0438\u0440\u044e\u0437\u043e\u0432\u044b\u0439", "\u0413\u043e\u043b\u0443\u0431\u043e\u0439", "\u0421\u0438\u043d\u0438\u0439", "\u041a\u043e\u0440\u043e\u043b\u0435\u0432\u0441\u043a\u0438\u0439 \u0441\u0438\u043d\u0438\u0439", "\u0424\u0438\u043e\u043b\u0435\u0442\u043e\u0432\u044b\u0439", "\u041b\u0438\u043b\u043e\u0432\u044b\u0439", "\u0420\u043e\u0437\u043e\u0432\u044b\u0439", "\u0411\u0435\u043b\u044b\u0439"};
    private static final int[] SOLID_RGB = new int[]{16726832, 0xFF6B6B, 16747586, 16761415, 16770142, 12051275, 3523690, 43128, 51639, 3721727, 2652415, 5467646, 9133302, 11889663, 16737208, 0xF4F7FF};
    private static final String[] GRADIENT_NAMES = new String[]{"\u0417\u0430\u043a\u0430\u0442", "\u041e\u043a\u0435\u0430\u043d", "\u041d\u0435\u043e\u043d", "\u041a\u043e\u0440\u043e\u043b\u0435\u0432\u0441\u043a\u0438\u0439"};
    private static final String[] GRADIENT_IDS = new String[]{"sunset", "ocean", "neon", "royal"};

    ClanModule(NEXORASurvival plugin) {
        this.plugin = plugin;
        this.store = new Store(new File(plugin.getDataFolder(), "clans.yml"));
    }

    void flush() {
        this.store.flush();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        this.store.cfg.set("names." + String.valueOf(event.getPlayer().getUniqueId()), (Object)event.getPlayer().getName());
        this.store.touch();
    }

    String clanId(UUID player) {
        ConfigSection all = this.store.cfg.getSection("clans");
        for (String id : all.getKeys(false)) {
            if (!this.store.cfg.getString("clans." + id + ".leader", "").equals(player.toString()) && !this.store.cfg.getStringList("clans." + id + ".members").contains(player.toString())) continue;
            return id;
        }
        return "";
    }

    String tag(Player player) {
        String id = this.clanId(player.getUniqueId());
        return id.isEmpty() ? "" : this.tag(id);
    }

    private String tag(String id) {
        String clanName = this.store.cfg.getString("clans." + id + ".name", id);
        String type = this.store.cfg.getString("clans." + id + ".color.type", "");
        if (type.equals("gradient")) {
            String gradient = this.store.cfg.getString("clans." + id + ".color.gradient", "ocean");
            return "\u00a78[" + this.gradientGlyphs(clanName, gradient) + "\u00a78]";
        }
        String value = this.store.cfg.getString("clans." + id + ".color.solid", "38C9FF");
        int rgb = this.parseHex(value, 3721727);
        return "\u00a78[" + this.solidText(clanName, rgb) + "\u00a78]";
    }

    private int gradientIndex(String id) {
        for (int i = 0; i < GRADIENT_IDS.length; ++i) {
            if (!GRADIENT_IDS[i].equalsIgnoreCase(id)) continue;
            return i;
        }
        return 1;
    }

    private String gradientGlyphs(String value, String gradientId) {
        int gradient = this.gradientIndex(gradientId);
        StringBuilder out = new StringBuilder();
        int length = value.length();
        for (int i = 0; i < length; ++i) {
            char ch = value.charAt(i);
            if (ch == ' ') {
                out.append(' ');
                continue;
            }
            int charIndex = CLAN_CHARSET.indexOf(ch);
            if (charIndex < 0) {
                out.append(ch);
                continue;
            }
            int step = length <= 1 ? 0 : (int)Math.round((double)i * 9.0 / (double)(length - 1));
            int codePoint = 58112 + (gradient * 10 + step) * CLAN_CHARSET.length() + charIndex;
            out.appendCodePoint(codePoint);
        }
        return out.toString();
    }

    private int parseHex(String value, int fallback) {
        try {
            String hex = value == null ? "" : value.replace("#", "").trim();
            return hex.matches("(?i)[0-9a-f]{6}") ? Integer.parseInt(hex, 16) : fallback;
        }
        catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private String hexCode(int rgb) {
        String hex = String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF);
        StringBuilder code = new StringBuilder("\u00a7x");
        for (int i = 0; i < hex.length(); ++i) {
            code.append('\u00a7').append(hex.charAt(i));
        }
        return code.toString();
    }

    private String solidText(String value, int rgb) {
        String code = this.hexCode(rgb);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < value.length(); ++i) {
            out.append(code).append(value.charAt(i));
        }
        return out.toString();
    }

    private boolean setSolid(Player player, String id, int rgb) {
        this.store.cfg.set("clans." + id + ".color.type", (Object)"solid");
        this.store.cfg.set("clans." + id + ".color.solid", (Object)String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF));
        this.changed();
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041e\u0434\u043d\u043e\u0442\u043e\u043d\u043d\u044b\u0439 \u0446\u0432\u0435\u0442 \u043a\u043b\u0430\u043d\u0430 \u0438\u0437\u043c\u0435\u043d\u0451\u043d: " + this.solidText("[" + this.name(id) + "]", rgb));
        return true;
    }

    private boolean setGradient(Player player, String id, String gradientId, String gradientName) {
        this.store.cfg.set("clans." + id + ".color.type", (Object)"gradient");
        this.store.cfg.set("clans." + id + ".color.gradient", (Object)gradientId);
        this.changed();
        player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0413\u0440\u0430\u0434\u0438\u0435\u043d\u0442 \u043a\u043b\u0430\u043d\u0430 \u0438\u0437\u043c\u0435\u043d\u0451\u043d: \u00a78[" + this.gradientGlyphs(this.name(id), gradientId) + "\u00a78] \u00a77(" + gradientName + ")");
        return true;
    }

    private boolean canChangeColor(Player player, String id) {
        if (id.isEmpty()) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u044b \u043d\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0448\u044c \u0432 \u043a\u043b\u0430\u043d\u0435.");
            return false;
        }
        if (!this.role(id, player.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            player.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041c\u0435\u043d\u044f\u0442\u044c \u043e\u0444\u043e\u0440\u043c\u043b\u0435\u043d\u0438\u0435 \u043a\u043b\u0430\u043d\u0430 \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043b\u0438\u0434\u0435\u0440.");
            return false;
        }
        return true;
    }

    private void colorMenu(Player player) {
        String id = this.clanId(player.getUniqueId());
        if (!this.canChangeColor(player, id)) {
            return;
        }
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u041e\u0424\u041e\u0420\u041c\u041b\u0415\u041d\u0418\u0415 \u041a\u041b\u0410\u041d\u0410", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u043e\u0434\u043d\u043e\u0442\u043e\u043d\u043d\u044b\u0439 \u0446\u0432\u0435\u0442 \u0438\u043b\u0438 \u043d\u0430\u0441\u0442\u043e\u044f\u0449\u0438\u0439 \u0433\u0440\u0430\u0434\u0438\u0435\u043d\u0442 \u0438\u0437 \u0442\u0435\u043a\u0441\u0442\u0443\u0440 \u0440\u0435\u0441\u0443\u0440\u0441-\u043f\u0430\u043a\u0430.\n\u00a78\u0413\u0440\u0430\u0434\u0438\u0435\u043d\u0442 \u0431\u0443\u0434\u0435\u0442 \u0432\u0438\u0434\u0435\u043d \u0432 \u0447\u0430\u0442\u0435 \u0438 \u043d\u0430\u0434 \u0438\u0433\u0440\u043e\u043a\u0430\u043c\u0438.");
        form.addButton(new ElementButton("\u00a7l\u00a7f\u041e\u0414\u041d\u041e\u0422\u041e\u041d\u041d\u042b\u0415 \u0426\u0412\u0415\u0422\u0410\n\u00a78\u0412\u044b\u0431\u0440\u0430\u0442\u044c \u043e\u0434\u0438\u043d \u0446\u0432\u0435\u0442"));
        form.addButton(new ElementButton("\u00a7l\u00a7b\u0413\u041e\u0422\u041e\u0412\u042b\u0415 \u0413\u0420\u0410\u0414\u0418\u0415\u041d\u0422\u042b\n\u00a78\u041f\u043b\u0430\u0432\u043d\u044b\u0439 \u043f\u0435\u0440\u0435\u0445\u043e\u0434 \u043e\u0442\u0442\u0435\u043d\u043a\u043e\u0432"));
        form.addButton(new ElementButton("\u00a77\u0421\u0411\u0420\u041e\u0421\u0418\u0422\u042c \u041e\u0424\u041e\u0420\u041c\u041b\u0415\u041d\u0418\u0415\n\u00a78\u0412\u0435\u0440\u043d\u0443\u0442\u044c \u0433\u043e\u043b\u0443\u0431\u043e\u0439 \u0446\u0432\u0435\u0442"));
        form.addButton(new ElementButton("\u00a7c\u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) {
                return;
            }
            int choice = form.getResponse().getClickedButtonId();
            if (choice == 0) {
                this.solidColorMenu(player, id);
            } else if (choice == 1) {
                this.gradientMenu(player, id);
            } else if (choice == 2) {
                this.setSolid(player, id, 3721727);
            } else if (choice == 3) {
                this.menu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void solidColorMenu(Player player, String id) {
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u041e\u0414\u041d\u041e\u0422\u041e\u041d\u041d\u042b\u0419 \u0426\u0412\u0415\u0422", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u0446\u0432\u0435\u0442 \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u044f \u0441\u0432\u043e\u0435\u0433\u043e \u043a\u043b\u0430\u043d\u0430:");
        for (int i = 0; i < SOLID_NAMES.length; ++i) {
            form.addButton(new ElementButton(this.hexCode(SOLID_RGB[i]) + "\u00a7l" + SOLID_NAMES[i]));
        }
        form.addButton(new ElementButton("\u00a7c\u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) {
                return;
            }
            int choice = form.getResponse().getClickedButtonId();
            if (choice >= 0 && choice < SOLID_RGB.length) {
                this.setSolid(player, id, SOLID_RGB[choice]);
            } else if (choice == SOLID_RGB.length) {
                this.colorMenu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void gradientMenu(Player player, String id) {
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u0413\u041e\u0422\u041e\u0412\u042b\u0415 \u0413\u0420\u0410\u0414\u0418\u0415\u041d\u0422\u042b", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u0441\u0442\u0438\u043b\u044c \u043e\u0444\u043e\u0440\u043c\u043b\u0435\u043d\u0438\u044f \u043a\u043b\u0430\u043d\u0430:");
        for (int i = 0; i < GRADIENT_NAMES.length; ++i) {
            String preview = this.gradientGlyphs(GRADIENT_NAMES[i].toUpperCase(Locale.ROOT), GRADIENT_IDS[i]);
            form.addButton(new ElementButton(preview + "\n\u00a78\u041d\u0430\u0441\u0442\u043e\u044f\u0449\u0438\u0439 \u0433\u0440\u0430\u0434\u0438\u0435\u043d\u0442"));
        }
        form.addButton(new ElementButton("\u00a7c\u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) {
                return;
            }
            int choice = form.getResponse().getClickedButtonId();
            if (choice >= 0 && choice < GRADIENT_NAMES.length) {
                this.setGradient(player, id, GRADIENT_IDS[choice], GRADIENT_NAMES[choice]);
            } else if (choice == GRADIENT_NAMES.length) {
                this.colorMenu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private String role(String id, UUID player) {
        if (this.store.cfg.getString("clans." + id + ".leader", "").equals(player.toString())) {
            return "\u043b\u0438\u0434\u0435\u0440";
        }
        if (this.store.cfg.getStringList("clans." + id + ".officers").contains(player.toString())) {
            return "\u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044c";
        }
        return "\u0443\u0447\u0430\u0441\u0442\u043d\u0438\u043a";
    }

    private String name(String id) {
        return this.store.cfg.getString("clans." + id + ".name", id);
    }

    private void changed() {
        this.store.touch();
        this.store.flush();
        for (Player online : this.plugin.getServer().getOnlinePlayers().values()) {
            this.plugin.social().refreshDisplay(online);
        }
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        String action;
        if (!command.equals("clan") && !command.equals("cc")) {
            return false;
        }
        if (command.equals("cc")) {
            this.clanChat(sender, args);
            return true;
        }
        if (args.length == 0) {
            if (sender instanceof Player) {
                Player player = (Player)sender;
                this.menu(player);
            } else {
                this.help(sender);
            }
            return true;
        }
        switch (action = args[0].toLowerCase(Locale.ROOT)) {
            case "create": {
                this.create(sender, args);
                break;
            }
            case "invite": {
                this.invite(sender, args);
                break;
            }
            case "accept": {
                this.accept(sender, args);
                break;
            }
            case "deny": {
                this.deny(sender);
                break;
            }
            case "leave": {
                this.leave(sender);
                break;
            }
            case "disband": {
                this.disband(sender);
                break;
            }
            case "kick": {
                this.kick(sender, args);
                break;
            }
            case "promote": {
                this.promote(sender, args);
                break;
            }
            case "demote": {
                this.demote(sender, args);
                break;
            }
            case "transfer": {
                this.transfer(sender, args);
                break;
            }
            case "info": {
                this.info(sender);
                break;
            }
            case "color": {
                this.clanColor(sender, args);
                break;
            }
            case "gradient": {
                this.clanGradient(sender, args);
                break;
            }
            case "list": {
                this.list(sender);
                break;
            }
            case "help": {
                this.help(sender);
                break;
            }
            default: {
                this.help(sender);
            }
        }
        return true;
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player) {
            Player p = (Player)sender;
            return p;
        }
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
        return null;
    }

    private void create(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        if (args.length < 2) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan create <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435>");
            return;
        }
        if (!this.clanId(p.getUniqueId()).isEmpty()) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u044b \u0443\u0436\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0448\u044c \u0432 \u043a\u043b\u0430\u043d\u0435.");
            return;
        }
        String clanName = NEXORASurvival.clean(String.join((CharSequence)" ", Arrays.copyOfRange(args, 1, args.length)));
        if (clanName.length() < 3 || clanName.length() > 16 || !clanName.matches("[A-Za-z\u0410-\u042f\u0430-\u044f\u0401\u04510-9_ -]+")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435: 3\u201316 \u0441\u0438\u043c\u0432\u043e\u043b\u043e\u0432, \u0431\u0443\u043a\u0432\u044b, \u0446\u0438\u0444\u0440\u044b, \u043f\u0440\u043e\u0431\u0435\u043b, _ \u0438\u043b\u0438 -.");
            return;
        }
        String id = clanName.toLowerCase(Locale.ROOT).replace(' ', '_');
        if (this.store.cfg.exists("clans." + id)) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u0430\u043a\u043e\u0435 \u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435 \u0443\u0436\u0435 \u0437\u0430\u043d\u044f\u0442\u043e.");
            return;
        }
        this.store.cfg.set("clans." + id + ".name", (Object)clanName);
        this.store.cfg.set("clans." + id + ".leader", (Object)p.getUniqueId().toString());
        this.store.cfg.set("clans." + id + ".members", new ArrayList());
        this.store.cfg.set("clans." + id + ".officers", new ArrayList());
        this.changed();
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041a\u043b\u0430\u043d \u00a7b" + clanName + " \u00a7a\u0441\u043e\u0437\u0434\u0430\u043d! \u0422\u044b \u0435\u0433\u043e \u043b\u0438\u0434\u0435\u0440.");
        this.colorMenu(p);
    }

    private void invite(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty()) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u0432\u0441\u0442\u0443\u043f\u0438 \u0438\u043b\u0438 \u0441\u043e\u0437\u0434\u0430\u0439 \u043a\u043b\u0430\u043d.");
            return;
        }
        if (this.role(id, p.getUniqueId()).equals("\u0443\u0447\u0430\u0441\u0442\u043d\u0438\u043a")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041f\u0440\u0438\u0433\u043b\u0430\u0448\u0430\u0442\u044c \u043c\u043e\u0433\u0443\u0442 \u043b\u0438\u0434\u0435\u0440 \u0438 \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u0438.");
            return;
        }
        if (args.length < 2) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan invite <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u043e\u043d\u043b\u0430\u0439\u043d.");
            return;
        }
        if (!this.clanId(target.getUniqueId()).isEmpty()) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u0443\u0436\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0442 \u0432 \u043a\u043b\u0430\u043d\u0435.");
            return;
        }
        if (this.store.cfg.getStringList("clans." + id + ".members").size() + 1 >= 20) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0412 \u043a\u043b\u0430\u043d\u0435 \u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c 20 \u0438\u0433\u0440\u043e\u043a\u043e\u0432.");
            return;
        }
        this.store.cfg.set("invites." + String.valueOf(target.getUniqueId()) + "." + id, (Object)System.currentTimeMillis());
        this.changed();
        target.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7b" + p.getName() + " \u00a77\u043f\u0440\u0438\u0433\u043b\u0430\u0448\u0430\u0435\u0442 \u0442\u0435\u0431\u044f \u0432 \u043a\u043b\u0430\u043d \u00a7f" + this.name(id) + "\u00a77. \u0412\u0432\u0435\u0434\u0438 \u00a7e/clan accept");
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u041f\u0440\u0438\u0433\u043b\u0430\u0448\u0435\u043d\u0438\u0435 \u043e\u0442\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u043e \u0438\u0433\u0440\u043e\u043a\u0443 \u00a7f" + target.getName() + "\u00a7a.");
    }

    private String pendingInvite(UUID player) {
        ConfigSection invites = this.store.cfg.getSection("invites." + String.valueOf(player));
        long now = System.currentTimeMillis();
        for (String id : invites.getKeys(false)) {
            long sent = this.store.cfg.getLong("invites." + String.valueOf(player) + "." + id, 0L);
            if (now - sent <= 300000L && this.store.cfg.exists("clans." + id + ".leader")) {
                return id;
            }
            this.store.cfg.remove("invites." + String.valueOf(player) + "." + id);
            this.store.touch();
        }
        return "";
    }

    private void accept(CommandSender sender, String[] args) {
        String id;
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        if (!this.clanId(p.getUniqueId()).isEmpty()) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u044b \u0443\u0436\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0448\u044c \u0432 \u043a\u043b\u0430\u043d\u0435.");
            return;
        }
        String string = id = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : this.pendingInvite(p.getUniqueId());
        if (id.isEmpty() || !this.store.cfg.exists("clans." + id + ".leader") || System.currentTimeMillis() - this.store.cfg.getLong("invites." + String.valueOf(p.getUniqueId()) + "." + id, 0L) > 300000L) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u0442 \u0434\u0435\u0439\u0441\u0442\u0432\u0443\u044e\u0449\u0435\u0433\u043e \u043f\u0440\u0438\u0433\u043b\u0430\u0448\u0435\u043d\u0438\u044f. \u041f\u043e\u043f\u0440\u043e\u0441\u0438 \u043b\u0438\u0434\u0435\u0440\u0430 \u043f\u0440\u0438\u0433\u043b\u0430\u0441\u0438\u0442\u044c \u0442\u0435\u0431\u044f \u0441\u043d\u043e\u0432\u0430.");
            return;
        }
        ArrayList<String> members = new ArrayList<String>(this.store.cfg.getStringList("clans." + id + ".members"));
        if (members.size() + 1 >= 20) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041a\u043b\u0430\u043d \u0443\u0436\u0435 \u0437\u0430\u043f\u043e\u043b\u043d\u0435\u043d.");
            return;
        }
        members.add(p.getUniqueId().toString());
        this.store.cfg.set("clans." + id + ".members", members);
        this.store.cfg.remove("invites." + String.valueOf(p.getUniqueId()));
        this.changed();
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0422\u044b \u0432\u0441\u0442\u0443\u043f\u0438\u043b \u0432 \u043a\u043b\u0430\u043d \u00a7b" + this.name(id) + "\u00a7a.");
        this.broadcast(id, "\u00a7b" + p.getName() + " \u00a77\u0432\u0441\u0442\u0443\u043f\u0438\u043b \u0432 \u043a\u043b\u0430\u043d.");
    }

    private void deny(CommandSender sender) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        this.store.cfg.remove("invites." + String.valueOf(p.getUniqueId()));
        this.changed();
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u041f\u0440\u0438\u0433\u043b\u0430\u0448\u0435\u043d\u0438\u044f \u043e\u0442\u043a\u043b\u043e\u043d\u0435\u043d\u044b.");
    }

    private void leave(CommandSender sender) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty()) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u044b \u043d\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0448\u044c \u0432 \u043a\u043b\u0430\u043d\u0435.");
            return;
        }
        if (this.role(id, p.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041b\u0438\u0434\u0435\u0440 \u043d\u0435 \u043c\u043e\u0436\u0435\u0442 \u0432\u044b\u0439\u0442\u0438. \u041f\u0435\u0440\u0435\u0434\u0430\u0439 \u043b\u0438\u0434\u0435\u0440\u0441\u0442\u0432\u043e: \u00a7e/clan transfer <\u0438\u0433\u0440\u043e\u043a> \u00a77\u0438\u043b\u0438 \u0440\u0430\u0441\u043f\u0443\u0441\u0442\u0438 \u043a\u043b\u0430\u043d: \u00a7e/clan disband");
            return;
        }
        this.removeMember(id, p.getUniqueId());
        this.changed();
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0422\u044b \u043f\u043e\u043a\u0438\u043d\u0443\u043b \u043a\u043b\u0430\u043d \u00a7f" + this.name(id) + "\u00a77.");
        this.broadcast(id, "\u00a7f" + p.getName() + " \u00a77\u043f\u043e\u043a\u0438\u043d\u0443\u043b \u043a\u043b\u0430\u043d.");
    }

    private void disband(CommandSender sender) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty() || !this.role(id, p.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0420\u0430\u0441\u043f\u0443\u0441\u0442\u0438\u0442\u044c \u043a\u043b\u0430\u043d \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043b\u0438\u0434\u0435\u0440.");
            return;
        }
        String clanName = this.name(id);
        this.broadcast(id, "\u00a7c\u041a\u043b\u0430\u043d " + clanName + " \u0440\u0430\u0441\u043f\u0443\u0449\u0435\u043d \u043b\u0438\u0434\u0435\u0440\u043e\u043c.");
        this.store.cfg.remove("clans." + id);
        this.changed();
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041a\u043b\u0430\u043d \u0440\u0430\u0441\u043f\u0443\u0449\u0435\u043d.");
    }

    private void kick(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty() || this.role(id, p.getUniqueId()).equals("\u0443\u0447\u0430\u0441\u0442\u043d\u0438\u043a")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0441\u043a\u043b\u044e\u0447\u0430\u0442\u044c \u043c\u043e\u0433\u0443\u0442 \u043b\u0438\u0434\u0435\u0440 \u0438 \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u0438.");
            return;
        }
        if (args.length < 2) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan kick <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null || !this.clanId(target.getUniqueId()).equals(id)) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0432 \u0442\u0432\u043e\u0451\u043c \u043a\u043b\u0430\u043d\u0435 \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        if (this.role(id, target.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440") || this.role(id, p.getUniqueId()).equals("\u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044c") && this.role(id, target.getUniqueId()).equals("\u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044c")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0423 \u0442\u0435\u0431\u044f \u043d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432 \u0434\u043b\u044f \u0438\u0441\u043a\u043b\u044e\u0447\u0435\u043d\u0438\u044f \u044d\u0442\u043e\u0433\u043e \u0438\u0433\u0440\u043e\u043a\u0430.");
            return;
        }
        this.removeMember(id, target.getUniqueId());
        this.changed();
        target.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u0435\u0431\u044f \u0438\u0441\u043a\u043b\u044e\u0447\u0438\u043b\u0438 \u0438\u0437 \u043a\u043b\u0430\u043d\u0430 \u00a7f" + this.name(id) + "\u00a7c.");
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0418\u0433\u0440\u043e\u043a \u0438\u0441\u043a\u043b\u044e\u0447\u0451\u043d \u0438\u0437 \u043a\u043b\u0430\u043d\u0430.");
        this.broadcast(id, "\u00a7f" + target.getName() + " \u00a77\u0431\u043e\u043b\u044c\u0448\u0435 \u043d\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0442 \u0432 \u043a\u043b\u0430\u043d\u0435.");
    }

    private void promote(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty() || !this.role(id, p.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0430\u0437\u043d\u0430\u0447\u0430\u0442\u044c \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u0435\u0439 \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043b\u0438\u0434\u0435\u0440.");
            return;
        }
        if (args.length < 2) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan promote <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null || !this.clanId(target.getUniqueId()).equals(id) || this.role(id, target.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0423\u043a\u0430\u0436\u0438 \u0443\u0447\u0430\u0441\u0442\u043d\u0438\u043a\u0430 \u0441\u0432\u043e\u0435\u0433\u043e \u043a\u043b\u0430\u043d\u0430, \u043a\u043e\u0442\u043e\u0440\u044b\u0439 \u043e\u043d\u043b\u0430\u0439\u043d.");
            return;
        }
        ArrayList<String> officers = new ArrayList<String>(this.store.cfg.getStringList("clans." + id + ".officers"));
        if (!officers.contains(target.getUniqueId().toString())) {
            officers.add(target.getUniqueId().toString());
        }
        this.store.cfg.set("clans." + id + ".officers", officers);
        this.changed();
        this.broadcast(id, "\u00a7b" + target.getName() + " \u00a77\u043d\u0430\u0437\u043d\u0430\u0447\u0435\u043d \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u0435\u043c.");
    }

    private void demote(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty() || !this.role(id, p.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0421\u043d\u0438\u043c\u0430\u0442\u044c \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u0435\u0439 \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043b\u0438\u0434\u0435\u0440.");
            return;
        }
        if (args.length < 2) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan demote <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null || !this.clanId(target.getUniqueId()).equals(id)) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0423\u043a\u0430\u0436\u0438 \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044f \u0441\u0432\u043e\u0435\u0433\u043e \u043a\u043b\u0430\u043d\u0430, \u043a\u043e\u0442\u043e\u0440\u044b\u0439 \u043e\u043d\u043b\u0430\u0439\u043d.");
            return;
        }
        ArrayList officers = new ArrayList(this.store.cfg.getStringList("clans." + id + ".officers"));
        if (!officers.remove(target.getUniqueId().toString())) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u042d\u0442\u043e\u0442 \u0438\u0433\u0440\u043e\u043a \u043d\u0435 \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044c.");
            return;
        }
        this.store.cfg.set("clans." + id + ".officers", officers);
        this.changed();
        this.broadcast(id, "\u00a7f" + target.getName() + " \u00a77\u0431\u043e\u043b\u044c\u0448\u0435 \u043d\u0435 \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044c.");
    }

    private void transfer(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty() || !this.role(id, p.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041f\u0435\u0440\u0435\u0434\u0430\u0442\u044c \u043b\u0438\u0434\u0435\u0440\u0441\u0442\u0432\u043e \u043c\u043e\u0436\u0435\u0442 \u0442\u043e\u043b\u044c\u043a\u043e \u043b\u0438\u0434\u0435\u0440.");
            return;
        }
        if (args.length < 2) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan transfer <\u0438\u0433\u0440\u043e\u043a>");
            return;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null || !this.clanId(target.getUniqueId()).equals(id)) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0443\u0436\u0435\u043d \u0443\u0447\u0430\u0441\u0442\u043d\u0438\u043a \u0442\u0432\u043e\u0435\u0433\u043e \u043a\u043b\u0430\u043d\u0430, \u043a\u043e\u0442\u043e\u0440\u044b\u0439 \u043e\u043d\u043b\u0430\u0439\u043d.");
            return;
        }
        ArrayList<String> members = new ArrayList<String>(this.store.cfg.getStringList("clans." + id + ".members"));
        members.remove(target.getUniqueId().toString());
        members.add(p.getUniqueId().toString());
        this.store.cfg.set("clans." + id + ".members", members);
        this.store.cfg.set("clans." + id + ".leader", (Object)target.getUniqueId().toString());
        ArrayList officers = new ArrayList(this.store.cfg.getStringList("clans." + id + ".officers"));
        officers.remove(target.getUniqueId().toString());
        officers.remove(p.getUniqueId().toString());
        this.store.cfg.set("clans." + id + ".officers", officers);
        this.changed();
        this.broadcast(id, "\u00a7b" + target.getName() + " \u00a77\u0442\u0435\u043f\u0435\u0440\u044c \u043b\u0438\u0434\u0435\u0440 \u043a\u043b\u0430\u043d\u0430.");
    }

    private void removeMember(String id, UUID uuid) {
        ArrayList members = new ArrayList(this.store.cfg.getStringList("clans." + id + ".members"));
        members.remove(uuid.toString());
        this.store.cfg.set("clans." + id + ".members", members);
        ArrayList officers = new ArrayList(this.store.cfg.getStringList("clans." + id + ".officers"));
        officers.remove(uuid.toString());
        this.store.cfg.set("clans." + id + ".officers", officers);
    }

    private void clanColor(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (!this.canChangeColor(p, id)) {
            return;
        }
        if (args.length == 1) {
            this.colorMenu(p);
            return;
        }
        if (args.length == 2 && args[1].equalsIgnoreCase("reset")) {
            this.setSolid(p, id, 3721727);
            return;
        }
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan color \u00a77\u2014 \u043e\u0442\u043a\u0440\u044b\u0442\u044c \u043c\u0435\u043d\u044e \u043e\u0444\u043e\u0440\u043c\u043b\u0435\u043d\u0438\u044f");
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan color reset \u00a77\u2014 \u0441\u0431\u0440\u043e\u0441\u0438\u0442\u044c \u043e\u0444\u043e\u0440\u043c\u043b\u0435\u043d\u0438\u0435");
    }

    private void clanGradient(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (!this.canChangeColor(p, id)) {
            return;
        }
        if (args.length != 2) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/clan gradient <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435>");
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0413\u043e\u0442\u043e\u0432\u044b\u0435 \u0432\u0430\u0440\u0438\u0430\u043d\u0442\u044b: sunset, ocean, neon, royal");
            return;
        }
        for (int i = 0; i < GRADIENT_IDS.length; ++i) {
            if (!GRADIENT_IDS[i].equalsIgnoreCase(args[1]) && !GRADIENT_NAMES[i].equalsIgnoreCase(args[1])) continue;
            this.setGradient(p, id, GRADIENT_IDS[i], GRADIENT_NAMES[i]);
            return;
        }
        p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u0430\u043a\u043e\u0433\u043e \u0433\u0440\u0430\u0434\u0438\u0435\u043d\u0442\u0430 \u043d\u0435\u0442. \u041e\u0442\u043a\u0440\u043e\u0439 /clan color.");
    }

    private void info(CommandSender sender) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty()) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a77\u0422\u044b \u043d\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0448\u044c \u0432 \u043a\u043b\u0430\u043d\u0435.");
            return;
        }
        String leader = this.store.cfg.getString("clans." + id + ".leader", "");
        String leaderName = this.onlineName(leader);
        List members = this.store.cfg.getStringList("clans." + id + ".members");
        p.sendMessage("\u00a78\u00a7m------------------------");
        p.sendMessage("\u00a7b\u00a7l\u041a\u041b\u0410\u041d \u00a7f" + this.name(id));
        p.sendMessage("\u00a77\u041b\u0438\u0434\u0435\u0440: \u00a7f" + leaderName);
        p.sendMessage("\u00a77\u0423\u0447\u0430\u0441\u0442\u043d\u0438\u043a\u043e\u0432: \u00a7f" + (members.size() + 1) + "\u00a78/\u00a7f20");
        p.sendMessage("\u00a77\u0422\u0432\u043e\u044f \u0440\u043e\u043b\u044c: \u00a7b" + this.role(id, p.getUniqueId()));
        p.sendMessage("\u00a78\u00a7m------------------------");
        p.sendMessage("\u00a77\u0423\u0447\u0430\u0441\u0442\u043d\u0438\u043a\u0438:");
        p.sendMessage("\u00a7b\u2605 \u00a7f" + leaderName + " \u00a78\u2014 \u043b\u0438\u0434\u0435\u0440");
        for (Object rawMember : members) {
            String member = String.valueOf(rawMember);
            String r = this.store.cfg.getStringList("clans." + id + ".officers").contains(member) ? "\u00a7b\u2014 \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044c" : "\u00a77\u2014 \u0443\u0447\u0430\u0441\u0442\u043d\u0438\u043a";
            p.sendMessage("\u00a78\u2022 \u00a7f" + this.onlineName(member) + " " + r);
        }
    }

    private String onlineName(String uuid) {
        try {
            Player p = this.plugin.getServer().getPlayer(UUID.fromString(uuid)).orElse(null);
            if (p != null) {
                return p.getName();
            }
        }
        catch (IllegalArgumentException illegalArgumentException) {
            // empty catch block
        }
        return this.store.cfg.getString("names." + uuid, uuid.length() > 8 ? uuid.substring(0, 8) : uuid);
    }

    private void list(CommandSender sender) {
        ConfigSection all = this.store.cfg.getSection("clans");
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7b\u0421\u043f\u0438\u0441\u043e\u043a \u043a\u043b\u0430\u043d\u043e\u0432:");
        int count = 0;
        for (String id : all.getKeys(false)) {
            if (!this.store.cfg.exists("clans." + id + ".leader")) continue;
            int size = this.store.cfg.getStringList("clans." + id + ".members").size() + 1;
            sender.sendMessage("\u00a78\u2022 \u00a7b" + this.name(id) + " \u00a78\u2014 \u00a7f" + size + "\u00a77/20 \u00a78| \u043b\u0438\u0434\u0435\u0440: \u00a7f" + this.onlineName(this.store.cfg.getString("clans." + id + ".leader", "")));
            ++count;
        }
        if (count == 0) {
            sender.sendMessage("\u00a77\u041f\u043e\u043a\u0430 \u043a\u043b\u0430\u043d\u043e\u0432 \u043d\u0435\u0442.");
        }
    }

    private void clanChat(CommandSender sender, String[] args) {
        Player p = this.player(sender);
        if (p == null) {
            return;
        }
        String id = this.clanId(p.getUniqueId());
        if (id.isEmpty()) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0422\u044b \u043d\u0435 \u0441\u043e\u0441\u0442\u043e\u0438\u0448\u044c \u0432 \u043a\u043b\u0430\u043d\u0435.");
            return;
        }
        if (args.length == 0) {
            p.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/cc <\u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435>");
            return;
        }
        String message = NEXORASurvival.clean(String.join((CharSequence)" ", args));
        if (message.isEmpty()) {
            return;
        }
        this.broadcast(id, this.tag(id) + " \u00a7f" + p.getName() + "\u00a77: \u00a7f" + message);
    }

    private void broadcast(String id, String message) {
        String leader = this.store.cfg.getString("clans." + id + ".leader", "");
        for (Player online : this.plugin.getServer().getOnlinePlayers().values()) {
            UUID uuid = online.getUniqueId();
            if (!uuid.toString().equals(leader) && !this.store.cfg.getStringList("clans." + id + ".members").contains(uuid.toString())) continue;
            online.sendMessage(message);
        }
    }

    private void menu(Player p) {
        String id = this.clanId(p.getUniqueId());
        String body = id.isEmpty() ? "\u00a77\u0421\u043e\u0437\u0434\u0430\u0439 \u043a\u043b\u0430\u043d \u0438\u043b\u0438 \u043f\u043e\u043f\u0440\u043e\u0441\u0438 \u043f\u0440\u0438\u0433\u043b\u0430\u0448\u0435\u043d\u0438\u0435 \u043e\u0442 \u0434\u0440\u0443\u0433\u043e\u0433\u043e \u0438\u0433\u0440\u043e\u043a\u0430.\n\n\u00a78\u041a\u043b\u0430\u043d \u043c\u043e\u0436\u0435\u0442 \u0441\u043e\u0434\u0435\u0440\u0436\u0430\u0442\u044c \u0434\u043e 20 \u0438\u0433\u0440\u043e\u043a\u043e\u0432." : "\u00a77\u041a\u043b\u0430\u043d: \u00a7b" + this.name(id) + "\n\u00a77\u0420\u043e\u043b\u044c: \u00a7f" + this.role(id, p.getUniqueId()) + "\n\u00a77\u0423\u0447\u0430\u0441\u0442\u043d\u0438\u043a\u043e\u0432: \u00a7f" + (this.store.cfg.getStringList("clans." + id + ".members").size() + 1) + "/20\n\n\u00a78\u041a\u043e\u043c\u0430\u043d\u0434\u044b \u0443\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u044f \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u044b \u0447\u0435\u0440\u0435\u0437 \u0447\u0430\u0442.";
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u041a\u041b\u0410\u041d\u042b", body);
        form.addButton(new ElementButton("\u00a7b\u0418\u041d\u0424\u041e\u0420\u041c\u0410\u0426\u0418\u042f\n\u00a78\u0423\u0447\u0430\u0441\u0442\u043d\u0438\u043a\u0438 \u0438 \u0440\u043e\u043b\u0438"));
        form.addButton(new ElementButton("\u00a7a\u0421\u041f\u0418\u0421\u041e\u041a \u041a\u041b\u0410\u041d\u041e\u0412\n\u00a78\u0412\u0441\u0435 \u043a\u043b\u0430\u043d\u044b"));
        form.addButton(new ElementButton("\u00a7e\u041a\u041e\u041c\u0410\u041d\u0414\u042b\n\u00a78\u041a\u0430\u043a \u0443\u043f\u0440\u0430\u0432\u043b\u044f\u0442\u044c"));
        if (!id.isEmpty() && this.role(id, p.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
            form.addButton(new ElementButton("\u00a7d\u041e\u0424\u041e\u0420\u041c\u041b\u0415\u041d\u0418\u0415 \u041a\u041b\u0410\u041d\u0410\n\u00a78\u0426\u0432\u0435\u0442 \u0438 \u0433\u0440\u0430\u0434\u0438\u0435\u043d\u0442"));
        }
        form.addButton(new ElementButton("\u00a7c\u0417\u0410\u041a\u0420\u042b\u0422\u042c"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int choice = form.getResponse().getClickedButtonId();
            if (choice == 0) {
                this.info((CommandSender)p);
            } else if (choice == 1) {
                this.list((CommandSender)p);
            } else if (choice == 2) {
                this.help((CommandSender)p);
            } else if (choice == 3 && !id.isEmpty() && this.role(id, p.getUniqueId()).equals("\u043b\u0438\u0434\u0435\u0440")) {
                this.colorMenu(p);
            }
        }));
        p.showFormWindow((FormWindow)form);
    }

    private void help(CommandSender sender) {
        sender.sendMessage("\u00a78\u00a7m------------------------");
        sender.sendMessage("\u00a7b\u00a7l\u041a\u041b\u0410\u041d\u042b \u00a78\u2014 \u00a77\u043a\u043e\u043c\u0430\u043d\u0434\u044b");
        sender.sendMessage("\u00a7e/clan \u00a77\u2014 \u043c\u0435\u043d\u044e");
        sender.sendMessage("\u00a7e/clan create <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435> \u00a77\u2014 \u0441\u043e\u0437\u0434\u0430\u0442\u044c");
        sender.sendMessage("\u00a7e/clan invite <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u043f\u0440\u0438\u0433\u043b\u0430\u0441\u0438\u0442\u044c");
        sender.sendMessage("\u00a7e/clan accept \u00a77/ \u00a7e/clan deny \u00a77\u2014 \u043f\u0440\u0438\u043d\u044f\u0442\u044c/\u043e\u0442\u043a\u043b\u043e\u043d\u0438\u0442\u044c");
        sender.sendMessage("\u00a7e/clan info \u00a77/ \u00a7e/clan list \u00a77\u2014 \u0438\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f/\u0441\u043f\u0438\u0441\u043e\u043a");
        sender.sendMessage("\u00a7e/clan color \u00a77\u2014 \u043c\u0435\u043d\u044e \u0446\u0432\u0435\u0442\u0430 \u043a\u043b\u0430\u043d\u0430 (\u043b\u0438\u0434\u0435\u0440)");
        sender.sendMessage("\u00a7e/clan gradient <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435> \u00a77\u2014 \u0433\u043e\u0442\u043e\u0432\u044b\u0439 RGB-\u0433\u0440\u0430\u0434\u0438\u0435\u043d\u0442 (\u043b\u0438\u0434\u0435\u0440)");
        sender.sendMessage("\u00a7e/clan kick <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u0438\u0441\u043a\u043b\u044e\u0447\u0438\u0442\u044c");
        sender.sendMessage("\u00a7e/clan promote/demote <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u0437\u0430\u043c\u0435\u0441\u0442\u0438\u0442\u0435\u043b\u044c");
        sender.sendMessage("\u00a7e/clan transfer <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u043f\u0435\u0440\u0435\u0434\u0430\u0442\u044c \u043b\u0438\u0434\u0435\u0440\u0441\u0442\u0432\u043e");
        sender.sendMessage("\u00a7e/clan leave \u00a77/ \u00a7e/clan disband \u00a77\u2014 \u0432\u044b\u0439\u0442\u0438/\u0440\u0430\u0441\u043f\u0443\u0441\u0442\u0438\u0442\u044c");
        sender.sendMessage("\u00a7e/cc <\u0441\u043e\u043e\u0431\u0449\u0435\u043d\u0438\u0435> \u00a77\u2014 \u0447\u0430\u0442 \u043a\u043b\u0430\u043d\u0430");
        sender.sendMessage("\u00a78\u00a7m------------------------");
    }
}

