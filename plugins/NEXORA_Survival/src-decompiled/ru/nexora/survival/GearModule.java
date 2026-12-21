/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.entity.Entity
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.entity.EntityDamageByEntityEvent
 *  cn.nukkit.event.entity.EntityDamageEvent
 *  cn.nukkit.event.entity.EntityDamageEvent$DamageCause
 *  cn.nukkit.event.entity.EntityDamageEvent$DamageModifier
 *  cn.nukkit.item.Item
 *  cn.nukkit.math.Vector3
 *  cn.nukkit.potion.Effect
 */
package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.item.Item;
import cn.nukkit.math.Vector3;
import cn.nukkit.potion.Effect;
import java.util.ArrayList;
import java.util.List;
import ru.nexora.survival.NEXORASurvival;

final class GearModule
implements Listener {
    private static final String MARKER = "\u00a70NEXORA_GEAR:";
    static final List<Gear> WEAPONS = List.of(new Gear("rust_blade", "\u00a77\u0420\u0436\u0430\u0432\u0430\u044f \u0441\u0430\u0431\u043b\u044f", "\u00a77+1 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u044f\u0434 \u043d\u0430 2 \u0441\u0435\u043a.", 268, 250, 1.0, 0.0, false, "\u042f\u0434"), new Gear("stone_cleaver", "\u00a7f\u041a\u0430\u043c\u0435\u043d\u043d\u044b\u0439 \u0442\u0435\u0441\u0430\u043a", "\u00a77+1.8 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0437\u0430\u043c\u0435\u0434\u043b\u0435\u043d\u0438\u0435 \u043d\u0430 2 \u0441\u0435\u043a.", 272, 650, 1.8, 0.0, false, "\u0417\u0430\u043c\u0435\u0434\u043b\u0435\u043d\u0438\u0435"), new Gear("iron_fang", "\u00a7b\u0416\u0435\u043b\u0435\u0437\u043d\u044b\u0439 \u043a\u043b\u044b\u043a", "\u00a77+2.5 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0432\u0430\u043c\u043f\u0438\u0440\u0438\u0437\u043c 8%", 267, 1400, 2.5, 0.0, false, "\u0412\u0430\u043c\u043f\u0438\u0440\u0438\u0437\u043c"), new Gear("gold_dagger", "\u00a76\u0417\u043e\u043b\u043e\u0442\u043e\u0439 \u043a\u0438\u043d\u0436\u0430\u043b", "\u00a77+2.2 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0441\u043a\u043e\u0440\u043e\u0441\u0442\u044c \u043d\u0430 2 \u0441\u0435\u043a.", 283, 1900, 2.2, 0.0, false, "\u0423\u0441\u043a\u043e\u0440\u0435\u043d\u0438\u0435"), new Gear("diamond_edge", "\u00a7d\u0410\u043b\u043c\u0430\u0437\u043d\u044b\u0439 \u0440\u0430\u0437\u0440\u0435\u0437", "\u00a77+3.5 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0441\u043b\u0430\u0431\u043e\u0441\u0442\u044c \u043d\u0430 3 \u0441\u0435\u043a.", 276, 4500, 3.5, 0.0, false, "\u041e\u0441\u043b\u0430\u0431\u043b\u0435\u043d\u0438\u0435"), new Gear("war_axe", "\u00a7c\u0422\u043e\u043f\u043e\u0440 \u0431\u0435\u0440\u0441\u0435\u0440\u043a\u0430", "\u00a77+4 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u043f\u043e\u0434\u0436\u043e\u0433 \u043d\u0430 2 \u0441\u0435\u043a.", 258, 5200, 4.0, 0.0, false, "\u041f\u043e\u0434\u0436\u043e\u0433"), new Gear("hunter_bow", "\u00a7a\u041b\u0443\u043a \u043e\u0445\u043e\u0442\u043d\u0438\u043a\u0430", "\u00a77+2 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0437\u0430\u043c\u0435\u0434\u043b\u0435\u043d\u0438\u0435 \u043d\u0430 2 \u0441\u0435\u043a.", 261, 3200, 2.0, 0.0, false, "\u041e\u0445\u043e\u0442\u043d\u0438\u0447\u044c\u044f \u043b\u043e\u0432\u0443\u0448\u043a\u0430"), new Gear("arcane_staff", "\u00a75\u041f\u043e\u0441\u043e\u0445 \u0438\u0441\u043a\u0440", "\u00a77+3 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u043e\u0442\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435 \u043d\u0430 3 \u0441\u0435\u043a.", 369, 6000, 3.0, 0.0, false, "\u041c\u0430\u0433\u0438\u0447\u0435\u0441\u043a\u043e\u0435 \u043e\u0442\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435"),
        new Gear("assassin_dagger", "\u00a75\u041a\u0438\u043d\u0436\u0430\u043b \u0430\u0441\u0441\u0430\u0441\u0438\u043d\u0430", "\u00a77+1.8 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0443\u0441\u043a\u043e\u0440\u0435\u043d\u0438\u0435 2 \u0441\u0435\u043a.", 283, 450000, 1.8, 0.0, false, "\u0422\u0435\u043d\u0435\u0432\u043e\u0439 \u0440\u044b\u0432\u043e\u043a"),
        new Gear("blood_blade", "\u00a7c\u041a\u0440\u043e\u0432\u0430\u0432\u044b\u0439 \u043a\u043b\u0438\u043d\u043e\u043a", "\u00a77+2.8 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 10%", 267, 480000, 2.8, 0.0, false, "\u041a\u0440\u043e\u0432\u043e\u0435 \u043f\u043e\u0433\u043b\u043e\u0449\u0435\u043d\u0438\u0435"),
        new Gear("frost_sword", "\u00a7b\u041b\u0435\u0434\u044f\u043d\u043e\u0439 \u043c\u0435\u0447", "\u00a77+2.4 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0437\u0430\u043c\u0435\u0434\u043b\u0435\u043d\u0438\u0435 2 \u0441\u0435\u043a.", 276, 500000, 2.4, 0.0, false, "\u041b\u0435\u0434\u044f\u043d\u043e\u0439 \u0443\u0434\u0430\u0440"),
        new Gear("thunder_hammer", "\u00a7e\u041c\u043e\u043b\u043e\u0442 \u0433\u0440\u043e\u043c\u0430", "\u00a77+3.2 \u0443\u0440\u043e\u043d\u0430 \u00b7 \u0441\u043b\u0430\u0431\u043e\u0441\u0442\u044c 2 \u0441\u0435\u043a.", 258, 550000, 3.2, 0.0, false, "\u0413\u0440\u043e\u043c\u043e\u0432\u043e\u0439 \u0443\u0434\u0430\u0440")
    );
    static final List<Gear> ARMOR = List.of(new Gear("scout", "\u00a77\u041a\u043e\u043c\u043f\u043b\u0435\u043a\u0442 \u0440\u0430\u0437\u0432\u0435\u0434\u0447\u0438\u043a\u0430", "\u00a77\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u0431\u0440\u043e\u043d\u044f \u00b7 3% \u0437\u0430\u0449\u0438\u0442\u044b \u0437\u0430 \u0447\u0430\u0441\u0442\u044c \u00b7 \u043f\u043e\u043b\u043d\u044b\u0439 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442: +4%", 310, 900, 0.0, 0.03, true, "\u0411\u0430\u0437\u043e\u0432\u0430\u044f \u0437\u0430\u0449\u0438\u0442\u0430"), new Gear("guard", "\u00a7f\u041a\u043e\u043c\u043f\u043b\u0435\u043a\u0442 \u0441\u0442\u0440\u0430\u0436\u0430", "\u00a77\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u0431\u0440\u043e\u043d\u044f \u00b7 4% \u0437\u0430\u0449\u0438\u0442\u044b \u0437\u0430 \u0447\u0430\u0441\u0442\u044c \u00b7 \u043f\u043e\u043b\u043d\u044b\u0439 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442: +5%", 310, 2600, 0.0, 0.04, true, "\u0423\u0441\u0438\u043b\u0435\u043d\u043d\u0430\u044f \u0437\u0430\u0449\u0438\u0442\u0430"), new Gear("knight", "\u00a7b\u041a\u043e\u043c\u043f\u043b\u0435\u043a\u0442 \u0440\u044b\u0446\u0430\u0440\u044f", "\u00a77\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u0431\u0440\u043e\u043d\u044f \u00b7 5% \u0437\u0430\u0449\u0438\u0442\u044b \u0437\u0430 \u0447\u0430\u0441\u0442\u044c \u00b7 \u043f\u043e\u043b\u043d\u044b\u0439 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442: +6%", 310, 5200, 0.0, 0.05, true, "\u0420\u044b\u0446\u0430\u0440\u0441\u043a\u0430\u044f \u0437\u0430\u0449\u0438\u0442\u0430"), new Gear("raider", "\u00a76\u041a\u043e\u043c\u043f\u043b\u0435\u043a\u0442 \u043d\u0430\u043b\u0451\u0442\u0447\u0438\u043a\u0430", "\u00a77\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u0431\u0440\u043e\u043d\u044f \u00b7 6% \u0437\u0430\u0449\u0438\u0442\u044b \u0437\u0430 \u0447\u0430\u0441\u0442\u044c \u00b7 \u043f\u043e\u043b\u043d\u044b\u0439 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442: +7%", 310, 6800, 0.0, 0.06, true, "\u0417\u0430\u0449\u0438\u0442\u0430 \u043d\u0430\u043b\u0451\u0442\u0447\u0438\u043a\u0430"), new Gear("dragon", "\u00a7d\u041a\u043e\u043c\u043f\u043b\u0435\u043a\u0442 \u0434\u0440\u0430\u043a\u043e\u043d\u0430", "\u00a77\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u0431\u0440\u043e\u043d\u044f \u00b7 7% \u0437\u0430\u0449\u0438\u0442\u044b \u0437\u0430 \u0447\u0430\u0441\u0442\u044c \u00b7 \u043f\u043e\u043b\u043d\u044b\u0439 \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442: +8%", 310, 12500, 0.0, 0.07, true, "\u0414\u0440\u0430\u043a\u043e\u043d\u044c\u044f \u0437\u0430\u0449\u0438\u0442\u0430"));
    private static final List<Gear> MINING_TOOLS = List.of(new Gear("stone_pickaxe", "\u00a77\u041a\u0430\u043c\u0435\u043d\u043d\u0430\u044f \u043a\u0438\u0440\u043a\u0430", "\u00a77\u0414\u043b\u044f \u0434\u043e\u0431\u044b\u0447\u0438 \u043a\u0430\u043c\u043d\u044f \u0438 \u0440\u0443\u0434\u044b", 274, 180, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("iron_pickaxe", "\u00a7f\u0416\u0435\u043b\u0435\u0437\u043d\u0430\u044f \u043a\u0438\u0440\u043a\u0430", "\u00a77\u041f\u0440\u043e\u0447\u043d\u0430\u044f \u043a\u0438\u0440\u043a\u0430 \u0434\u043b\u044f \u0448\u0430\u0445\u0442\u044b", 257, 650, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("diamond_pickaxe", "\u00a7b\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u043a\u0438\u0440\u043a\u0430", "\u00a77\u0411\u044b\u0441\u0442\u0440\u0430\u044f \u043a\u0438\u0440\u043a\u0430 \u0434\u043b\u044f \u0448\u0430\u0445\u0442\u044b", 278, 2400, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"));
    private static final List<Gear> WOOD_TOOLS = List.of(new Gear("stone_axe", "\u00a77\u041a\u0430\u043c\u0435\u043d\u043d\u044b\u0439 \u0442\u043e\u043f\u043e\u0440", "\u00a77\u0414\u043b\u044f \u0440\u0443\u0431\u043a\u0438 \u0434\u0435\u0440\u0435\u0432\u044c\u0435\u0432", 275, 180, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("iron_axe", "\u00a7f\u0416\u0435\u043b\u0435\u0437\u043d\u044b\u0439 \u0442\u043e\u043f\u043e\u0440", "\u00a77\u041f\u0440\u043e\u0447\u043d\u044b\u0439 \u0442\u043e\u043f\u043e\u0440 \u043b\u0435\u0441\u043e\u0440\u0443\u0431\u0430", 258, 650, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("diamond_axe", "\u00a7b\u0410\u043b\u043c\u0430\u0437\u043d\u044b\u0439 \u0442\u043e\u043f\u043e\u0440", "\u00a77\u0411\u044b\u0441\u0442\u0440\u044b\u0439 \u0442\u043e\u043f\u043e\u0440 \u043b\u0435\u0441\u043e\u0440\u0443\u0431\u0430", 279, 2400, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"));
    private static final List<Gear> DIGGING_TOOLS = List.of(new Gear("stone_shovel", "\u00a77\u041a\u0430\u043c\u0435\u043d\u043d\u0430\u044f \u043b\u043e\u043f\u0430\u0442\u0430", "\u00a77\u0414\u043b\u044f \u0437\u0435\u043c\u043b\u0438, \u043f\u0435\u0441\u043a\u0430 \u0438 \u0433\u0440\u0430\u0432\u0438\u044f", 273, 120, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("iron_shovel", "\u00a7f\u0416\u0435\u043b\u0435\u0437\u043d\u0430\u044f \u043b\u043e\u043f\u0430\u0442\u0430", "\u00a77\u041f\u0440\u043e\u0447\u043d\u0430\u044f \u043b\u043e\u043f\u0430\u0442\u0430", 256, 450, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("diamond_shovel", "\u00a7b\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u043b\u043e\u043f\u0430\u0442\u0430", "\u00a77\u0411\u044b\u0441\u0442\u0440\u0430\u044f \u043b\u043e\u043f\u0430\u0442\u0430", 277, 1600, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"));
    private static final List<Gear> FARM_TOOLS = List.of(new Gear("iron_hoe", "\u00a7f\u0416\u0435\u043b\u0435\u0437\u043d\u0430\u044f \u043c\u043e\u0442\u044b\u0433\u0430", "\u00a77\u0414\u043b\u044f \u043e\u0431\u0440\u0430\u0431\u043e\u0442\u043a\u0438 \u0433\u0440\u044f\u0434\u043e\u043a", 292, 400, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("diamond_hoe", "\u00a7b\u0410\u043b\u043c\u0430\u0437\u043d\u0430\u044f \u043c\u043e\u0442\u044b\u0433\u0430", "\u00a77\u041f\u0440\u043e\u0447\u043d\u0430\u044f \u043c\u043e\u0442\u044b\u0433\u0430 \u0434\u043b\u044f \u0444\u0435\u0440\u043c\u044b", 293, 1200, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"));
    private static final List<Gear> UTILITY_TOOLS = List.of(new Gear("shears", "\u00a7f\u041d\u043e\u0436\u043d\u0438\u0446\u044b", "\u00a77\u0414\u043b\u044f \u0448\u0435\u0440\u0441\u0442\u0438 \u0438 \u043b\u0438\u0441\u0442\u0432\u044b", 359, 300, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("fishing_rod", "\u00a7b\u0423\u0434\u043e\u0447\u043a\u0430", "\u00a77\u0414\u043b\u044f \u0440\u044b\u0431\u0430\u043b\u043a\u0438", 346, 350, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"), new Gear("flint_steel", "\u00a76\u041e\u0433\u043d\u0438\u0432\u043e", "\u00a77\u0414\u043b\u044f \u0440\u043e\u0437\u0436\u0438\u0433\u0430 \u043e\u0433\u043d\u044f", 259, 250, 0.0, 0.0, false, "\u0418\u043d\u0441\u0442\u0440\u0443\u043c\u0435\u043d\u0442"));
    private final NEXORASurvival plugin;

    static List<Gear> tools() {
        ArrayList<Gear> all = new ArrayList<Gear>();
        all.addAll(MINING_TOOLS);
        all.addAll(WOOD_TOOLS);
        all.addAll(DIGGING_TOOLS);
        all.addAll(FARM_TOOLS);
        all.addAll(UTILITY_TOOLS);
        return all;
    }

    static Gear lookup(String id) {
        if (id == null || id.isBlank()) return null;
        for (Gear gear : WEAPONS) if (gear.id().equalsIgnoreCase(id)) return gear;
        for (Gear gear : ARMOR) if (gear.id().equalsIgnoreCase(id)) return gear;
        for (Gear gear : tools()) if (gear.id().equalsIgnoreCase(id)) return gear;
        return null;
    }

    GearModule(NEXORASurvival plugin) {
        this.plugin = plugin;
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        if (!command.equals("gear")) {
            return false;
        }
        if (!NEXORASurvival.isAdmin(sender)) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
            return true;
        }
        if (args.length < 3 || !args[0].equalsIgnoreCase("give")) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7e/gear give <\u0438\u0433\u0440\u043e\u043a> <id>");
            return true;
        }
        Player target = this.plugin.getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d.");
            return true;
        }
        Gear gear = this.find(args[2]);
        if (gear == null) {
            sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7c\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u044b\u0439 ID \u044d\u043a\u0438\u043f\u0438\u0440\u043e\u0432\u043a\u0438.");
            return true;
        }
        this.deliver(target, gear);
        sender.sendMessage("\u00a76\u2726 NEXORA \u00a78\u00bb \u00a7a\u0412\u044b\u0434\u0430\u043d\u043e: " + gear.name());
        return true;
    }

    private Gear find(String id) {
        for (Gear gear : WEAPONS) {
            if (!gear.id().equalsIgnoreCase(id)) continue;
            return gear;
        }
        for (Gear gear : ARMOR) {
            if (!gear.id().equalsIgnoreCase(id)) continue;
            return gear;
        }
        for (List list : List.of(MINING_TOOLS, WOOD_TOOLS, DIGGING_TOOLS, FARM_TOOLS, UTILITY_TOOLS)) {
            for (Object rawGear : list) {
                Gear gear = (Gear) rawGear;
                if (!gear.id().equalsIgnoreCase(id)) continue;
                return gear;
            }
        }
        return null;
    }

    private void deliver(Player player, Gear gear) {
        for (Item item : GearModule.createItems(gear)) {
            if (player.getInventory().canAddItem(item)) {
                player.getInventory().addItem(new Item[]{item});
                continue;
            }
            player.getLevel().dropItem((Vector3)player, item);
        }
    }

    static List<Item> createItems(Gear gear) {
        ArrayList<Item> result = new ArrayList<Item>();
        if (!gear.armorSet()) {
            Item item = Item.get((int)gear.itemId());
            item.setCount(1);
            item.setCustomName(gear.name());
            item.setLore(new String[]{"\u00a77" + gear.description(), "\u00a77\u0421\u043f\u043e\u0441\u043e\u0431\u043d\u043e\u0441\u0442\u044c: " + gear.perkDescription(), MARKER + gear.id()});
            result.add(item);
            return result;
        }
        int[] ids = new int[]{310, 311, 312, 313};
        String[] names = new String[]{"\u0428\u043b\u0435\u043c", "\u041d\u0430\u0433\u0440\u0443\u0434\u043d\u0438\u043a", "\u041f\u043e\u043d\u043e\u0436\u0438", "\u0411\u043e\u0442\u0438\u043d\u043a\u0438"};
        for (int i = 0; i < ids.length; ++i) {
            Item item = Item.get((int)ids[i]);
            item.setCount(1);
            item.setCustomName(gear.name() + " \u00a78\u00b7 " + names[i]);
            item.setLore(new String[]{gear.description(), "\u00a77\u0411\u043e\u043d\u0443\u0441 \u043f\u043e\u043b\u043d\u043e\u0433\u043e \u043a\u043e\u043c\u043f\u043b\u0435\u043a\u0442\u0430 \u0432\u043a\u043b\u044e\u0447\u0451\u043d \u043f\u0440\u0438 4/4.", MARKER + gear.id()});
            result.add(item);
        }
        return result;
    }

    private String marker(Item item) {
        if (item == null || item.isNull()) {
            return "";
        }
        for (String line : item.getLore()) {
            if (line == null || !line.startsWith(MARKER)) continue;
            return line.substring(MARKER.length());
        }
        return "";
    }

    @EventHandler(ignoreCancelled=true)
    public void onWeaponHit(EntityDamageByEntityEvent event) {
        Entity entity = event.getDamager();
        if (!(entity instanceof Player)) {
            return;
        }
        Player player = (Player)entity;
        String id = this.marker(player.getInventory().getItemInHand());
        Gear gear = this.find(id);
        if (gear == null || gear.armorSet() || event.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }
        event.setDamage(event.getDamage() + (float)gear.damageBonus());
        Entity target = event.getEntity();
        switch (id) {
            case "rust_blade": 
            case "arcane_staff": {
                target.addEffect(Effect.getEffect((int)19).setDuration(id.equals("rust_blade") ? 40 : 60).setAmplifier(0));
                break;
            }
            case "stone_cleaver": 
            case "hunter_bow": {
                target.addEffect(Effect.getEffect((int)2).setDuration(40).setAmplifier(0));
                break;
            }
            case "iron_fang": {
                player.setHealth(Math.min((float)player.getMaxHealth(), player.getHealth() + (float)((double)event.getDamage() * 0.08)));
                break;
            }
            case "gold_dagger": {
                player.addEffect(Effect.getEffect((int)1).setDuration(40).setAmplifier(0));
                break;
            }
            case "diamond_edge": {
                target.addEffect(Effect.getEffect((int)18).setDuration(60).setAmplifier(0));
                break;
            }
            case "war_axe": {
                target.setOnFire(2);
                break;
            }
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onArmorHit(EntityDamageEvent event) {
        String[] setIds;
        Player player;
        block21: {
            block20: {
                Entity entity = event.getEntity();
                if (!(entity instanceof Player)) break block20;
                player = (Player)entity;
                if (event.canBeReducedByArmor()) break block21;
            }
            return;
        }
        for (String setId : setIds = new String[]{"scout", "guard", "knight", "raider", "dragon"}) {
            int count = 0;
            Gear set = this.find(setId);
            for (Item piece : player.getInventory().getArmorContents()) {
                if (!setId.equals(this.marker(piece))) continue;
                ++count;
            }
            if (count == 0) continue;
            double reduction = (double)count * set.defensePerPiece();
            if (count == 4) {
                reduction += (switch (setId) {
                    case "scout" -> 0.04;
                    case "guard" -> 0.05;
                    case "knight" -> 0.06;
                    case "raider" -> 0.07;
                    case "dragon" -> 0.08;
                    default -> 0.0;
                });
            }
            reduction = Math.min(0.45, reduction);
            float armorModifier = event.getDamage(EntityDamageEvent.DamageModifier.ARMOR);
            float base = event.getDamage(EntityDamageEvent.DamageModifier.BASE);
            event.setDamage(armorModifier - (float)((double)base * reduction), EntityDamageEvent.DamageModifier.ARMOR);
            break;
        }
    }

    record Gear(String id, String name, String description, int itemId, int price, double damageBonus, double defensePerPiece, boolean armorSet, String perkDescription) {
    }
}

