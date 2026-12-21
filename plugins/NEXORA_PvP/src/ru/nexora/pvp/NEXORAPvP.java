package ru.nexora.pvp;

import cn.nukkit.Player;
import cn.nukkit.event.Listener;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class NEXORAPvP extends PluginBase {
    static final String PREFIX = "§d✦ NEXORA PvP §8» §r";
    private CombatModule combat;
    private NewbieProtectionModule newbieProtection;
    private PearlModule pearls;
    private ItemCooldownModule itemCooldowns;
    private KitModule kits;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().error("Не удалось создать папку NEXORA_PvP.");
            getServer().getPluginManager().disablePlugin((Plugin) this);
            return;
        }
        saveDefaultConfig();
        ensureKitNames();
        newbieProtection = new NewbieProtectionModule(this);
        combat = new CombatModule(this);
        pearls = new PearlModule(this);
        itemCooldowns = new ItemCooldownModule(this);
        kits = new KitModule(this);
        for (Listener listener : new Listener[]{newbieProtection, combat, pearls, itemCooldowns, kits}) {
            getServer().getPluginManager().registerEvents(listener, (Plugin) this);
        }
        getServer().getScheduler().scheduleRepeatingTask((Plugin) this, combat::tick, 20);
        getServer().getScheduler().scheduleRepeatingTask((Plugin) this, pearls::tick, 20);
        getServer().getScheduler().scheduleRepeatingTask((Plugin) this, combat::flush, 1200);
        getLogger().info("NEXORA_PvP включён: защита новичков на 15 минут, боевой режим, защита от выхода, статистика, КД жемчуга и PvP-киты.");
    }

    @Override
    public boolean onCommand(cn.nukkit.command.CommandSender sender, cn.nukkit.command.Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("kit") || command.getName().equalsIgnoreCase("kits")) {
            return kits != null && kits.handleCommand(sender, args);
        }
        return false;
    }

    /** Public kit API used by NEXORA_Menus. */
    public List<Map<String, Object>> menuKits(Player player) {
        return kits == null ? null : kits.menuRows(player);
    }

    public List<Item> menuKitItems(String id) {
        return kits == null ? null : kits.menuItems(id);
    }

    public boolean menuClaimKit(Player player, String id) {
        return kits != null && kits.claim(player, id);
    }

    /** Public API used by NEXORA_Cases; case prizes do not consume the normal kit cooldown. */
    public boolean giveCaseKit(Player player, String id) {
        if (kits == null || id == null) return false;
        String normalized = id.trim().toLowerCase(java.util.Locale.ROOT);
        normalized = switch (normalized) {
            case "nova" -> "vip";
            case "pulse" -> "premium";
            case "vortex" -> "creative";
            case "eclipse" -> "king";
            case "astral" -> "phoenix";
            case "phantom" -> "griefer";
            case "sovereign" -> "magister";
            case "infinity" -> "creator";
            default -> normalized;
        };
        return kits.giveFromCase(player, normalized);
    }

    /** Public combat-state API used by Survival teleport protection and HUD integrations. */
    public boolean isInCombat(UUID playerId) {
        return combat != null && combat.isTagged(playerId);
    }

    public int getKills(UUID playerId) {
        return combat == null ? 0 : combat.kills(playerId);
    }

    public int getDeaths(UUID playerId) {
        return combat == null ? 0 : combat.deaths(playerId);
    }

    public int getCombatSeconds(UUID playerId) {
        return combat == null ? 0 : combat.combatSeconds(playerId);
    }

    private void ensureKitNames() {
        String[] ids = {"nova", "pulse", "vortex", "eclipse", "astral", "phantom", "sovereign", "infinity"};
        String[] names = {"§8[§aВИП§8]", "§8[§bПРЕМИУМ§8]", "§8[§dКРЕАТИВ§8]", "§8[§6КОРОЛЬ§8]",
            "§8[§cФЕНИКС§8]", "§8[§4ГРИФЕР§8]", "§8[§5МАГИСТР§8]", "§8[§eСОЗДАТЕЛЬ§8]"};
        boolean changed = false;
        for (int i = 0; i < ids.length; i++) {
            String path = "kits." + ids[i] + ".name";
            if (!names[i].equals(getConfig().getString(path, ""))) {
                getConfig().set(path, names[i]);
                changed = true;
            }
        }
        if (changed) {
            saveConfig();
            getLogger().info("Названия PvP-китов обновлены под новые привилегии.");
        }
    }

    @Override
    public void onDisable() {
        if (kits != null) kits.close();
        if (newbieProtection != null) newbieProtection.flush();
        if (combat != null) {
            combat.close();
            combat.flush();
        }
    }
}
