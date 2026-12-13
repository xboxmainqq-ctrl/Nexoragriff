package ru.nexora.seller;

import cn.nukkit.Player;
import cn.nukkit.block.BlockID;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.inventory.InventoryClickEvent;
import cn.nukkit.event.inventory.InventoryTransactionEvent;
import cn.nukkit.event.player.PlayerDropItemEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.event.server.DataPacketReceiveEvent;
import cn.nukkit.inventory.transaction.action.InventoryAction;
import cn.nukkit.inventory.transaction.action.SlotChangeAction;
import cn.nukkit.item.Item;
import cn.nukkit.level.GlobalBlockPalette;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import cn.nukkit.nbt.NBTIO;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.network.protocol.BlockEntityDataPacket;
import cn.nukkit.network.protocol.ContainerClosePacket;
import cn.nukkit.network.protocol.InventoryTransactionPacket;
import cn.nukkit.network.protocol.UpdateBlockPacket;
import cn.nukkit.network.protocol.types.NetworkInventoryAction;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalTime;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * NEXORA_Seller: the buyer of resources. /sell opens a chest window (54 slots) with departments; a click on
 * an item sells everything of that kind the player carries. Bedrock has no server-side chest windows, so for
 * each player the plugin shows two fake chests next to each other (that is what makes the window 54 slots
 * big), opens the window on them and puts the real blocks back when the window is closed.
 */
public final class NexoraSeller extends PluginBase implements Listener {
    private static final String PREFIX = "§6✦ NEXORA §8» ";
    /** Version of the config layout and price level; an older config is replaced (the old one is kept). */
    private static final int CONFIG_VERSION = 10;
    private static final double[] LEVEL_MULTIPLIERS = {1.0, 1.5, 2.0, 3.0, 4.0, 6.0};
    private static final long[] LEVEL_COSTS = {0L, 5_000L, 25_000L, 100_000L, 500_000L, 2_000_000L};
    private static final double SECRET_PRICE_FACTOR = 5.0;

    private final Map<UUID, Session> sessions = new HashMap<>();
    private final Map<String, Item> icons = new HashMap<>();
    private final Pages pages = new Pages(this);
    private PriceBook book;
    private Plugin survival;
    private Config balances;
    private Config progression;
    private String currency;
    private boolean debug;
    private boolean swapHalves;
    private int openDelay;
    private String windowTitle;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateOldConfig();
        survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null) {
            balances = new Config(new File(getDataFolder(), "seller-balances.yml"), Config.YAML);
        }
        progression = new Config(new File(getDataFolder(), "seller-progression.yml"), Config.YAML);
        currency = survival != null
                ? survival.getConfig().getString("economy.currency", getConfig().getString("economy.currency", "монет"))
                : getConfig().getString("economy.currency", "монет");
        openDelay = Math.max(1, getConfig().getInt("menu.open-delay-ticks", 12));
        swapHalves = getConfig().getBoolean("menu.swap-halves", false);
        debug = getConfig().getBoolean("menu.debug", false);
        windowTitle = getConfig().getString("menu.title", "§l§6СКУПЩИК");
        loadBook();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NEXORA_Seller 2.0.0 включён: окно-сундук на 54 слота, отделов: "
                + book.categories().size() + ", предметов: " + book.size() + ". Команды: /sell, /seller, /prices");
    }

    @Override
    public void onDisable() {
        for (Player player : getServer().getOnlinePlayers().values()) {
            Session session = sessions.get(player.getUniqueId());
            if (session == null) {
                continue;
            }
            session.token++; // invalidates delayed tasks
            if (session.current != null) {
                SellerMenu menu = session.current;
                session.current = null;
                closeServerWindow(player, menu);
            }
            if (session.placed) {
                session.placed = false;
                restore(player, session, session.x);
                restore(player, session, session.x + 1);
            }
            removeWindowItems(player);
        }
        sessions.clear();
        if (balances != null) {
            balances.save();
        }
        if (progression != null) {
            progression.save();
        }
    }

    // ------------------------------------------------------------------ price list

    /**
     * Prices are read only from this plugin config; Survival does not cap or override them.
     */
    private void migrateOldConfig() {
        if (getConfig().exists("categories") && getConfig().getInt("config-version", 1) >= CONFIG_VERSION) {
            return;
        }
        File file = new File(getDataFolder(), "config.yml");
        int oldVersion = Math.max(1, getConfig().getInt("config-version", 1));
        File backup = new File(getDataFolder(), "config-old-v" + oldVersion + ".yml");
        int suffix = 2;
        while (backup.exists()) {
            backup = new File(getDataFolder(), "config-old-v" + oldVersion + "-" + suffix++ + ".yml");
        }
        if (file.exists() && !file.renameTo(backup)) {
            getLogger().warning("Скупщик: не удалось сохранить старый config.yml; проверь права на папку плагина.");
        }
        saveResource("config.yml", true);
        reloadConfig();
        getLogger().info("Скупщик: старый config.yml сохранён в резервную копию, создан новый (новые цены и список отделов).");
    }

    private void loadBook() {
        ConfigSection departments = getConfig().getSection("categories");
        PriceBook.Builder builder = PriceBook.builder();
        for (String id : departments.getKeys(false)) {
            ConfigSection department = departments.getSection(id);
            builder.category(id, department.getString("title", id), department.getString("description", ""),
                    department.getString("icon", "264"));
        }
        List<String> unknown = new ArrayList<>();
        for (String id : departments.getKeys(false)) {
            ConfigSection items = departments.getSection(id).getSection("items");
            for (String key : items.getKeys(false)) {
                int[] parsed = PriceBook.parseKey(key);
                String name = items.getString(key + ".name", key);
                int price = items.getInt(key + ".price", 0);
                if (parsed == null) {
                    getLogger().warning("Скупщик: неверный ключ \"" + key + "\" в отделе " + id);
                    continue;
                }
                Item icon = Icons.numeric(parsed[0], parsed[1]);
                if (!Icons.valid(icon)) {
                    unknown.add(name + " (" + key + ")");
                    continue;
                }
                String normalized = parsed[1] < 0 ? String.valueOf(parsed[0]) : parsed[0] + ":" + parsed[1];
                String problem = builder.add(id, key, name, price);
                if (problem != null) {
                    getLogger().warning("Скупщик: " + problem);
                } else {
                    icons.put(normalized, icon);
                }
            }
        }
        book = builder.build();
        if (!unknown.isEmpty()) {
            getLogger().warning("Скупщик: этих предметов нет в игре, они пропущены: " + String.join(", ", unknown));
        }
    }

    PriceBook book() {
        return book;
    }

    int level(Player player) {
        return progression == null ? 0 : Math.max(0, Math.min(LEVEL_MULTIPLIERS.length - 1,
                progression.getInt("levels." + player.getUniqueId(), 0)));
    }

    double multiplier(Player player) {
        return LEVEL_MULTIPLIERS[level(player)];
    }

    int price(Player player, PriceBook.Entry entry) {
        return Math.max(1, (int) Math.ceil(entry.price * multiplier(player)));
    }

    /** Public bridge used by NEXORA_Survival: exact sell price after this player's upgrade level. */
    public int priceForShop(Player player, int itemId, int meta) {
        if (player == null || book == null) return 0;
        PriceBook.Entry entry = book.find(itemId, meta);
        return entry == null ? 0 : price(player, entry);
    }

    long secretPrice(Player player, PriceBook.Entry entry) {
        return Math.max(1L, (long) Math.ceil(price(player, entry) * SECRET_PRICE_FACTOR));
    }

    LocalDate secretDay() {
        LocalDate today = LocalDate.now();
        return LocalTime.now().isBefore(LocalTime.of(5, 0)) ? today.minusDays(1) : today;
    }

    List<PriceBook.Entry> secretEntries() {
        List<PriceBook.Entry> all = new ArrayList<>();
        for (PriceBook.Category category : book.categories()) all.addAll(category.entries);
        Collections.shuffle(all, new Random(secretDay().toEpochDay()));
        return new ArrayList<>(all.subList(0, Math.min(6, all.size())));
    }

    void upgradePrice(Player player) {
        int current = level(player);
        if (current >= LEVEL_MULTIPLIERS.length - 1) {
            player.sendMessage(PREFIX + "§aУ тебя максимальный уровень скупщика: §e×6.");
            return;
        }
        long cost = LEVEL_COSTS[current + 1];
        if (!withdraw(player, cost)) {
            player.sendMessage(PREFIX + "§cНе хватает монет для улучшения. Нужно: §e" + cost + " §6" + currency);
            return;
        }
        progression.set("levels." + player.getUniqueId(), current + 1);
        progression.set("names." + player.getUniqueId(), player.getName());
        progression.save();
        player.sendMessage(PREFIX + "§aСкупщик улучшен! Теперь цены выше в §e×"
                + LEVEL_MULTIPLIERS[current + 1] + "§a.");
        redraw(player);
    }

    private boolean withdraw(Player player, long amount) {
        UUID id = player.getUniqueId();
        if (survival != null) {
            try {
                Field field = survival.getClass().getDeclaredField("economy");
                field.setAccessible(true);
                Object economy = field.get(survival);
                Method method = economy.getClass().getDeclaredMethod("withdraw", UUID.class, long.class);
                method.setAccessible(true);
                return Boolean.TRUE.equals(method.invoke(economy, id, amount));
            } catch (ReflectiveOperationException | RuntimeException error) {
                getLogger().error("Не удалось списать деньги за улучшение скупщика", error);
                return false;
            }
        }
        long current = balance(id);
        if (current < amount || balances == null) return false;
        balances.set("balances." + id, current - amount);
        balances.save();
        return true;
    }

    void openSecret(Player player) {
        SellerMenu menu = currentMenu(player);
        if (menu != null) {
            menu.category = null;
            menu.secretPage = true;
            menu.page = 0;
            redraw(player);
        }
    }

    void sellSecretEntry(Player player, PriceBook.Entry entry) {
        if (!secretEntries().contains(entry)) {
            player.sendMessage(PREFIX + "§cАссортимент тайного купца уже обновился.");
            openSecret(player);
            return;
        }
        long[] result = sell(player, e -> e == entry, SECRET_PRICE_FACTOR);
        if (result[1] > 0) {
            player.sendMessage(PREFIX + "§dТайный купец купил §f" + entry.name + " §7× §f" + result[0]
                    + " §dза §e" + result[1] + " §6" + currency);
        } else {
            player.sendMessage(PREFIX + "§cУ тебя нет: §f" + entry.name);
        }
        redraw(player);
    }

    boolean swapHalves() {
        return swapHalves;
    }

    String currency() {
        return currency;
    }

    Session session(Player player) {
        return sessions.get(player.getUniqueId());
    }

    Item icon(PriceBook.Entry entry) {
        Item icon = icons.get(entry.key);
        return icon != null ? icon : Icons.paper();
    }

    Item categoryIcon(PriceBook.Category category) {
        int[] parsed = PriceBook.parseKey(category.icon);
        if (parsed != null) {
            Item item = Icons.numeric(parsed[0], parsed[1]);
            if (Icons.valid(item)) {
                return item;
            }
        }
        return Icons.paper();
    }

    /** Whether the shop takes this stack: plain items only, nothing renamed or enchanted. */
    private boolean sellable(Item item) {
        return item != null && !item.isNull() && !item.hasCustomName() && !item.hasEnchantments()
                && !Icons.isMarked(item);
    }

    private PriceBook.Entry entryOf(Item item) {
        return sellable(item) ? book.find(item.getId(), item.getDamage()) : null;
    }

    Tally tally(Player player) {
        Tally tally = new Tally();
        for (Item item : player.getInventory().getContents().values()) {
            PriceBook.Entry entry = entryOf(item);
            if (entry != null) {
                tally.add(entry, item.getCount(), price(player, entry));
            }
        }
        return tally;
    }

    // ------------------------------------------------------------------ economy

    private String money(long amount) {
        return "§e" + amount + " §6" + currency;
    }

    long balance(UUID id) {
        if (survival != null) {
            try {
                return ((Number) survival.getClass().getMethod("getBalance", UUID.class).invoke(survival, id)).longValue();
            } catch (ReflectiveOperationException | RuntimeException error) {
                getLogger().error("Не удалось получить баланс из NEXORA_Survival", error);
            }
        }
        if (balances == null) {
            return 0;
        }
        return balances.getLong("balances." + id, getConfig().getLong("economy.start-balance", 100L));
    }

    private void deposit(Player player, long amount) {
        UUID id = player.getUniqueId();
        if (survival != null) {
            try {
                survival.getClass().getMethod("deposit", UUID.class, long.class).invoke(survival, id, amount);
                return;
            } catch (ReflectiveOperationException | RuntimeException error) {
                getLogger().error("Не удалось зачислить деньги в NEXORA_Survival", error);
            }
        }
        if (balances != null) {
            balances.set("balances." + id, balance(id) + amount);
            balances.set("names." + id, player.getName());
            balances.save();
        }
    }

    // ------------------------------------------------------------------ selling

    /** Takes everything the filter accepts out of the inventory and pays for it; returns {pieces, money}. */
    private long[] sell(Player player, Predicate<PriceBook.Entry> filter, double bonus) {
        long total = 0;
        long pieces = 0;
        for (Map.Entry<Integer, Item> slot : new HashMap<>(player.getInventory().getContents()).entrySet()) {
            Item item = slot.getValue();
            PriceBook.Entry entry = entryOf(item);
            if (entry == null || !filter.test(entry)) {
                continue;
            }
            pieces += item.getCount();
            total += (long) Math.ceil(price(player, entry) * bonus) * item.getCount();
            player.getInventory().clear(slot.getKey());
        }
        if (total > 0) {
            deposit(player, total);
        }
        return new long[]{pieces, total};
    }

    void sellEntry(Player player, PriceBook.Entry entry) {
        long[] result = sell(player, e -> e == entry, 1.0);
        if (result[1] > 0) {
            player.sendMessage(PREFIX + "§aПродано §f" + entry.name + " §7× §f" + result[0] + " §aза " + money(result[1]));
        } else {
            player.sendMessage(PREFIX + "§cУ тебя нет: §f" + entry.name);
        }
        redraw(player);
    }

    void sellDepartment(Player player, PriceBook.Category category) {
        long[] result = sell(player, e -> e.category == category, 1.0);
        if (result[1] > 0) {
            player.sendMessage(PREFIX + "§aОтдел принял §f" + result[0] + " шт. §aза " + money(result[1]));
        } else {
            player.sendMessage(PREFIX + "§cВ этом отделе нечего продавать.");
        }
        redraw(player);
    }

    void sellEverything(Player player) {
        long[] result = sell(player, e -> true, 1.0);
        if (result[1] > 0) {
            player.sendMessage(PREFIX + "§aПродано предметов: §f" + result[0] + " §aза " + money(result[1]));
        } else {
            player.sendMessage(PREFIX + "§cВ инвентаре нет товаров для продажи. Список: §e/prices");
        }
        redraw(player);
    }

    private void sellHand(Player player, String[] args) {
        Item hand = player.getInventory().getItemInHand();
        PriceBook.Entry entry = entryOf(hand);
        if (entry == null) {
            player.sendMessage(PREFIX + "§cЭтот предмет скупщик не берёт. Список цен: §e/prices");
            return;
        }
        int count = hand.getCount();
        if (args.length > 1) {
            try {
                count = Math.min(count, Math.max(0, Integer.parseInt(args[1])));
            } catch (NumberFormatException error) {
                player.sendMessage(PREFIX + "§cУкажи количество числом.");
                return;
            }
        }
        if (count <= 0) {
            return;
        }
        if (count >= hand.getCount()) {
            player.getInventory().setItemInHand(Item.get(0, 0, 0));
        } else {
            hand.setCount(hand.getCount() - count);
            player.getInventory().setItemInHand(hand);
        }
        long total = (long) price(player, entry) * count;
        deposit(player, total);
        player.sendMessage(PREFIX + "§aПродано §f" + entry.name + " §7× §f" + count + " §aза " + money(total));
    }

    // ------------------------------------------------------------------ commands

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (!name.equals("sell") && !name.equals("seller") && !name.equals("prices")) {
            return false;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cСкупщик доступен только игроку.");
            return true;
        }
        if (name.equals("sell") && args.length > 0) {
            if (args[0].equalsIgnoreCase("all")) {
                sellEverything(player);
            } else if (args[0].equalsIgnoreCase("hand")) {
                sellHand(player, args);
            } else {
                player.sendMessage("§e/sell §7— окно скупщика, §e/sell hand [количество] §7— продать то, что в руке, "
                        + "§e/sell all §7— продать всё.");
            }
            return true;
        }
        open(player);
        return true;
    }

    // ------------------------------------------------------------------ window

    /** Opens the shop window on its main page. */
    void open(Player player) {
        if (!player.isOnline()) {
            return;
        }
        Session session = sessions.computeIfAbsent(player.getUniqueId(), id -> new Session());
        if (session.current != null) {
            // The window may be open on the server only (the client lost it): close it and open a fresh one.
            SellerMenu old = session.current;
            session.current = null;
            closeServerWindow(player, old);
        }
        int token = ++session.token; // after the close above, which bumps the token itself
        try {
            showChests(player, session);
        } catch (IOException | RuntimeException error) {
            restoreLater(player, session);
            getLogger().error("Не удалось показать сундук скупщика для " + player.getName(), error);
            player.sendMessage(PREFIX + "§cНе удалось открыть скупщика. Подробности в консоли.");
            return;
        }
        SellerMenu menu = new SellerMenu(this, windowTitle);
        // The chat window is still open on the client for a moment after a command, and a chest cannot open
        // on top of it, so the window waits a little.
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (!player.isOnline() || session.token != token) {
                return;
            }
            session.current = menu;
            if (player.addWindow(menu) == -1) {
                session.current = null;
                restoreLater(player, session);
                player.sendMessage(PREFIX + "§cНе удалось открыть скупщика. Попробуй ещё раз.");
            }
        }, openDelay);
    }

    void openMain(Player player) {
        SellerMenu menu = currentMenu(player);
        if (menu != null) {
            menu.category = null;
            menu.secretPage = false;
            menu.page = 0;
            redraw(player);
        }
    }

    void openDepartment(Player player, PriceBook.Category category, int page) {
        SellerMenu menu = currentMenu(player);
        if (menu != null) {
            menu.category = category;
            menu.secretPage = false;
            menu.page = page;
            redraw(player);
        }
    }

    private SellerMenu currentMenu(Player player) {
        Session session = sessions.get(player.getUniqueId());
        return session == null ? null : session.current;
    }

    /** Draws the page the window is on and sends it to the client. */
    void draw(Player player, SellerMenu menu) {
        pages.draw(menu, player);
        menu.sendContents(player);
    }

    private void redraw(Player player) {
        SellerMenu menu = currentMenu(player);
        if (menu != null && player.isOnline()) {
            draw(player, menu);
        }
    }

    void closeWindow(Player player) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.current == null) {
            return;
        }
        SellerMenu menu = session.current;
        session.current = null;
        closeServerWindow(player, menu);
    }

    /**
     * Closes the window from the server side. SellerMenu (a ContainerInventory) sends the close packet itself,
     * marked as server initiated; here the window id is remembered, because the client answers with a close
     * packet of its own (see {@link #swallowCloseConfirmation}).
     */
    private void closeServerWindow(Player player, SellerMenu menu) {
        int windowId = player.getWindowId(menu);
        if (windowId >= 0) {
            Session session = sessions.get(player.getUniqueId());
            if (session != null) {
                long now = System.currentTimeMillis();
                session.serverClosed.values().removeIf(until -> until < now);
                session.serverClosed.put(windowId, now + 10_000L);
            }
        }
        player.removeWindow(menu);
    }

    /** Called by the window itself when it was closed, by the player or by the server. */
    void onWindowClosed(Player player, SellerMenu menu) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (session.current == menu) {
            session.current = null;
        }
        session.token++; // cancels a window that was about to open
        restoreLater(player, session);
        getServer().getScheduler().scheduleDelayedTask(this, () -> removeWindowItems(player), 2);
    }

    // ------------------------------------------------------------------ fake chests

    private void showChests(Player player, Session session) throws IOException {
        if (!session.placed) {
            choosePosition(player, session);
        }
        player.dataPacket(chestBlock(player, session.x, session.y, session.z));
        player.dataPacket(chestBlock(player, session.x + 1, session.y, session.z));
        player.dataPacket(chestData(session.x, session.y, session.z, session.x + 1, true));
        player.dataPacket(chestData(session.x + 1, session.y, session.z, session.x, false));
        session.placed = true;
    }

    private UpdateBlockPacket chestBlock(Player player, int x, int y, int z) {
        UpdateBlockPacket block = new UpdateBlockPacket();
        block.blockRuntimeId = GlobalBlockPalette.getOrCreateRuntimeId(player.protocol, BlockID.CHEST, 0);
        block.flags = UpdateBlockPacket.FLAG_ALL_PRIORITY;
        block.x = x;
        block.y = y;
        block.z = z;
        return block;
    }

    /**
     * Block entity of one half of the double chest. The two halves point at each other with pairx/pairz;
     * that pairing is what makes the client draw 54 slots instead of 27.
     */
    private BlockEntityDataPacket chestData(int x, int y, int z, int pairX, boolean lead) throws IOException {
        BlockEntityDataPacket data = new BlockEntityDataPacket();
        data.x = x;
        data.y = y;
        data.z = z;
        data.namedTag = NBTIO.write(new CompoundTag()
                .putString("id", BlockEntity.CHEST)
                .putInt("x", x).putInt("y", y).putInt("z", z)
                .putString("CustomName", windowTitle)
                .putInt("pairx", pairX).putInt("pairz", z)
                .putBoolean("pairlead", lead),
                ByteOrder.LITTLE_ENDIAN, true);
        return data;
    }

    /** A free spot a few blocks above the player; the real blocks there are restored afterwards anyway. */
    private void choosePosition(Player player, Session session) {
        Level level = player.getLevel();
        int px = player.getPosition().getFloorX();
        int py = player.getPosition().getFloorY();
        int pz = player.getPosition().getFloorZ();
        int min = level.getDimensionData().getMinHeight();
        int max = level.getDimensionData().getMaxHeight();
        int chosen = Math.max(min, Math.min(max - 1, py + 2));
        for (int dy = 2; dy <= 4; dy++) {
            int y = py + dy;
            if (y < min || y >= max) {
                continue;
            }
            if (isAir(level, px, y, pz) && isAir(level, px + 1, y, pz)) {
                chosen = y;
                break;
            }
        }
        session.level = level;
        session.x = px;
        session.y = chosen;
        session.z = pz;
    }

    private boolean isAir(Level level, int x, int y, int z) {
        return level.getBlock(new Vector3(x, y, z)).getId() == 0;
    }

    /** Puts the real blocks back shortly after the window was closed, unless a new window opens meanwhile. */
    private void restoreLater(Player player, Session session) {
        int token = session.token;
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (session.token != token || session.current != null || !session.placed) {
                return;
            }
            session.placed = false;
            if (!player.isOnline()) {
                return;
            }
            restore(player, session, session.x);
            restore(player, session, session.x + 1);
        }, 3);
    }

    private void restore(Player player, Session session, int x) {
        Level level = session.level != null ? session.level : player.getLevel();
        UpdateBlockPacket block = new UpdateBlockPacket();
        block.blockRuntimeId = GlobalBlockPalette.getOrCreateRuntimeId(player.protocol,
                level.getBlock(new Vector3(x, session.y, session.z)).getFullId());
        block.flags = UpdateBlockPacket.FLAG_ALL_PRIORITY;
        block.x = x;
        block.y = session.y;
        block.z = session.z;
        player.dataPacket(block);
    }

    // ------------------------------------------------------------------ clicks and safety

    /**
     * Handles clicks at the packet boundary: a click on a slot of the window arrives as an inventory
     * transaction whose raw action carries the exact window id and slot. Close packets of the client are
     * looked at here too (see {@link #swallowCloseConfirmation}).
     */
    @EventHandler
    public void onPacketReceive(DataPacketReceiveEvent event) {
        if (event.getPacket() instanceof ContainerClosePacket closed) {
            swallowCloseConfirmation(event, closed);
            return;
        }
        if (!(event.getPacket() instanceof InventoryTransactionPacket packet)
                || (packet.transactionType != InventoryTransactionPacket.TYPE_NORMAL
                && packet.transactionType != InventoryTransactionPacket.TYPE_MISMATCH)) {
            return;
        }
        Player player = event.getPlayer();
        SellerMenu menu = currentMenu(player);
        if (menu == null) {
            return;
        }
        int windowId = player.getWindowId(menu);
        if (windowId < 0) {
            return;
        }
        for (NetworkInventoryAction action : packet.actions) {
            if (action == null
                    || action.sourceType != NetworkInventoryAction.SOURCE_CONTAINER
                    || action.windowId != windowId
                    || action.inventorySlot < 0
                    || action.inventorySlot >= SellerMenu.SIZE) {
                continue;
            }
            // Never let a window item move into the player's inventory: the slot action is consumed
            // and the button runs.
            event.setCancelled();
            click(player, menu, action.inventorySlot);
            return;
        }
    }

    /**
     * After the server closed the window the client sends a ContainerClosePacket for that window id (some
     * 1.21+ clients send -1). The window is gone by then, so Nukkit-MOT would reply with a close packet marked
     * "response" that the client never asked for, which shows up as a PacketViolationWarning. The confirmation
     * needs no reply, so it is dropped here.
     */
    private void swallowCloseConfirmation(DataPacketReceiveEvent event, ContainerClosePacket packet) {
        Session session = sessions.get(event.getPlayer().getUniqueId());
        if (debug) {
            getLogger().info("[debug] ContainerClose от " + event.getPlayer().getName() + ": window=" + packet.windowId
                    + " serverInitiated=" + packet.wasServerInitiated + " type=" + packet.type
                    + " ждём подтверждения=" + (session == null ? "[]" : session.serverClosed.keySet()));
        }
        if (session == null || session.serverClosed.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        session.serverClosed.values().removeIf(until -> until < now);
        Integer key = session.serverClosed.containsKey(packet.windowId) ? Integer.valueOf(packet.windowId)
                : packet.windowId == -1 && !session.serverClosed.isEmpty()
                ? session.serverClosed.keySet().iterator().next() : null;
        if (key != null) {
            session.serverClosed.remove(key);
            event.setCancelled();
        }
    }

    @EventHandler
    public void onTransaction(InventoryTransactionEvent event) {
        for (InventoryAction action : event.getTransaction().getActionList()) {
            if (!(action instanceof SlotChangeAction slotAction)
                    || !(slotAction.getInventory() instanceof SellerMenu menu)) {
                continue;
            }
            // A chest click arrives as an inventory transaction; handle the slot here, while it is known
            // exactly which window was clicked.
            event.setCancelled();
            Player player = event.getTransaction().getSource();
            if (player != null) {
                click(player, menu, slotAction.getSlot());
            }
            return;
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory() instanceof SellerMenu menu)) {
            return;
        }
        event.setCancelled();
        Player player = event.getPlayer();
        if (player != null) {
            click(player, menu, event.getSlot());
        }
    }

    private void click(Player player, SellerMenu menu, int slot) {
        Session session = sessions.get(player.getUniqueId());
        if (session == null || session.current != menu) {
            return;
        }
        Button button = menu.buttonAt(slot);
        if (button == null || button.click() == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - session.lastClick < 250L) {
            return; // one physical click can reach several handlers; a double click must not sell twice
        }
        session.lastClick = now;
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (player.isOnline() && session.current == menu) {
                button.click().run(player);
            }
        }, 1);
    }

    /** Window items are decoration: they cannot be thrown out of the window either. */
    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (Icons.isMarked(event.getItem())) {
            event.setCancelled();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    /** Last line of defence: anything with the window marker is removed from the player's inventory. */
    private void removeWindowItems(Player player) {
        if (!player.isOnline()) {
            return;
        }
        for (Map.Entry<Integer, Item> entry : player.getInventory().getContents().entrySet()) {
            if (Icons.isMarked(entry.getValue())) {
                player.getInventory().clear(entry.getKey());
            }
        }
        if (Icons.isMarked(player.getCursorInventory().getItem(0))) {
            player.getCursorInventory().clear(0);
        }
    }
}
