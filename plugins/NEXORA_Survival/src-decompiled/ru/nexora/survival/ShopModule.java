package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.item.Item;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The coin shop (/shop) as a chest window. The main page shows the sections, a section shows its goods, and a
 * click on a good opens its page with the purchase buttons. All pages live in one window; moving between
 * them redraws the window and does not close it.
 *
 * The catalog is the file shop.yml: sections, goods, prices. A good is either an item (item: "id" or
 * "id:meta", count: pieces in a pack) or a piece of NEXORA gear (gear: "id", the price comes from the gear
 * unless the record has its own price).
 */
final class ShopModule {
    /** Version of the catalog that ships in the jar; an older shop.yml is replaced (the old one is kept). */
    // Keep in sync with shop.yml shop-version.
    private static final int CATALOG_VERSION = 10;
    /** The shop never sells for less than this multiple of the price the seller pays for the same item. */
    private static final double MIN_MARKUP = 1.5;
    private static final int[] PACKS = {1, 5, 10};
    private static final String PREFIX = "§6✦ NEXORA §8» ";
    /** Where the sections stand on the main page: three rows of three. */
    private static final int[] SPOTS = {11, 13, 15, 20, 22, 24, 29, 31, 33};
    /** Layouts for fewer sections, so the main page stays tidy: 7 sections go 4 + 3, 8 go 4 + 4. */
    private static final int[] SPOTS_5 = {10, 13, 16, 28, 31};
    private static final int[] SPOTS_7 = {10, 12, 14, 16, 20, 22, 24};
    private static final int[] SPOTS_8 = {10, 12, 14, 16, 28, 30, 32, 34};

    private static int[] spotsFor(int count) {
        return count == 5 ? SPOTS_5 : count == 7 ? SPOTS_7 : count == 8 ? SPOTS_8 : SPOTS;
    }
    private static final int PER_PAGE = 45;

    private final NEXORASurvival plugin;
    private final ChestService service;
    private final List<Section> sections = new ArrayList<>();
    private final Set<UUID> pendingPurchases = ConcurrentHashMap.newKeySet();

    /** What a window shows: the main page (section null), a section page, or a good. */
    private static final class View {
        Section section;
        Good good;
        int page;
    }

    private record Section(String id, String title, String hint, Item icon, List<Good> goods) {
    }

    private record Good(String name, String description, int price, int count, boolean single, Item icon,
                        Supplier<List<Item>> factory) {
    }

    ShopModule(NEXORASurvival plugin) {
        this.plugin = plugin;
        loadCatalog();
        Config settings = plugin.getConfig();
        this.service = new ChestService(plugin, settings.getString("shop.title", "§l§6МАГАЗИН"),
                settings.getInt("shop.open-delay-ticks", 12), settings.getBoolean("shop.swap-halves", false),
                settings.getBoolean("shop.debug", true), this::draw);
        this.service.register();
    }

    /** Opens the catalog from the NEXORA_Menus landing page. */
    void openRoot(Player player) {
        service.open(player, new View());
    }

    void shutdown() {
        service.shutdown();
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        if (!command.equals("shop")) {
            return false;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "§cКоманда доступна только игроку.");
            return true;
        }
        service.open(player, new View());
        return true;
    }

    // ------------------------------------------------------------------ catalog

    private void loadCatalog() {
        File file = new File(plugin.getDataFolder(), "shop.yml");
        if (file.exists()) {
            Config existing = new Config(file, Config.YAML);
            if (existing.getInt("shop-version", 0) < CATALOG_VERSION) {
                int oldVersion = existing.getInt("shop-version", 0);
                File backup = new File(plugin.getDataFolder(), "shop-old-v" + oldVersion + ".yml");
                int suffix = 2;
                while (backup.exists()) {
                    backup = new File(plugin.getDataFolder(), "shop-old-v" + oldVersion + "-" + suffix++ + ".yml");
                }
                if (!file.renameTo(backup)) {
                    plugin.getLogger().warning("Магазин: не удалось сохранить старый shop.yml как shop-old.yml");
                }
                plugin.getLogger().info("Магазин: каталог обновлён, прежний shop.yml сохранён в отдельную резервную копию.");
            }
        }
        plugin.saveResource("shop.yml", false);
        Config catalog = new Config(new File(plugin.getDataFolder(), "shop.yml"), Config.YAML);
        ConfigSection all = catalog.getSection("sections");
        List<String> problems = new ArrayList<>();
        for (String sectionId : all.getKeys(false)) {
            ConfigSection raw = all.getSection(sectionId);
            Item icon = iconOf(raw.getString("icon", "264"));
            List<Good> goods = new ArrayList<>();
            ConfigSection rawGoods = raw.getSection("goods");
            for (String goodId : rawGoods.getKeys(false)) {
                Good good = readGood(rawGoods.getSection(goodId), sectionId + "." + goodId, problems);
                if (good != null) {
                    goods.add(good);
                }
            }
            sections.add(new Section(sectionId, raw.getString("title", sectionId), raw.getString("hint", ""), icon, goods));
        }
        if (sections.size() > SPOTS.length) {
            problems.add("разделов больше " + SPOTS.length + ", лишние не поместятся на главную страницу");
        }
        for (String problem : problems) {
            plugin.getLogger().warning("Магазин: " + problem);
        }
        int goodsTotal = sections.stream().mapToInt(s -> s.goods().size()).sum();
        plugin.getLogger().info("Магазин: разделов " + sections.size() + ", товаров " + goodsTotal + ".");
    }

    private Good readGood(ConfigSection raw, String where, List<String> problems) {
        String gearId = raw.getString("gear", "");
        if (!gearId.isEmpty()) {
            GearModule.Gear gear = GearModule.lookup(gearId);
            if (gear == null) {
                problems.add("нет экипировки \"" + gearId + "\" (" + where + ")");
                return null;
            }
            int pieces = gear.armorSet() ? 4 : 1;
            int price = raw.getInt("price", gear.price());
            Item icon = ChestIcons.numeric(gear.itemId(), 0);
            return new Good(gear.name(), gear.description(), price, pieces, true, icon, () -> GearModule.createItems(gear));
        }
        int[] spec = parseItem(raw.getString("item", ""));
        if (spec == null) {
            problems.add("неверный предмет \"" + raw.getString("item", "") + "\" (" + where + ")");
            return null;
        }
        Item icon = ChestIcons.numeric(spec[0], spec[1]);
        if (!ChestIcons.valid(icon)) {
            problems.add("такого предмета нет в игре: " + spec[0] + ":" + spec[1] + " (" + where + ")");
            return null;
        }
        int count = Math.max(1, raw.getInt("count", 1));
        int price = raw.getInt("price", 0);
        if (price <= 0) {
            problems.add("цена должна быть больше нуля (" + where + ")");
            return null;
        }
        int sell = plugin.getConfig().getInt("economy.sell-prices." + spec[0] + ".price", 0);
        int floor = (int) Math.ceil(sell * (double) count * MIN_MARKUP);
        if (floor > price) {
            problems.add("цена \"" + clean(raw.getString("name", where)) + "\" поднята с " + price + " до " + floor
                    + ", иначе её можно было бы купить дешевле, чем продать скупщику");
            price = floor;
        }
        int meta = spec[1];
        int id = spec[0];
        return new Good(raw.getString("name", where), raw.getString("desc", ""), price, count, false, icon,
                () -> List.of(Item.get(id, meta, count)));
    }

    private static int[] parseItem(String text) {
        String[] parts = text.trim().split(":");
        try {
            if (parts.length == 1) {
                return new int[]{Integer.parseInt(parts[0]), 0};
            }
            if (parts.length == 2) {
                return new int[]{Integer.parseInt(parts[0]), Integer.parseInt(parts[1])};
            }
        } catch (NumberFormatException ignored) {
            // invalid record, the caller reports it
        }
        return null;
    }

    private static Item iconOf(String text) {
        int[] spec = parseItem(text);
        Item icon = spec == null ? null : ChestIcons.numeric(spec[0], spec[1]);
        return ChestIcons.valid(icon) ? icon : ChestIcons.paper();
    }

    // ------------------------------------------------------------------ pages

    private void draw(Player player, ChestWindow window) {
        View view = window.state instanceof View v ? v : new View();
        window.state = view;
        if (view.section == null) {
            drawMain(player, window);
        } else if (view.good == null) {
            drawSection(player, window, view);
        } else {
            drawGood(player, window, view);
        }
    }

    private void drawMain(Player player, ChestWindow window) {
        window.set(4, balanceItem(player), null);
        int[] spots = spotsFor(sections.size());
        for (int i = 0; i < sections.size() && i < spots.length; i++) {
            Section section = sections.get(i);
            Item item = ChestIcons.make(section.icon(), section.title(),
                    "§7" + section.hint(),
                    "§8Товаров: §7" + section.goods().size(),
                    "",
                    "§e▶ Открыть раздел");
            window.set(spots[i], item, p -> go(p, section, null, 0));
        }
        window.set(49, ChestIcons.make(ChestIcons.emeraldBlock(), "§l§aСкупщик",
                "§7Продать добычу, фермерские",
                "§7товары и трофеи за монеты",
                "",
                "§a▶ Открыть скупщика"), this::openSeller);
        window.set(53, ChestIcons.make(ChestIcons.barrier(), "§cЗакрыть"), service::close);
    }

    private void drawSection(Player player, ChestWindow window, View view) {
        Section section = view.section;
        List<Good> goods = section.goods();
        int pages = Math.max(1, (goods.size() + PER_PAGE - 1) / PER_PAGE);
        view.page = Math.max(0, Math.min(view.page, pages - 1));
        long balance = currentBalance(player);
        int first = view.page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && first + i < goods.size(); i++) {
            Good good = goods.get(first + i);
            boolean afford = balance >= good.price();
            Item item = ChestIcons.make(good.icon(), good.name(),
                    "§7" + good.description(),
                    "§7В пачке: §f" + sizeText(good),
                    "§7Цена: " + (afford ? "§e" : "§c") + fmt(good.price()) + " §6" + currency(),
                    "",
                    "§e▶ Нажми, чтобы выбрать");
            if (!good.single()) {
                item.setCount(Math.max(1, Math.min(good.count(), item.getMaxStackSize())));
            }
            window.set(i, item, p -> go(p, section, good, 0));
        }
        window.set(45, ChestIcons.make(ChestIcons.arrow(), "§e← В магазин"), p -> go(p, null, null, 0));
        if (view.page > 0) {
            int target = view.page - 1;
            window.set(47, ChestIcons.make(ChestIcons.paper(), "§7◀ Предыдущая страница",
                    "§8Страница " + (view.page + 1) + " из " + pages), p -> go(p, section, null, target));
        }
        window.set(49, ChestIcons.make(section.icon(), section.title(), "§7" + section.hint()), null);
        if (view.page < pages - 1) {
            int target = view.page + 1;
            window.set(51, ChestIcons.make(ChestIcons.paper(), "§7Следующая страница ▶",
                    "§8Страница " + (view.page + 1) + " из " + pages), p -> go(p, section, null, target));
        }
        window.set(52, balanceItem(player), null);
        window.set(53, ChestIcons.make(ChestIcons.barrier(), "§cЗакрыть"), service::close);
    }

    private void drawGood(Player player, ChestWindow window, View view) {
        Section section = view.section;
        Good good = view.good;
        long balance = currentBalance(player);
        Item shown = ChestIcons.make(good.icon(), good.name(),
                "§7" + good.description(),
                "§7В пачке: §f" + sizeText(good),
                "§7Цена пачки: §e" + fmt(good.price()) + " §6" + currency(),
                "§7Твой баланс: §f" + fmt(balance) + " §6" + currency());
        window.set(22, shown, null);
        int[] packs = good.single() ? new int[]{1} : PACKS;
        int[] spots = good.single() ? new int[]{31} : new int[]{29, 31, 33};
        for (int i = 0; i < packs.length; i++) {
            int pack = packs[i];
            long total = (long) good.price() * pack;
            boolean afford = balance >= total;
            String what = good.single() ? "Купить" : "Купить ×" + pack;
            Item button = ChestIcons.make(afford ? ChestIcons.greenPane() : ChestIcons.redPane(),
                    (afford ? "§a§l" : "§c§l") + what,
                    "§7Итого: " + (afford ? "§e" : "§c") + fmt(total) + " §6" + currency(),
                    good.single() ? "§7Выдаётся: §f" + sizeText(good) : "§7Предметов: §f" + (long) good.count() * pack,
                    afford ? "§7Останется: §f" + fmt(balance - total) : "§cНе хватает: " + fmt(total - balance),
                    "",
                    afford ? "§a▶ Нажми, чтобы купить" : "§8Не хватает монет");
            window.set(spots[i], button, p -> buy(p, good, pack));
        }
        window.set(45, ChestIcons.make(ChestIcons.arrow(), "§e← К разделу", "§7" + clean(section.title())),
                p -> go(p, section, null, 0));
        window.set(4, balanceItem(player), null);
        window.set(53, ChestIcons.make(ChestIcons.barrier(), "§cЗакрыть"), service::close);
    }

    private long currentBalance(Player player) {
        return plugin.economy().balance(player.getUniqueId(), () -> {
            if (player.isOnline() && service.window(player) != null) service.redraw(player);
        });
    }

    private Item balanceItem(Player player) {
        long balance = currentBalance(player);
        return ChestIcons.make(ChestIcons.gold(), "§6Твой баланс: §e" + fmt(balance) + " §6" + currency(),
                "§7Монеты можно заработать,",
                "§7продав добычу скупщику: §e/sell");
    }

    private void go(Player player, Section section, Good good, int page) {
        ChestWindow window = service.window(player);
        if (window == null || !(window.state instanceof View view)) {
            return;
        }
        view.section = section;
        view.good = good;
        view.page = page;
        service.redraw(player);
    }

    /** The seller is a window of its own: this one closes first and the command runs when the chests are restored. */
    private void openSeller(Player player) {
        service.close(player);
        plugin.getServer().getScheduler().scheduleDelayedTask(plugin, () -> {
            if (player.isOnline()) {
                plugin.getServer().dispatchCommand(player, "sell");
            }
        }, 8);
    }

    // ------------------------------------------------------------------ buying

    private void buy(Player player, Good good, int packs) {
        UUID playerId = player.getUniqueId();
        if (!pendingPurchases.add(playerId)) {
            player.sendMessage(PREFIX + "§eПредыдущая покупка ещё обрабатывается.");
            return;
        }
        long total = (long) good.price() * packs;
        List<Item> stacks = new ArrayList<>();
        for (int i = 0; i < packs; i++) {
            for (Item item : good.factory().get()) stacks.addAll(split(item));
        }
        if (!fits(player, stacks)) {
            pendingPurchases.remove(playerId);
            player.sendMessage(PREFIX + "§cНе хватает места в инвентаре. Освободи слоты и попробуй снова.");
            return;
        }
        player.sendMessage(PREFIX + "§7Проверяем оплату...");
        plugin.economy().withdraw(playerId, total, success -> {
            pendingPurchases.remove(playerId);
            if (!success) {
                if (player.isOnline()) {
                    player.sendMessage(PREFIX + "§cПокупка не прошла: недостаточно средств или ошибка экономики.");
                    service.redraw(player);
                }
                return;
            }
            if (!player.isOnline()) {
                plugin.economy().deposit(playerId, total);
                return;
            }
            for (Item stack : stacks) player.getInventory().addItem(stack);
            player.sendMessage(PREFIX + "§aКуплено: " + good.name()
                    + (good.single() ? "" : " §7×" + (long) good.count() * packs) + " §8за §e" + fmt(total) + " §6" + currency());
            service.redraw(player);
        });
    }

    private static List<Item> split(Item item) {
        List<Item> result = new ArrayList<>();
        int max = Math.max(1, item.getMaxStackSize());
        for (int left = item.getCount(); left > 0; ) {
            Item part = item.clone();
            part.setCount(Math.min(max, left));
            result.add(part);
            left -= part.getCount();
        }
        return result;
    }

    /** Whether the stacks fit into the inventory, checked on a copy so nothing is given out halfway. */
    private static boolean fits(Player player, List<Item> stacks) {
        int size = player.getInventory().getSize();
        Item[] slots = new Item[size];
        for (int i = 0; i < size; i++) {
            Item current = player.getInventory().getItem(i);
            slots[i] = current == null ? Item.get(0, 0, 0) : current.clone();
        }
        for (Item stack : stacks) {
            int left = stack.getCount();
            int max = Math.max(1, stack.getMaxStackSize());
            for (int i = 0; i < size && left > 0; i++) {
                Item slot = slots[i];
                if (slot.isNull() || !slot.equals(stack, true, true) || slot.getCount() >= max) {
                    continue;
                }
                int moved = Math.min(max - slot.getCount(), left);
                slot.setCount(slot.getCount() + moved);
                left -= moved;
            }
            for (int i = 0; i < size && left > 0; i++) {
                if (!slots[i].isNull()) {
                    continue;
                }
                Item placed = stack.clone();
                placed.setCount(Math.min(max, left));
                slots[i] = placed;
                left -= placed.getCount();
            }
            if (left > 0) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ text

    private String currency() {
        return plugin.getConfig().getString("economy.currency", "монет");
    }

    private static String sizeText(Good good) {
        if (good.single()) {
            return good.count() > 1 ? "комплект из " + good.count() + " частей" : "1 шт.";
        }
        return good.count() + " шт.";
    }

    private static String clean(String text) {
        return text.replaceAll("§.", "");
    }

    /** 1234567 -> "1 234 567". */
    private static String fmt(long value) {
        String digits = Long.toString(Math.abs(value));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (digits.length() - i) % 3 == 0) {
                out.append(' ');
            }
            out.append(digits.charAt(i));
        }
        return (value < 0 ? "-" : "") + out;
    }
}
