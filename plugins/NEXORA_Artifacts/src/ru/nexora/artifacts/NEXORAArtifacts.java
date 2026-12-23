package ru.nexora.artifacts;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.EventPriority;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.item.Item;
import cn.nukkit.item.enchantment.Enchantment;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.potion.Effect;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * NEXORA_Artifacts: the new donate shop. Own spheres (left hand), talismans (anywhere in the inventory) and
 * potions (right click). Everything is bought for NexCoins in the /donshop menu.
 */
public final class NEXORAArtifacts extends PluginBase implements Listener {
    private Wallet wallet;
    private Wardrobe wardrobe;
    private ChestService chest;
    private final Map<UUID, Long> lastUse = new HashMap<>();
    private double lifesteal;
    private double dodgeChance;
    private int igniteSeconds;
    private long useCooldownMs;
    private float skinSwordDamage;
    private double reaperSlowChance;
    private int skinRefundPercent;

    /** custom items must be registered before the server starts to accept players */
    @Override
    public void onLoad() {
        Skins.register(this);
        ReaperItem.register(this);
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        wallet = new Wallet(this);
        wardrobe = new Wardrobe(this);
        Skins.installPack(this);
        ReaperItem.installPack(this);
        chest = new ChestService(this,
                getConfig().getString("menu.title", "§l§dДОНАТ-МАГАЗИН"),
                Math.max(30, getConfig().getInt("menu.open-delay-ticks", 30)),
                getConfig().getBoolean("menu.swap-halves", false),
                getConfig().getBoolean("menu.debug", false),
                this::drawPage);
        chest.register();
        getServer().getPluginManager().registerEvents(this, (Plugin) this);
        int interval = Math.max(5, getConfig().getInt("effect-interval-ticks", 10));
        getServer().getScheduler().scheduleRepeatingTask((Plugin) this, this::tick, interval);
        String casesVersion = null;
        cn.nukkit.plugin.Plugin casesPlugin = getServer().getPluginManager().getPlugin("NEXORA_Cases");
        if (casesPlugin != null && casesPlugin.getDescription() != null) {
            casesVersion = casesPlugin.getDescription().getVersion();
        }
        if (CasesBridge.patchConfig(getDataFolder().getParentFile(), casesVersion)) {
            getLogger().info("Кейс донат-предметов (NEXORA_Cases) переписан на предметы NEXORA_Artifacts. "
                    + "Старый файл: config-before-artifacts.yml. Если Cases уже загрузился, перезапусти сервер.");
        }
        getLogger().info("NEXORA_Artifacts включён: " + Catalog.all().size() + " предметов, кошелёк NexCoin: "
                + (wallet.available() ? "найден" : "не найден (покупки выключены, /donshop give работает)"));
    }

    @Override
    public void onDisable() {
        if (chest != null) {
            chest.shutdown();
        }
    }

    private void loadSettings() {
        reloadConfig();
        lifesteal = getConfig().getDouble("vampire-lifesteal", 0.25);
        dodgeChance = getConfig().getDouble("shadow-dodge-chance", 0.12);
        igniteSeconds = getConfig().getInt("magma-ignite-seconds", 4);
        useCooldownMs = Math.max(0, getConfig().getInt("use-cooldown-ms", 400));
        skinSwordDamage = (float) getConfig().getDouble("skins.sword-base-damage", 8.0);
        reaperSlowChance = Math.max(0.0, Math.min(1.0, getConfig().getDouble("reaper-scythe-slow-chance", 0.18)));
        skinRefundPercent = Math.max(0, Math.min(100, getConfig().getInt("skins.duplicate-refund-percent", 50)));
    }

    // ------------------------------------------------------------------------------------------ items
    private int price(Catalog.Def def) {
        return Math.max(0, getConfig().getInt("prices." + def.id, def.price));
    }

    private int skinPrice(Skins.Skin skin) {
        return Math.max(0, getConfig().getInt("skins.prices." + skin.id(), skin.price()));
    }

    private static final String TAG = "nxid";

    private static final String SKIN_TAG = Skins.TAG;

    /** a fresh stack of the item: a plain vanilla item with a name, a lore and a hidden id tag */
    private Item make(Catalog.Def def, int count) {
        Item item = Item.fromString(def.vanilla);
        if (item == null || item.isNull()) {
            return null;
        }
        return decorate(item.clone(), def, count, null);
    }

    /** gives an item the name, the lore and the hidden tags of a catalog entry (and of a skin, when there is one) */
    private Item decorate(Item item, Catalog.Def def, int count, Skins.Skin skin) {
        item.setCount(Math.max(1, count));
        item.setCustomName("§r" + def.name);
        List<String> lines = new ArrayList<>();
        lines.add("§8" + def.kind.single + " NEXORA");
        lines.addAll(Arrays.asList(def.lore));
        if (skin != null) {
            lines.add("§dСкин: " + skin.title());
        }
        if (def.customLore.length > 0) {
            lines.add("");
            lines.add("§8✦ §bКастомные чары NEXORA:");
            lines.addAll(Arrays.asList(def.customLore));
        }
        lines.add(def.kind == Catalog.Kind.SPHERE ? "§8ПКМ — взять в левую руку"
                : def.kind == Catalog.Kind.TALISMAN ? "§8Действует, пока лежит в инвентаре"
                : def.kind == Catalog.Kind.POTION ? "§8ПКМ — выпить"
                : def.kind == Catalog.Kind.SWORD ? "§8Эффект срабатывает при ударе" : "§8Бонус за полный комплект");
        item.setLore(lines.toArray(new String[0]));
        CompoundTag tag = item.hasCompoundTag() ? item.getNamedTag() : new CompoundTag();
        tag.putString(TAG, def.id);
        if (skin != null) {
            tag.putString(SKIN_TAG, skin.id());
        }
        for (Map.Entry<String, Integer> entry : def.custom.entrySet()) {
            tag.putInt("nexora_ce_" + entry.getKey(), entry.getValue());
        }
        item.setNamedTag(tag);
        for (int[] pair : def.enchants) {
            Enchantment enchantment = Enchantment.getEnchantment(pair[0]);
            if (enchantment != null) {
                item.addEnchantment(enchantment.setLevel(pair[1], false));
            }
        }
        return item;
    }

    /** the id of the skin an item wears, or null */
    private static String skinIdOf(Item item) {
        if (item == null || item.isNull() || !item.hasCompoundTag()) {
            return null;
        }
        CompoundTag tag = item.getNamedTag();
        return tag.contains(SKIN_TAG) ? tag.getString(SKIN_TAG) : null;
    }

    private Catalog.Def defOf(Item item) {
        if (item == null || item.isNull() || !item.hasCompoundTag() || ChestIcons.isMarked(item)) {
            return null;
        }
        CompoundTag tag = item.getNamedTag();
        return tag.contains(TAG) ? Catalog.get(tag.getString(TAG)) : null;
    }

    private Catalog.Def sphereOf(Player player) {
        Catalog.Def def = defOf(player.getOffhandInventory().getItem(0));
        return def != null && def.kind == Catalog.Kind.SPHERE ? def : null;
    }

    private boolean hasSphere(Player player, String id) {
        Catalog.Def def = sphereOf(player);
        return def != null && def.id.equals(id);
    }

    private boolean ownsTalisman(Player player, String id) {
        for (Item item : player.getInventory().getContents().values()) {
            Catalog.Def def = defOf(item);
            if (def != null && def.id.equals(id)) {
                return true;
            }
        }
        return false;
    }

    // --------------------------------------------------------------------------------------- effects
    private void tick() {
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (player == null || !player.isOnline() || !player.isAlive()) {
                continue;
            }
            Catalog.Def sphere = sphereOf(player);
            if (sphere != null) {
                applyAll(player, sphere);
            }
            applySetBonus(player);
            Set<String> seen = new HashSet<>();
            for (Item item : player.getInventory().getContents().values()) {
                Catalog.Def def = defOf(item);
                if (def != null && def.kind == Catalog.Kind.TALISMAN && seen.add(def.id)) {
                    applyAll(player, def);
                }
            }
        }
    }

    /** the armor set the player wears in full (all four pieces of one set), or null */
    private Catalog.ArmorSet wornSet(Player player) {
        Item[] worn = {player.getInventory().getHelmet(), player.getInventory().getChestplate(),
                player.getInventory().getLeggings(), player.getInventory().getBoots()};
        String set = null;
        for (int slot = 0; slot < 4; slot++) {
            Catalog.Def def = defOf(worn[slot]);
            if (def == null || def.kind != Catalog.Kind.ARMOR || def.slot != slot
                    || (set != null && !set.equals(def.set))) {
                return null;
            }
            set = def.set;
        }
        return set == null ? null : Catalog.set(set);
    }

    private void applySetBonus(Player player) {
        Catalog.ArmorSet armorSet = wornSet(player);
        if (armorSet != null) {
            applyAll(player, armorSet.bonus);
        }
    }

    private void applyAll(Player player, Catalog.Def def) {
        applyAll(player, def.fx);
    }

    private void applyAll(Player player, Catalog.Fx[] effects) {
        for (Catalog.Fx fx : effects) {
            Effect current = player.getEffect(fx.id);
            if (current != null) {
                if (current.getAmplifier() > fx.amp && current.getDuration() > 40) {
                    continue;
                }
                if (current.getAmplifier() == fx.amp && current.getDuration() >= fx.min) {
                    continue;
                }
            }
            player.addEffect(Effect.getEffect(fx.id).setDuration(fx.dur).setAmplifier(fx.amp).setVisible(false));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        Entity victim = event.getEntity();
        if (event instanceof EntityDamageByEntityEvent && ((EntityDamageByEntityEvent) event).getDamager() instanceof Player) {
            swordHit((EntityDamageByEntityEvent) event, (Player) ((EntityDamageByEntityEvent) event).getDamager());
        }
        if (!(victim instanceof Player)) {
            return;
        }
        Player player = (Player) victim;
        Catalog.ArmorSet worn = wornSet(player);
        if (worn != null && worn.damageCut > 0) {
            event.setDamage((float) (event.getDamage() * (1.0 - worn.damageCut)));
        }
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && hasSphere(player, "sph_gale")) {
            event.setCancelled(true);
            return;
        }
        if (!(event instanceof EntityDamageByEntityEvent)) {
            return;
        }
        Entity attacker = ((EntityDamageByEntityEvent) event).getDamager();
        if (hasSphere(player, "sph_shadow") && Math.random() < dodgeChance) {
            event.setCancelled(true);
            player.sendTip("§5Вы уклонились от удара!");
            return;
        }
        if (hasSphere(player, "sph_magma") && attacker != null && attacker != player && igniteSeconds > 0) {
            attacker.setOnFire(igniteSeconds);
        }
    }

    /** Set the base damage before NEXORA_CustomEnchantments applies its NBT bonuses. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onReaperBaseDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker)) {
            return;
        }
        Catalog.Def def = defOf(attacker.getInventory().getItemInHand());
        if (def != null && def.id.equals("reaper_scythe")) {
            event.setDamage((float) def.damage);
        }
    }

    private void swordHit(EntityDamageByEntityEvent event, Player attacker) {
        Catalog.Def def = defOf(attacker.getInventory().getItemInHand());
        if (def == null || def.kind != Catalog.Kind.SWORD) {
            return;
        }
        Entity target = event.getEntity();
        if (skinSwordDamage > 0 && skinIdOf(attacker.getInventory().getItemInHand()) != null) {
            // a skinned sword is a custom item without its own attack damage: give it the netherite one
            event.setDamage(skinSwordDamage);
        }
        switch (def.id) {
            case "swd_rage":
                target.setOnFire(4);
                break;
            case "swd_frost":
                target.addEffect(Effect.getEffect(Catalog.SLOWNESS).setDuration(60).setAmplifier(1));
                break;
            case "swd_shadow":
                attacker.addEffect(Effect.getEffect(Catalog.SPEED).setDuration(60).setAmplifier(1));
                if (Math.random() < 0.15) {
                    target.addEffect(Effect.getEffect(15).setDuration(40).setAmplifier(0));
                }
                break;
            case "swd_netherite":
                if (Math.random() < 0.25) {
                    target.addEffect(Effect.getEffect(20).setDuration(60).setAmplifier(0));
                }
                break;
            case "swd_thunder":
                if (Math.random() < 0.20) {
                    event.setDamage(event.getDamage() + 4);
                    attacker.sendTip("§e⚡ Удар молнии!");
                }
                break;
            case "reaper_scythe":
                if (Math.random() < reaperSlowChance) {
                    target.addEffect(Effect.getEffect(Catalog.SLOWNESS).setDuration(40).setAmplifier(0));
                    attacker.sendTip("§5☠ Коса Жнеца замедлила цель!");
                }
                break;
            default:
                break;
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        Entity attacker = event.getDamager();
        if (!(attacker instanceof Player) || lifesteal <= 0 || !hasSphere((Player) attacker, "sph_vampire")) {
            return;
        }
        float heal = (float) (event.getFinalDamage() * lifesteal);
        if (heal > 0) {
            attacker.heal(heal);
        }
    }

    // ------------------------------------------------------------------- right click: sphere / potion
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        PlayerInteractEvent.Action action = event.getAction();
        if (action != PlayerInteractEvent.Action.RIGHT_CLICK_AIR
                && action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        Item inHand = player.getInventory().getItemInHand();
        Catalog.Def def = defOf(inHand);
        if (def == null || (def.kind != Catalog.Kind.SPHERE && def.kind != Catalog.Kind.POTION)) {
            return;
        }
        event.setCancelled(true);
        long now = System.currentTimeMillis();
        Long last = lastUse.get(player.getUniqueId());
        if (last != null && now - last < useCooldownMs) {
            return;
        }
        lastUse.put(player.getUniqueId(), now);
        if (def.kind == Catalog.Kind.SPHERE) {
            equipSphere(player, inHand);
        } else {
            drink(player, def, inHand);
        }
    }

    private void equipSphere(Player player, Item inHand) {
        Item offhand = player.getOffhandInventory().getItem(0);
        int slot = player.getInventory().getHeldItemIndex();
        player.getOffhandInventory().setItem(0, inHand.clone());
        if (offhand == null || offhand.isNull()) {
            player.getInventory().clear(slot);
        } else {
            player.getInventory().setItem(slot, offhand.clone());
        }
        player.sendTip("§b✦ §fСфера в левой руке");
    }

    private void drink(Player player, Catalog.Def def, Item inHand) {
        int slot = player.getInventory().getHeldItemIndex();
        if (inHand.getCount() <= 1) {
            player.getInventory().clear(slot);
        } else {
            Item rest = inHand.clone();
            rest.setCount(inHand.getCount() - 1);
            player.getInventory().setItem(slot, rest);
        }
        for (Catalog.Fx fx : def.fx) {
            player.addEffect(Effect.getEffect(fx.id).setDuration(fx.dur).setAmplifier(fx.amp).setVisible(true));
        }
        if (def.id.equals("pot_heal")) {
            player.setHealth(player.getMaxHealth());
        }
        player.sendMessage("§a✔ §fВыпито: " + def.name);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        lastUse.remove(event.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------------------------ chest menu
    /** What the chest window shows now. */
    private record Page(String type, String arg) {
        static final Page MAIN = new Page("main", "");
    }

    private String coins(Player player) {
        long balance = wallet.balance(player.getUniqueId());
        return balance < 0 ? "§cнедоступен" : "§e" + String.format(Locale.ROOT, "%,d", balance).replace(',', ' ');
    }

    private Item icon(Catalog.Def def, Item fallback) {
        Item item = make(def, 1);
        return item != null ? item : fallback;
    }

    private void go(Player player, Page page) {
        ChestWindow window = chest.window(player);
        if (window == null) {
            return;
        }
        window.state = page;
        chest.redraw(player);
    }

    private void drawPage(Player player, ChestWindow window) {
        Page page = window.state instanceof Page ? (Page) window.state : Page.MAIN;
        window.set(4, ChestIcons.make(ChestIcons.gold(), "§l§eБаланс NexCoin", "§f" + coins(player)), null);
        window.set(49, ChestIcons.make(ChestIcons.barrier(), "§cЗакрыть"), p -> chest.close(p));
        switch (page.type()) {
            case "cat":
                drawCategory(player, window, Catalog.Kind.valueOf(page.arg()));
                break;
            case "sets":
                drawSets(player, window);
                break;
            case "skins":
                drawSkins(player, window);
                break;
            case "set":
                drawSet(player, window, page.arg());
                break;
            case "buy":
                if (page.arg().startsWith("skin:")) {
                    drawSkinConfirm(player, window, page.arg().substring(5));
                } else {
                    drawConfirm(player, window, page.arg());
                }
                break;
            default:
                drawMain(player, window);
                break;
        }
    }

    private void drawMain(Player player, ChestWindow window) {
        window.set(13, ChestIcons.make(ChestIcons.named("minecraft:nether_star", 399, 0), "§l§dДОНАТ-МАГАЗИН NEXORA",
                "§7Сферы, талисманы, зелья,", "§7мечи и броня за NexCoin.", "", "§8Выбери раздел ниже."), null);
        section(window, 20, "sph_titan", "§l§bСФЕРЫ", "§7Эффекты в левой руке", Catalog.Kind.SPHERE);
        section(window, 22, "tal_aegis", "§l§6ТАЛИСМАНЫ", "§7Работают, пока лежат в инвентаре", Catalog.Kind.TALISMAN);
        section(window, 24, "pot_heal", "§l§dЗЕЛЬЯ", "§7Выпить по ПКМ", Catalog.Kind.POTION);
        section(window, 30, "swd_rage", "§l§cМЕЧИ", "§7Особый эффект при ударе", Catalog.Kind.SWORD);
        window.set(32, ChestIcons.make(icon(Catalog.get("arm_dragon_chest"), ChestIcons.paper()), "§l§9БРОНЯ",
                "§75 комплектов по 4 части", "§7Бонус за полный комплект"), p -> go(p, new Page("sets", "")));
        if (Skins.available()) {
            Item preview = Skins.create(Skins.all().get(0), Catalog.Kind.SPHERE);
            window.set(40, ChestIcons.make(preview != null ? preview : ChestIcons.paper(), "§l§dСКИНЫ",
                    "§7Другой вид мечей, сфер,", "§7талисманов и зелий", "",
                    "§8Тем: §f" + Skins.all().size()), p -> go(p, new Page("skins", "")));
        }
    }

    private void section(ChestWindow window, int slot, String itemId, String name, String note, Catalog.Kind kind) {
        window.set(slot, ChestIcons.make(icon(Catalog.get(itemId), ChestIcons.paper()), name, note, "",
                "§8Предметов: §f" + Catalog.of(kind).size()), p -> go(p, new Page("cat", kind.name())));
    }

    private void backTo(ChestWindow window, Page page) {
        window.set(45, ChestIcons.make(ChestIcons.arrow(), "§l§7← Назад"), p -> go(p, page));
    }

    private static final int[] GRID = {11, 13, 15, 29, 31, 33};
    /** a category with more than six items (swords) uses two rows of seven */
    private static final int[] GRID_WIDE = {10, 11, 12, 13, 14, 15, 16, 28, 29, 30, 31, 32, 33, 34};

    private void drawCategory(Player player, ChestWindow window, Catalog.Kind kind) {
        List<Catalog.Def> defs = Catalog.of(kind);
        int[] slots = defs.size() > GRID.length ? GRID_WIDE : GRID;
        for (int i = 0; i < defs.size() && i < slots.length; i++) {
            Catalog.Def def = defs.get(i);
            window.set(slots[i], itemButton(def), p -> go(p, new Page("buy", def.id)));
        }
        backTo(window, Page.MAIN);
    }

    private Item itemButton(Catalog.Def def) {
        Item base = icon(def, ChestIcons.paper());
        List<String> lore = new ArrayList<>();
        for (String line : def.lore) {
            lore.add(line);
        }
        lore.add("");
        lore.add("§7Цена: §e" + price(def) + " NexCoin");
        lore.add("§aНажми, чтобы купить");
        return ChestIcons.make(base, def.name, lore.toArray(new String[0]));
    }

    private void drawSets(Player player, ChestWindow window) {
        int[] slots = {10, 12, 14, 16, 28, 30, 32, 34};
        List<Catalog.ArmorSet> sets = Catalog.sets();
        for (int i = 0; i < sets.size() && i < slots.length; i++) {
            Catalog.ArmorSet set = sets.get(i);
            int total = 0;
            for (Catalog.Def piece : Catalog.piecesOf(set.id)) {
                total += price(piece);
            }
            List<String> lore = new ArrayList<>();
            lore.add("§7Бонус полного комплекта:");
            for (String line : set.bonusLines) {
                lore.add(line);
            }
            lore.add("");
            lore.add("§7Комплект: §e" + setPrice(set.id) + " NexCoin §8(по частям " + total + ")");
            lore.add("§aНажми, чтобы открыть");
            Catalog.Def chestPiece = Catalog.piecesOf(set.id).get(1);
            window.set(slots[i], ChestIcons.make(icon(chestPiece, ChestIcons.paper()),
                    "§l" + set.color + "Комплект «" + set.adjMasc + "»", lore.toArray(new String[0])),
                    p -> go(p, new Page("set", set.id)));
        }
        backTo(window, Page.MAIN);
    }

    private int setPrice(String setId) {
        int total = 0;
        for (Catalog.Def piece : Catalog.piecesOf(setId)) {
            total += price(piece);
        }
        double discount = Math.max(0, Math.min(0.9, getConfig().getDouble("set-discount", 0.10)));
        return (int) Math.round(total * (1.0 - discount));
    }

    private void drawSet(Player player, ChestWindow window, String setId) {
        Catalog.ArmorSet set = Catalog.set(setId);
        if (set == null) {
            drawMain(player, window);
            return;
        }
        int[] slots = {19, 21, 23, 25};
        List<Catalog.Def> pieces = Catalog.piecesOf(setId);
        for (int i = 0; i < pieces.size() && i < slots.length; i++) {
            Catalog.Def piece = pieces.get(i);
            window.set(slots[i], itemButton(piece), p -> go(p, new Page("buy", piece.id)));
        }
        List<String> lore = new ArrayList<>();
        lore.add("§7Бонус полного комплекта:");
        for (String line : set.bonusLines) {
            lore.add(line);
        }
        window.set(13, ChestIcons.make(ChestIcons.named("minecraft:nether_star", 399, 0),
                "§l" + set.color + "Комплект «" + set.adjMasc + "»", lore.toArray(new String[0])), null);
        window.set(40, ChestIcons.make(ChestIcons.emeraldBlock(), "§a§lКупить весь комплект",
                "§7Цена: §e" + setPrice(setId) + " NexCoin", "§8Скидка за комплект"),
                p -> go(p, new Page("buy", "set:" + setId)));
        backTo(window, new Page("sets", ""));
    }

    private Page backOf(String arg) {
        if (arg.startsWith("skin:")) {
            return new Page("skins", "");
        }
        if (arg.startsWith("set:")) {
            return new Page("set", arg.substring(4));
        }
        Catalog.Def def = Catalog.get(arg);
        if (def == null) {
            return Page.MAIN;
        }
        return def.kind == Catalog.Kind.ARMOR ? new Page("set", def.set) : new Page("cat", def.kind.name());
    }

    private void drawConfirm(Player player, ChestWindow window, String arg) {
        List<Catalog.Def> items = new ArrayList<>();
        long cost;
        String title;
        if (arg.startsWith("set:")) {
            items.addAll(Catalog.piecesOf(arg.substring(4)));
            cost = setPrice(arg.substring(4));
            Catalog.ArmorSet set = Catalog.set(arg.substring(4));
            title = set == null ? "Комплект" : "§l" + set.color + "Комплект «" + set.adjMasc + "»";
        } else {
            Catalog.Def def = Catalog.get(arg);
            if (def == null) {
                drawMain(player, window);
                return;
            }
            items.add(def);
            cost = price(def);
            title = def.name;
        }
        if (items.size() == 1) {
            window.set(22, itemButton(items.get(0)), null);
        } else {
            int[] slots = {19, 21, 23, 25};
            for (int i = 0; i < items.size() && i < slots.length; i++) {
                window.set(slots[i], ChestIcons.make(icon(items.get(i), ChestIcons.paper()), items.get(i).name), null);
            }
        }
        long balance = wallet.balance(player.getUniqueId());
        String state = !wallet.available() ? "§cКошелёк NexCoin недоступен"
                : balance >= cost ? "§7После покупки останется: §e" + (balance - cost) : "§cНе хватает: §e" + (cost - balance);
        window.set(38, ChestIcons.make(ChestIcons.emeraldBlock(), "§a§lКУПИТЬ", title, "§7Цена: §e" + cost + " NexCoin", state),
                p -> purchase(p, items, cost));
        window.set(42, ChestIcons.make(ChestIcons.redPane(), "§c§lОТМЕНА", "§7Вернуться назад"), p -> go(p, backOf(arg)));
        backTo(window, backOf(arg));
    }

    /** Takes the money and gives the items; the window stays open on the same page. */
    private void purchase(Player player, List<Catalog.Def> defs, long cost) {
        if (!wallet.available()) {
            player.sendMessage("§c✖ §fКошелёк NexCoin недоступен, покупка невозможна.");
            return;
        }
        List<Item> stacks = new ArrayList<>();
        for (Catalog.Def def : defs) {
            if (def.kind == Catalog.Kind.TALISMAN && ownsTalisman(player, def.id)) {
                player.sendMessage("§c✖ §fТалисман уже лежит у тебя в инвентаре.");
                return;
            }
            Item item = make(def, 1);
            if (item == null) {
                player.sendMessage("§c✖ §fПредмет не загружен на сервере. Сообщи администрации.");
                return;
            }
            stacks.add(item);
        }
        if (!canFitAll(player, stacks)) {
            player.sendMessage("§c✖ §fНет места в инвентаре для всего набора.");
            return;
        }
        if (wallet.balance(player.getUniqueId()) < cost) {
            player.sendMessage("§c✖ §fНе хватает NexCoin. Нужно: §e" + cost);
            return;
        }
        if (!wallet.take(player.getUniqueId(), cost)) {
            player.sendMessage("§c✖ §fНе удалось списать NexCoin.");
            return;
        }
        giveSafely(player, stacks, "покупка " + (defs.size() == 1 ? defs.get(0).id : "комплекта"));
        player.sendMessage("§a✔ §fКуплено: " + (defs.size() == 1 ? defs.get(0).name : "комплект") + " §7за §e" + cost + " §7NexCoin");
        chest.redraw(player);
    }

    /**
     * Simulate the complete insertion before taking currency. This accounts for
     * stack merges as well as empty slots, including multi-item armor bundles.
     */
    private boolean canFitAll(Player player, List<Item> items) {
        var inventory = player.getInventory();
        Item[] slots = new Item[inventory.getSize()];
        for (int i = 0; i < slots.length; i++) {
            Item current = inventory.getItem(i);
            slots[i] = current == null || current.isNull() ? Item.get(0, 0, 0) : current.clone();
        }
        for (Item source : items) {
            int remaining = source.getCount();
            int max = Math.max(1, source.getMaxStackSize());
            for (int i = 0; i < slots.length && remaining > 0; i++) {
                Item slot = slots[i];
                if (slot.isNull() || !slot.equals(source, true, true) || slot.getCount() >= max) continue;
                int moved = Math.min(max - slot.getCount(), remaining);
                slot.setCount(slot.getCount() + moved);
                remaining -= moved;
            }
            for (int i = 0; i < slots.length && remaining > 0; i++) {
                if (!slots[i].isNull()) continue;
                Item placed = source.clone();
                placed.setCount(Math.min(max, remaining));
                slots[i] = placed;
                remaining -= placed.getCount();
            }
            if (remaining > 0) return false;
        }
        return true;
    }

    /**
     * Never discard an unexpected remainder returned by Nukkit. The inventory is
     * preflighted, but another plugin may still alter it between the check and insert.
     */
    private void giveSafely(Player player, List<Item> items, String reason) {
        for (Item stack : items) {
            for (Item leftover : player.getInventory().addItem(stack)) {
                player.getLevel().dropItem(player, leftover);
                getLogger().warning("Остаток предмета (" + reason + ") выброшен рядом с " + player.getName()
                        + ": " + leftover.getName() + " x" + leftover.getCount());
            }
        }
    }

    // ----------------------------------------------------------------------------------------- skins
    private void drawSkins(Player player, ChestWindow window) {
        List<Skins.Skin> skins = Skins.all();
        for (int i = 0; i < skins.size() && i < GRID.length - 1; i++) {
            Skins.Skin skin = skins.get(i);
            boolean owned = wardrobe.owns(player.getUniqueId(), skin.id());
            Item preview = Skins.create(skin, Catalog.Kind.SWORD);
            List<String> lore = new ArrayList<>();
            lore.add(skin.rarity());
            lore.add("§7Меч, сфера, талисман, зелье");
            lore.add("");
            if (owned) {
                lore.add("§a✔ Куплен");
                lore.add("§7Возьми предмет в руку и нажми,");
                lore.add("§7чтобы применить скин");
            } else {
                lore.add("§7Цена: §e" + skinPrice(skin) + " NexCoin");
                lore.add("§aНажми, чтобы купить");
            }
            window.set(GRID[i], ChestIcons.make(preview != null ? preview : ChestIcons.paper(), skin.title(),
                    lore.toArray(new String[0])), p -> {
                if (wardrobe.owns(p.getUniqueId(), skin.id())) {
                    applySkin(p, skin);
                } else {
                    go(p, new Page("buy", "skin:" + skin.id()));
                }
            });
        }
        window.set(GRID[GRID.length - 1], ChestIcons.make(ChestIcons.redPane(), "§c§lСнять скин",
                "§7Вернёт обычный вид предмету,", "§7который лежит в руке"), p -> resetSkin(p));
        window.set(40, ChestIcons.make(ChestIcons.paper(), "§l§eКак это работает",
                "§71. Купи скин за NexCoin", "§72. Возьми в руку меч, сферу,", "§7    талисман или зелье из магазина",
                "§73. Нажми на купленный скин", "", "§8Броня скинов не имеет"), null);
        backTo(window, Page.MAIN);
    }

    private void drawSkinConfirm(Player player, ChestWindow window, String skinId) {
        Skins.Skin skin = Skins.get(skinId);
        if (skin == null) {
            drawMain(player, window);
            return;
        }
        long cost = skinPrice(skin);
        Item preview = Skins.create(skin, Catalog.Kind.SWORD);
        window.set(22, ChestIcons.make(preview != null ? preview : ChestIcons.paper(), skin.title(),
                skin.rarity(), "§7Меч, сфера, талисман, зелье", "", "§7Цена: §e" + cost + " NexCoin"), null);
        long balance = wallet.balance(player.getUniqueId());
        String state = !wallet.available() ? "§cКошелёк NexCoin недоступен"
                : balance >= cost ? "§7После покупки останется: §e" + (balance - cost) : "§cНе хватает: §e" + (cost - balance);
        window.set(38, ChestIcons.make(ChestIcons.emeraldBlock(), "§a§lКУПИТЬ", skin.title(),
                "§7Цена: §e" + cost + " NexCoin", state), p -> purchaseSkin(p, skin));
        window.set(42, ChestIcons.make(ChestIcons.redPane(), "§c§lОТМЕНА", "§7Вернуться назад"),
                p -> go(p, new Page("skins", "")));
        backTo(window, new Page("skins", ""));
    }

    private void purchaseSkin(Player player, Skins.Skin skin) {
        if (!wallet.available()) {
            player.sendMessage("§c✖ §fКошелёк NexCoin недоступен, покупка невозможна.");
            return;
        }
        if (wardrobe.owns(player.getUniqueId(), skin.id())) {
            player.sendMessage("§c✖ §fЭтот скин у тебя уже есть.");
            go(player, new Page("skins", ""));
            return;
        }
        long cost = skinPrice(skin);
        if (wallet.balance(player.getUniqueId()) < cost) {
            player.sendMessage("§c✖ §fНе хватает NexCoin. Нужно: §e" + cost);
            return;
        }
        if (!wallet.take(player.getUniqueId(), cost)) {
            player.sendMessage("§c✖ §fНе удалось списать NexCoin.");
            return;
        }
        wardrobe.add(player.getUniqueId(), skin.id());
        player.sendMessage("§a✔ §fКуплен скин " + skin.title() + " §7за §e" + cost + " §7NexCoin. "
                + "Возьми предмет в руку и нажми на скин в разделе «Скины».");
        go(player, new Page("skins", ""));
    }

    /** the item a skin command works on: the one in the hand, or a sphere in the left hand */
    private record Target(Item item, Catalog.Def def, boolean offhand) {
    }

    private Target targetOf(Player player) {
        Item hand = player.getInventory().getItemInHand();
        Catalog.Def def = defOf(hand);
        if (def != null && Skins.supports(def.kind)) {
            return new Target(hand, def, false);
        }
        Item off = player.getOffhandInventory().getItem(0);
        Catalog.Def offDef = defOf(off);
        if (offDef != null && Skins.supports(offDef.kind)) {
            return new Target(off, offDef, true);
        }
        return null;
    }

    private void replaceTarget(Player player, Target target, Item replacement) {
        if (target.offhand()) {
            player.getOffhandInventory().setItem(0, replacement);
        } else {
            player.getInventory().setItem(player.getInventory().getHeldItemIndex(), replacement);
        }
    }

    private void applySkin(Player player, Skins.Skin skin) {
        if (!wardrobe.owns(player.getUniqueId(), skin.id())) {
            player.sendMessage("§c✖ §fЭтого скина у тебя нет.");
            return;
        }
        Target target = targetOf(player);
        if (target == null) {
            player.sendMessage("§c✖ §fВозьми в руку меч, сферу, талисман или зелье из донат-магазина. Броня скинов не имеет.");
            return;
        }
        Item item = Skins.create(skin, target.def().kind);
        if (item == null) {
            player.sendMessage("§c✖ §fСкин не загружен на сервере. Сообщи администрации.");
            return;
        }
        replaceTarget(player, target, decorate(item, target.def(), target.item().getCount(), skin));
        player.sendMessage("§a✔ §fСкин " + skin.title() + " §fприменён: " + target.def().name);
        if (chest.window(player) != null) {
            chest.redraw(player);
        }
    }

    private void resetSkin(Player player) {
        Target target = targetOf(player);
        if (target == null) {
            player.sendMessage("§c✖ §fВозьми в руку предмет из донат-магазина.");
            return;
        }
        if (skinIdOf(target.item()) == null) {
            player.sendMessage("§c✖ §fНа этом предмете нет скина.");
            return;
        }
        Item plain = make(target.def(), target.item().getCount());
        if (plain == null) {
            player.sendMessage("§c✖ §fПредмет не загружен на сервере. Сообщи администрации.");
            return;
        }
        replaceTarget(player, target, plain);
        player.sendMessage("§a✔ §fСкин снят: " + target.def().name);
    }

    /** /donshop skin ...  The give and take subcommands are for admins and for the case rewards. */
    private boolean skinCommand(CommandSender sender, String[] args, boolean admin) {
        String sub = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "";
        if (sub.equals("give") || sub.equals("take")) {
            if (!admin) {
                sender.sendMessage("§cНет прав.");
                return true;
            }
            Player target = args.length >= 4 ? getServer().getPlayer(args[2]) : null;
            Skins.Skin skin = args.length >= 4 ? Skins.get(args[3]) : null;
            if (target == null || skin == null) {
                sender.sendMessage("§c/donshop skin " + sub + " <игрок> <id>. Скины: " + skinIds());
                return true;
            }
            if (sub.equals("take")) {
                sender.sendMessage(wardrobe.remove(target.getUniqueId(), skin.id())
                        ? "§aСкин " + skin.id() + " забран у " + target.getName()
                        : "§cУ игрока нет такого скина.");
                return true;
            }
            giveSkin(sender, target, skin);
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("Для консоли: /donshop skin give|take <игрок> <id>");
            return true;
        }
        Player player = (Player) sender;
        if (sub.equals("list")) {
            StringBuilder out = new StringBuilder("§dСкины NEXORA:");
            for (Skins.Skin skin : Skins.all()) {
                out.append("\n§7").append(skin.id()).append(" §8— ").append(skin.title()).append(" ")
                        .append(wardrobe.owns(player.getUniqueId(), skin.id()) ? "§a(куплен)" : "§e" + skinPrice(skin));
            }
            player.sendMessage(out.toString());
        } else if (sub.equals("apply") && args.length >= 3) {
            Skins.Skin skin = Skins.get(args[2]);
            if (skin == null) {
                player.sendMessage("§cНет такого скина. /donshop skin list");
            } else {
                applySkin(player, skin);
            }
        } else if (sub.equals("reset")) {
            resetSkin(player);
        } else if (sub.isEmpty()) {
            if (Skins.available()) {
                chest.open(player, new Page("skins", ""));
            } else {
                player.sendMessage("§cСкины сейчас недоступны.");
            }
        } else {
            player.sendMessage("§e/donshop skin §7— меню, §e/donshop skin list§7, §e/donshop skin apply <id>§7, §e/donshop skin reset");
        }
        return true;
    }

    private String skinIds() {
        StringBuilder out = new StringBuilder();
        for (Skins.Skin skin : Skins.all()) {
            out.append(out.length() == 0 ? "" : ", ").append(skin.id());
        }
        return out.toString();
    }

    /** Unlocks a skin. A skin the player already has is paid back in NexCoin, so a case never gives nothing. */
    private void giveSkin(CommandSender sender, Player target, Skins.Skin skin) {
        if (wardrobe.add(target.getUniqueId(), skin.id())) {
            target.sendMessage("§a✔ §fТебе выдан скин " + skin.title() + "§f. Открой §e/donshop skin§f, чтобы применить.");
            sender.sendMessage("§aСкин " + skin.id() + " выдан игроку " + target.getName());
            return;
        }
        long refund = (long) skinPrice(skin) * skinRefundPercent / 100;
        if (refund > 0 && wallet.add(target.getUniqueId(), refund)) {
            target.sendMessage("§e✦ §fСкин " + skin.title() + " §fу тебя уже есть. Компенсация: §e" + refund + " §fNexCoin.");
            sender.sendMessage("§eУ игрока уже был скин " + skin.id() + ", возвращено " + refund + " NexCoin");
        } else {
            target.sendMessage("§e✦ §fСкин " + skin.title() + " §fу тебя уже есть.");
            sender.sendMessage("§eУ игрока уже был скин " + skin.id());
        }
    }

    // ---------------------------------------------------------------------------------------- command
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (sender instanceof Player) {
                chest.open((Player) sender, Page.MAIN);
            } else {
                sender.sendMessage("Команда для игрока. Для консоли: /donshop list | give <игрок> <id> [кол-во] | reload");
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        boolean admin = sender.hasPermission("nexora.artifacts.admin");
        if (sub.equals("skin") || sub.equals("skins") || sub.equals("скин")) {
            return skinCommand(sender, args, admin);
        }
        if (sub.equals("list")) {
            StringBuilder out = new StringBuilder("§bПредметы NEXORA:");
            for (Catalog.Def def : Catalog.all()) {
                out.append("\n§7").append(def.id).append(" §8— ").append(def.name).append(" §e").append(price(def));
            }
            sender.sendMessage(out.toString());
            return true;
        }
        if (!admin) {
            sender.sendMessage("§cНет прав.");
            return true;
        }
        if (sub.equals("reload")) {
            loadSettings();
            sender.sendMessage("§aНастройки перечитаны.");
            return true;
        }
        if (sub.equals("give") && args.length >= 3) {
            Player target = getServer().getPlayer(args[1]);
            String wanted = CasesBridge.map(args[2]);
            boolean oldPotion = CasesBridge.oldPotion(args[2]);
            if (target != null && Catalog.set(wanted) != null) {
                List<Item> parts = new ArrayList<>();
                for (Catalog.Def piece : Catalog.piecesOf(wanted)) {
                    Item part = make(piece, 1);
                    if (part != null) parts.add(part);
                }
                if (parts.isEmpty()) {
                    sender.sendMessage("§cПредметы комплекта не загружены на сервере.");
                    return true;
                }
                giveSafely(target, parts, "комплект " + wanted);
                sender.sendMessage("§aВыдан комплект " + wanted + " §7игроку " + target.getName());
                return true;
            }
            Catalog.Def def = Catalog.get(wanted);
            if (target == null || def == null) {
                sender.sendMessage("§cИгрок не найден или неверный id. /donshop list");
                return true;
            }
            int count = oldPotion ? 3 : 1;
            if (args.length >= 4) {
                try {
                    count = Math.max(1, Math.min(64, Integer.parseInt(args[3])));
                } catch (NumberFormatException e) {
                    sender.sendMessage("§cКоличество — число.");
                    return true;
                }
            }
            Item item = make(def, def.kind == Catalog.Kind.POTION ? count : 1);
            if (item == null) {
                sender.sendMessage("§cПредмет не загружен на сервере.");
                return true;
            }
            giveSafely(target, List.of(item), "админ-выдача " + def.id);
            sender.sendMessage("§aВыдано: " + def.name + " §7игроку " + target.getName());
            return true;
        }
sender.sendMessage("§e/donshop §7— меню, §e/donshop list§7, §e/donshop skin§7, §e/donshop give <игрок> <id> [кол-во]§7, §e/donshop reload");
        return true;
    }
}
