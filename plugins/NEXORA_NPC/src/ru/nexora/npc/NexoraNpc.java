package ru.nexora.npc;

import cn.nukkit.Player;
import cn.nukkit.Server;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.EntityHuman;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.event.player.PlayerInteractEntityEvent;
import cn.nukkit.level.Level;
import cn.nukkit.level.format.FullChunk;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.nbt.tag.DoubleTag;
import cn.nukkit.nbt.tag.FloatTag;
import cn.nukkit.nbt.tag.ListTag;
import cn.nukkit.entity.data.Skin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/** Player-like NPC merchants. Click one and it runs a command (a menu of another NEXORA plugin) as the player. */
public final class NexoraNpc extends PluginBase implements Listener {

    private static final String TAG = "nxnpc";
    private static final String[] BUILTIN_SKINS = {"donate.png", "shop.png", "teleporter.png", "cases.png",
            "auction.png", "quests.png", "arena.png", "kits.png", "farmer_v2.png"};

    /** One saved NPC. */
    private static final class Npc {
        String id, type, title, subtitle, command, skinFile, world;
        double x, y, z, yaw;
        EntityHuman entity;
    }

    private final Map<String, Npc> npcs = new LinkedHashMap<>();
    private final Map<String, Skin> skinCache = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();
    private Config data;
    private FarmerQuests farmerQuests;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateFarmerSkin();
        ensureBuiltInTypes();
        for (String s : BUILTIN_SKINS) saveResource("skins/" + s, false);
        loadAll();
        farmerQuests = new FarmerQuests(this);
        getServer().getPluginManager().registerEvents(this, this);
        // Respawn NPCs that were lost (restart, chunk unload, crash) and keep their heads turned to players.
        getServer().getScheduler().scheduleDelayedRepeatingTask(this, this::keepAlive, 40, 100);
        getServer().getScheduler().scheduleDelayedRepeatingTask(this, this::lookAround, 40, 5);
        getLogger().info("NPC: " + npcs.size() + " шт.");
    }

    @Override
    public void onDisable() {
        for (Npc n : npcs.values()) despawn(n);
    }


    /** Public bridge used by NEXORA_Menus to render and process the farmer chest GUI. */
    public java.util.List<java.util.Map<String, Object>> farmerMenuRows(Player player) {
        return farmerQuests == null ? java.util.Collections.emptyList() : farmerQuests.menuRows(player);
    }

    public String farmerMenuLast(Player player) {
        return farmerQuests == null ? "" : farmerQuests.lastResult(player);
    }

    public int farmerMenuCompleted(Player player) {
        return farmerQuests == null ? 0 : farmerQuests.menuCompleted(player);
    }

    public boolean farmerMenuClaim(Player player, String questId) {
        return farmerQuests != null && farmerQuests.menuClaim(player, questId);
    }

    // ---------- storage ----------

    /**
     * Existing installations keep their old config.yml. Add every missing built-in
     * type without overwriting settings that the server owner already customized.
     */
    private void ensureBuiltInTypes() {
        addTypeIfMissing("dshop", "&d&lДОНАТ-ШОП", "&7Скины, сферы, талисманы", "dshop", "donate.png");
        addTypeIfMissing("shop", "&9&lМАГАЗИН", "&7Блоки и расходники", "menu shop", "shop.png");
        addTypeIfMissing("teleporter", "&b&lТЕЛЕПОРТЕР", "&7Варпы и телепорты", "menu warps", "teleporter.png");
        addTypeIfMissing("cases", "&6&lКЕЙСЫ", "&7Открой и испытай удачу", "cases", "cases.png");
        addTypeIfMissing("auction", "&e&lАУКЦИОН", "&7Покупка и продажа между игроками", "ah", "auction.png");
        addTypeIfMissing("quests", "&2&lЗАДАНИЯ", "&7Выполняй и получай награды", "quests", "quests.png");
        addTypeIfMissing("arena", "&c&lАРЕНА", "&7Сражения с игроками", "arena", "arena.png");
        addTypeIfMissing("farmer", "&a&lФЕРМЕР", "&7Одноразовые задания за урожай", "farmer", "farmer_v2.png");
        addTypeIfMissing("kits", "&6&lНАБОРЫ", "&7Стартовые и ежедневные киты", "kit", "kits.png");
        getConfig().remove("types.seller"); // Seller NPC belongs only to NEXORA_Seller; remove old type from existing configs.
        getConfig().set("types.seller", null); // старый встроенный NPC скупщика больше не создаётся этим плагином
        saveConfig();
    }

    private void migrateFarmerSkin() {
        if ("farmer.png".equals(getConfig().getString("types.farmer.skin", ""))) {
            getConfig().set("types.farmer.skin", "farmer_v2.png");
        }
        if ("menu farmer".equals(getConfig().getString("types.farmer.command", ""))) {
            getConfig().set("types.farmer.command", "farmer");
        }
    }

    private void addTypeIfMissing(String type, String title, String subtitle, String command, String skin) {
        ConfigSection section = getConfig().getSection("types." + type);
        if (section != null && !section.isEmpty()) return;
        String path = "types." + type + ".";
        getConfig().set(path + "title", title);
        getConfig().set(path + "subtitle", subtitle);
        getConfig().set(path + "command", command);
        getConfig().set(path + "skin", skin);
        getLogger().info("Добавлен отсутствующий тип NPC: " + type);
    }

    private void loadAll() {
        for (Npc n : npcs.values()) despawn(n);
        npcs.clear();
        skinCache.clear();
        reloadConfig();
        data = new Config(new File(getDataFolder(), "npcs.yml"), Config.YAML);
        ConfigSection root = data.getSection("npcs");
        boolean removedSellerNpc = false;
        for (String id : root.getKeys(false)) {
            ConfigSection s = root.getSection(id);
            Npc n = new Npc();
            n.id = id;
            n.type = s.getString("type", "");
            n.title = s.getString("title", "");
            n.subtitle = s.getString("subtitle", "");
            n.command = s.getString("command", "");
            if (n.type.equalsIgnoreCase("seller") || n.command.equalsIgnoreCase("seller") || n.command.equalsIgnoreCase("sell")) {
                data.remove("npcs." + id);
                removedSellerNpc = true;
                continue;
            }
            if (n.command.equals("menu farmer")) n.command = "farmer"; // farmer quests are now a separate plugin
            n.skinFile = s.getString("skin", "donate.png");
            if (n.skinFile.equals("farmer.png")) n.skinFile = "farmer_v2.png"; // the old farmer skin file was broken
            n.world = s.getString("world", "");
            n.x = s.getDouble("x"); n.y = s.getDouble("y"); n.z = s.getDouble("z");
            n.yaw = s.getDouble("yaw");
            npcs.put(id, n);
        }
        if (removedSellerNpc) {
            data.save();
            getLogger().info("Удалены старые NPC скупщика: теперь скупщик находится только в NEXORA_Seller.");
        }
    }

    private void save(Npc n) {
        String p = "npcs." + n.id + ".";
        data.set(p + "type", n.type);
        data.set(p + "title", n.title);
        data.set(p + "subtitle", n.subtitle);
        data.set(p + "command", n.command);
        data.set(p + "skin", n.skinFile);
        data.set(p + "world", n.world);
        data.set(p + "x", n.x); data.set(p + "y", n.y); data.set(p + "z", n.z);
        data.set(p + "yaw", n.yaw);
        data.save();
    }

    // ---------- spawning ----------

    private static String color(String s) {
        return s == null ? "" : s.replace('&', '§');
    }

    private Skin skin(String file) {
        return skinCache.computeIfAbsent(file, f -> {
            try {
                File img = new File(new File(getDataFolder(), "skins"), f);
                BufferedImage bi = ImageIO.read(img);
                Skin skin = new Skin();
                skin.setSkinData(bi);
                skin.setSkinId("nexora_npc_" + f);
                skin.setTrusted(true);
                return skin;
            } catch (Exception e) {
                getLogger().warning("Не удалось загрузить скин " + f + ": " + e.getMessage());
                return null;
            }
        });
    }

    private void despawn(Npc n) {
        if (n.entity != null) {
            try { n.entity.close(); } catch (Exception ignored) { }
            n.entity = null;
        }
    }

    private void spawn(Npc n) {
        Level level = getServer().getLevelByName(n.world);
        Skin skin = skin(n.skinFile);
        if (level == null || skin == null) return;
        FullChunk chunk = level.getChunk((int) Math.floor(n.x) >> 4, (int) Math.floor(n.z) >> 4, true);
        if (chunk == null) return;
        // Remove leftovers of this NPC that the world saved with the chunk.
        for (Entity e : chunk.getEntities().values()) {
            if (e instanceof EntityHuman && e.namedTag != null && n.id.equals(e.namedTag.getString(TAG))) e.close();
        }
        CompoundTag nbt = new CompoundTag()
                .putList(new ListTag<DoubleTag>("Pos")
                        .add(new DoubleTag("", n.x)).add(new DoubleTag("", n.y)).add(new DoubleTag("", n.z)))
                .putList(new ListTag<DoubleTag>("Motion")
                        .add(new DoubleTag("", 0)).add(new DoubleTag("", 0)).add(new DoubleTag("", 0)))
                .putList(new ListTag<FloatTag>("Rotation")
                        .add(new FloatTag("", (float) n.yaw)).add(new FloatTag("", 0)))
                .putString(TAG, n.id)
                .putCompound("Skin", new CompoundTag()
                        .putByteArray("Data", skin.getSkinData().data)
                        .putString("ModelId", skin.getSkinId()));
        EntityHuman human = new EntityHuman(chunk, nbt);
        human.setSkin(skin);
        human.setNameTag(color(n.title) + (n.subtitle.isEmpty() ? "" : "\n" + color(n.subtitle)));
        human.setNameTagVisible(true);
        human.setNameTagAlwaysVisible(true);
        human.setImmobile(true);
        human.spawnToAll();
        n.entity = human;
    }

    private void keepAlive() {
        for (Npc n : npcs.values()) {
            if (n.entity == null || n.entity.closed || !n.entity.isAlive()) {
                n.entity = null;
                try { spawn(n); } catch (Exception e) { getLogger().warning("NPC " + n.id + ": " + e); }
            }
        }
    }

    private void lookAround() {
        if (!getConfig().getBoolean("look-at-players", true)) return;
        double r = getConfig().getDouble("look-radius", 6.0);
        for (Npc n : npcs.values()) {
            EntityHuman e = n.entity;
            if (e == null || e.closed) continue;
            Player near = null;
            double best = r * r;
            for (Player p : e.getLevel().getPlayers().values()) {
                double d = p.distanceSquared(e);
                if (d < best) { best = d; near = p; }
            }
            if (near == null) continue;
            double dx = near.x - e.x, dz = near.z - e.z, dy = (near.y + near.getEyeHeight()) - (e.y + e.getEyeHeight());
            double yaw = Math.toDegrees(Math.atan2(-dx, dz));
            double pitch = Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            e.setRotation(yaw, pitch);
            e.updateMovement();
        }
    }

    // ---------- clicks ----------

    private Npc byEntity(Entity e) {
        for (Npc n : npcs.values()) if (n.entity == e) return n;
        return null;
    }

    private void click(Player p, Npc n) {
        long now = System.currentTimeMillis();
        long cd = getConfig().getInt("click-cooldown-ms", 600);
        Long last = lastClick.get(p.getUniqueId());
        if (last != null && now - last < cd) return;
        lastClick.put(p.getUniqueId(), now);
        if (!n.command.isBlank()) {
            getServer().dispatchCommand(p, n.command);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onHit(EntityDamageEvent ev) {
        Npc n = byEntity(ev.getEntity());
        if (n == null) return;
        ev.setCancelled(true);
        if (ev instanceof EntityDamageByEntityEvent by && by.getDamager() instanceof Player p) click(p, n);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = false)
    public void onInteract(PlayerInteractEntityEvent ev) {
        Npc n = byEntity(ev.getEntity());
        if (n == null) return;
        ev.setCancelled(true);
        click(ev.getPlayer(), n);
    }

    @EventHandler
    public void onQuit(cn.nukkit.event.player.PlayerQuitEvent ev) {
        lastClick.remove(ev.getPlayer().getUniqueId());
    }

    // ---------- commands ----------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] a) {
        if (command.getName().equalsIgnoreCase("farmerdeliver")) {
            if (!(sender instanceof Player player) || a.length < 1) return true;
            if (farmerQuests != null) farmerQuests.deliver(player, a[0]);
            return true;
        }
        if (command.getName().equalsIgnoreCase("farmerquests")) {
            if (!(sender instanceof Player player)) { sender.sendMessage("Только для игрока."); return true; }
            // Keep the legacy command, but route it to the new chest GUI.
            getServer().dispatchCommand(player, "farmer");
            return true;
        }
        if (!sender.hasPermission("nexora.npc.admin")) {
            sender.sendMessage("§cНет прав.");
            return true;
        }
        String sub = a.length == 0 ? "help" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Только для игрока."); return true; }
                if (a.length < 3) { sender.sendMessage("§e/npc create <id> <" + String.join("|", types()) + ">"); return true; }
                String id = a[1].toLowerCase(Locale.ROOT);
                if (npcs.containsKey(id)) { sender.sendMessage("§cNPC с таким id уже есть."); return true; }
                ConfigSection t = getConfig().getSection("types." + a[2].toLowerCase(Locale.ROOT));
                if (t.isEmpty()) { sender.sendMessage("§cТакого типа нет. Типы: " + String.join(", ", types())); return true; }
                Npc n = new Npc();
                n.id = id;
                n.type = a[2].toLowerCase(Locale.ROOT);
                n.title = t.getString("title");
                n.subtitle = t.getString("subtitle", "");
                n.command = t.getString("command", "");
                n.skinFile = t.getString("skin", "donate.png");
                place(n, p);
                npcs.put(id, n);
                save(n);
                spawn(n);
                sender.sendMessage("§a✔ NPC §f" + id + " §aсоздан на твоём месте.");
            }
            case "remove" -> {
                Npc n = need(sender, a);
                if (n == null) return true;
                despawn(n);
                npcs.remove(n.id);
                data.remove("npcs." + n.id);
                data.save();
                sender.sendMessage("§a✔ NPC удалён.");
            }
            case "move" -> {
                Npc n = need(sender, a);
                if (n == null) return true;
                if (!(sender instanceof Player p)) { sender.sendMessage("Только для игрока."); return true; }
                place(n, p);
                save(n);
                despawn(n);
                spawn(n);
                sender.sendMessage("§a✔ NPC перенесён к тебе.");
            }
            case "cmd" -> {
                Npc n = need(sender, a);
                if (n == null) return true;
                if (a.length < 3) { sender.sendMessage("§e/npc cmd <id> <команда без />"); return true; }
                n.command = String.join(" ", Arrays.copyOfRange(a, 2, a.length)).replaceFirst("^/", "");
                save(n);
                sender.sendMessage("§a✔ Команда: §f" + n.command);
            }
            case "name" -> {
                Npc n = need(sender, a);
                if (n == null) return true;
                if (a.length < 3) { sender.sendMessage("§e/npc name <id> <название>  (цвета через &)"); return true; }
                n.title = String.join(" ", Arrays.copyOfRange(a, 2, a.length));
                save(n);
                despawn(n);
                spawn(n);
                sender.sendMessage("§a✔ Название обновлено.");
            }
            case "skin" -> {
                Npc n = need(sender, a);
                if (n == null) return true;
                if (a.length < 3) { sender.sendMessage("§e/npc skin <id> <файл.png из plugins/NEXORA_NPC/skins>"); return true; }
                if (!new File(new File(getDataFolder(), "skins"), a[2]).isFile()) { sender.sendMessage("§cФайла нет в папке skins."); return true; }
                n.skinFile = a[2];
                skinCache.remove(a[2]);
                save(n);
                despawn(n);
                spawn(n);
                sender.sendMessage("§a✔ Скин обновлён.");
            }
            case "list" -> {
                if (npcs.isEmpty()) sender.sendMessage("§7NPC нет.");
                for (Npc n : npcs.values())
                    sender.sendMessage("§f" + n.id + " §7[" + n.type + "] " + n.world + " " + (int) n.x + " " + (int) n.y + " " + (int) n.z + " §8→ /" + n.command);
            }
            case "reload" -> {
                loadAll();
                keepAlive();
                sender.sendMessage("§a✔ Перезагружено, NPC: " + npcs.size());
            }
            default -> {
                sender.sendMessage("§d/npc create <id> <тип> §7— поставить NPC на своё место");
                sender.sendMessage("§d/npc remove|move <id>  /npc list  /npc reload");
                sender.sendMessage("§d/npc cmd <id> <команда>  /npc name <id> <текст>  /npc skin <id> <png>");
                sender.sendMessage("§7Типы: " + String.join(", ", types()));
            }
        }
        return true;
    }

    private Set<String> types() {
        return getConfig().getSection("types").getKeys(false);
    }

    private Npc need(CommandSender s, String[] a) {
        if (a.length < 2) { s.sendMessage("§cУкажи id NPC. /npc list"); return null; }
        Npc n = npcs.get(a[1].toLowerCase(Locale.ROOT));
        if (n == null) s.sendMessage("§cТакого NPC нет. /npc list");
        return n;
    }

    private static void place(Npc n, Player p) {
        n.world = p.getLevel().getName();
        n.x = p.x; n.y = p.y; n.z = p.z;
        n.yaw = p.yaw;
    }
}
