package ru.nexora.menus;

import cn.nukkit.Player;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.utils.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.Supplier;

/** All windows of the menu. Every method builds a fresh window, so the data on it is current. */
final class Pages {
    static final String SECTION_NAMES = "наборы (kits), магазин (shop), баланс (balance), дома (homes), "
            + "варпы (warps), телепорты (tp), игроки (players), полезное (utilities), кланы (clans), донат (donate)";

    private static final String TITLE = "§8✦ §6NEXORA §8| §0";
    private static final String LINE = "§8━━━━━━━━━━━━━━";
    /** The 28 slots inside the frame: rows 2 to 5, columns 2 to 8. */
    private static final int[] INNER = inner();

    private final NexoraMenus plugin;
    private final Survival survival;

    Pages(NexoraMenus plugin, Survival survival) {
        this.plugin = plugin;
        this.survival = survival;
    }

    private static int[] inner() {
        int[] slots = new int[28];
        int n = 0;
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                slots[n++] = row * 9 + col;
            }
        }
        return slots;
    }

    /** The window for /menu [section]; "" is the main window, null means there is no such section. */
    Supplier<ChestMenu> byName(Player player, String name) {
        switch (name) {
            case "":
            case "menu":
            case "main":
            case "меню":
                return () -> main(player);
            case "kits":
            case "kit":
            case "наборы":
            case "киты":
                return () -> kits(player, 0);
            case "shop":
            case "магазин":
                return () -> shop(player);
            case "balance":
            case "bal":
            case "баланс":
                return () -> balance(player);
            case "homes":
            case "home":
            case "дома":
                return () -> homes(player, 0);
            case "warps":
            case "warp":
            case "варпы":
                return () -> warps(player, 0);
            case "tp":
            case "teleports":
            case "телепорты":
                return () -> teleports(player);
            case "players":
            case "игроки":
                return () -> players(player, 0);
            case "utilities":
            case "utility":
            case "полезное":
            case "сервис":
                return () -> utilities(player);
            case "clans":
            case "clan":
            case "кланы":
                return () -> clans(player);
            case "farmer":
            case "фермер":
                return () -> farmer(player, 0);
            case "donate":
            case "донат":
            case "privileges":
            case "привилегии":
                return () -> donateCatalog(player);
            default:
                return null;
        }
    }

    // ------------------------------------------------------------------ building blocks

    private ChestMenu window(String title) {
        ChestMenu menu = new ChestMenu(plugin, TITLE + title);
        menu.frame();
        return menu;
    }

    private void header(ChestMenu menu, Item icon, String name, String... lore) {
        menu.set(4, Items.make(icon, name, lore), null);
    }

    /** Back and close buttons in the bottom row. */
    private void footer(ChestMenu menu, Supplier<ChestMenu> parent) {
        if (parent != null) {
            menu.set(45, Items.make(Items.arrow(), "§e← Назад", "§7Вернуться в предыдущее окно"),
                    p -> plugin.go(p, parent));
        }
        menu.set(53, Items.make(Items.barrier(), "§c✖ Закрыть", "§7Закрыть меню"), plugin::close);
    }

    private Click open(Supplier<ChestMenu> page) {
        return p -> plugin.go(p, page);
    }

    private Click command(String command) {
        return p -> plugin.run(p, command);
    }

    private String plain(String text) {
        return text.replaceAll("§.", "");
    }

    /** Puts the buttons into the inner slots, 28 per window, and adds the page arrows when needed. */
    private void fill(ChestMenu menu, List<Button> buttons, int page, IntFunction<ChestMenu> pageBuilder) {
        int pagesCount = Math.max(1, (buttons.size() + INNER.length - 1) / INNER.length);
        int current = Math.max(0, Math.min(page, pagesCount - 1));
        int from = current * INNER.length;
        for (int i = 0; i < INNER.length && from + i < buttons.size(); i++) {
            Button button = buttons.get(from + i);
            menu.set(INNER[i], button.item(), button.click());
        }
        if (pagesCount > 1) {
            menu.set(49, Items.make(Items.paper(), "§7Страница §f" + (current + 1) + "§7 из §f" + pagesCount), null);
            if (current > 0) {
                int target = current - 1;
                menu.set(48, Items.make(Items.arrow(), "§e◀ Назад", "§7Страница " + (target + 1)),
                        p -> plugin.go(p, () -> pageBuilder.apply(target)));
            }
            if (current < pagesCount - 1) {
                int target = current + 1;
                menu.set(50, Items.make(Items.arrow(), "§eВперёд ▶", "§7Страница " + (target + 1)),
                        p -> plugin.go(p, () -> pageBuilder.apply(target)));
            }
        }
    }

    private void notAvailable(ChestMenu menu) {
        menu.set(22, Items.make(Items.redstone(), "§cРаздел недоступен",
                "§7Плагин §fNEXORA_Survival§7 не найден или устарел.",
                "§7Обнови его до версии с поддержкой меню."), null);
    }

    private String coins(long value) {
        return value < 0 ? "—" : String.format("%,d", value).replace(',', ' ');
    }

    // ------------------------------------------------------------------ main window

    ChestMenu main(Player player) {
        ChestMenu menu = window("Меню");
        long balance = survival.balance(player.getUniqueId());
        header(menu, Items.star(), "§6§lNEXORA", "§7Игрок: §f" + player.getName(),
                "§7Монеты: §6" + coins(balance), "", "§8Выбери раздел");

        menu.set(20, section(Items.chest(), "§e§lНаборы", "Получить набор", "ежедневный, стартовый и PvP-наборы"),
                open(() -> kits(player, 0)));
        menu.set(22, section(Items.emerald(), "§a§lМагазин", "Купить предметы за монеты", "категории и товары"),
                open(() -> shop(player)));
        menu.set(24, section(Items.gold(), "§6§lБаланс", "Монеты и перевод", "баланс, топ богачей"),
                open(() -> balance(player)));
        menu.set(29, section(Items.bed(), "§b§lМои дома", "Дома и телепорт домой", "список и создание"),
                open(() -> homes(player, 0)));
        menu.set(31, section(Items.pearl(), "§d§lВарпы", "Точки телепортации сервера", "арена, шахта и другие"),
                open(() -> warps(player, 0)));
        menu.set(33, section(Items.compass(), "§a§lТелепорты", "Спавн, дома, варпы", "телепорт к игроку"),
                open(() -> teleports(player)));
        menu.set(39, section(Items.compass(), "§b§lПолезное", "Статус и информация", "пинг, рядом, правила, время"),
                open(() -> utilities(player)));
        menu.set(40, section(Items.banner(), "§9§lКланы", "Управление кланом", "создание, приглашения, список"),
                open(() -> clans(player)));
        menu.set(38, section(Items.star(), "§d§lДонат", "Привилегии NEXORA", "описание и возможности рангов"),
                open(() -> donateCatalog(player)));
        footer(menu, null);
        return menu;
    }

    private Item section(Item icon, String name, String line1, String line2) {
        return Items.make(icon, name, "§7" + line1, "§8" + line2, "", "§eНажми, чтобы открыть");
    }

    // ------------------------------------------------------------------ utilities

    ChestMenu utilities(Player player) {
        ChestMenu menu = window("Полезное");
        footer(menu, () -> main(player));
        header(menu, Items.compass(), "§b§lПолезные команды",
                "§7Быстрая информация и инструменты игрока",
                "§8Выбери действие");
        menu.set(20, Items.make(Items.compass(), "§a§lМой пинг",
                "§7Показывает задержку до сервера", "", "§eНажми, чтобы выполнить /ping"), command("ping"));
        menu.set(22, Items.make(Items.compass(), "§b§lИгроки рядом",
                "§7Показывает игроков поблизости", "§8Радиус по умолчанию: 100 блоков",
                "", "§eНажми, чтобы выполнить /near"), command("near"));
        menu.set(24, Items.make(Items.paper(), "§e§lПравила сервера",
                "§7Посмотреть правила проекта", "", "§eНажми, чтобы открыть /rules"), command("rules"));
        menu.set(29, Items.make(Items.paper(), "§d§lМоё время",
                "§7Сколько времени ты провёл на сервере", "", "§eНажми, чтобы выполнить /playtime"), command("playtime"));
        menu.set(31, Items.make(Items.head(), "§f§lИстория игроков",
                "§7Выбери игрока, чтобы проверить", "§7его онлайн-статус и активность",
                "", "§eНажми, чтобы открыть список"), open(() -> players(player, 0)));
        menu.set(33, Items.make(Items.nameTag(), "§6§lСтатус AFK",
                "§7Включить или выключить статус AFK", "", "§eНажми, чтобы выполнить /afk"), command("afk"));
        menu.set(38, Items.make(Items.arrow(), "§a§lВернуться назад",
                "§7Вернуться к последней точке", "", "§eНажми, чтобы выполнить /back"), command("back"));
        menu.set(40, Items.make(Items.pearl(), "§d§lСлучайная телепортация",
                "§7Найти безопасное случайное место", "", "§eНажми, чтобы выполнить /rtp"), command("rtp"));
        menu.set(42, Items.make(Items.chest(), "§6§lЭндер-сундук",
                "§7Открыть личное хранилище", "", "§eНажми, чтобы выполнить /enderchest"), command("enderchest"));
        menu.set(43, Items.make(Items.barrier(), "§c§lУдалить предмет",
                "§7Безопасно очистить предмет в руке", "§8Попросит подтверждение",
                "", "§eНажми, чтобы выполнить /trash"), command("trash"));
        return menu;
    }

    // ------------------------------------------------------------------ kits

    ChestMenu kits(Player player, int page) {
        ChestMenu menu = window("Наборы");
        footer(menu, () -> main(player));
        List<Map<String, Object>> rows = survival.kits(player);
        if (rows == null) {
            notAvailable(menu);
            return menu;
        }
        int ready = 0;
        List<Button> buttons = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            if (number(row.get("state")) == 0) {
                ready++;
            }
            buttons.add(kitButton(player, row));
        }
        header(menu, Items.chest(), "§6§lНаборы", "§7Можно забрать сейчас: §a" + ready + "§7 из §f" + rows.size(),
                "", "§8Выбери набор, чтобы посмотреть состав");
        if (buttons.isEmpty()) {
            menu.set(22, Items.make(Items.paper(), "§7Наборов пока нет"), null);
        }
        fill(menu, buttons, page, target -> kits(player, target));
        return menu;
    }

    @SuppressWarnings("unchecked")
    private Button kitButton(Player player, Map<String, Object> row) {
        String id = String.valueOf(row.get("id"));
        String name = String.valueOf(row.get("name"));
        int state = number(row.get("state"));
        int hours = number(row.get("hours"));
        Item icon = row.get("icon") instanceof Item item ? item : Items.chest();
        List<String> perks = (List<String>) row.get("perks");
        List<String> contents = (List<String>) row.get("contents");

        List<String> lore = new ArrayList<>();
        lore.add("§7Статус: " + row.get("status"));
        lore.add("§7Повтор: §f" + (hours <= 0 ? "один раз" : "раз в " + hours + " ч."));
        if (perks != null && !perks.isEmpty()) {
            lore.add("§7Эффекты: §f" + String.join("§7, §f", perks));
        }
        if (contents != null && !contents.isEmpty()) {
            lore.add("");
            lore.add("§7Состав:");
            int shown = Math.min(8, contents.size());
            lore.addAll(contents.subList(0, shown));
            if (contents.size() > shown) {
                lore.add("§8…и ещё " + (contents.size() - shown));
            }
        }
        lore.add("");
        lore.add("§eНажми, чтобы открыть");
        String title = state == 3 ? "§8§l" + plain(name) : "§l" + name;
        return new Button(Items.make(icon, title, lore.toArray(new String[0])),
                open(() -> kitPreview(player, id)));
    }

    /** What is inside one kit: the real items (with their enchantments) and a button to take it. */
    ChestMenu kitPreview(Player player, String id) {
        ChestMenu menu = window("Набор");
        Supplier<ChestMenu> back = () -> kits(player, 0);
        footer(menu, back);
        List<Map<String, Object>> rows = survival.kits(player);
        Map<String, Object> row = null;
        if (rows != null) {
            for (Map<String, Object> candidate : rows) {
                if (id.equals(String.valueOf(candidate.get("id")))) {
                    row = candidate;
                }
            }
        }
        List<Item> items = survival.kitItems(id);
        if (row == null || items == null) {
            notAvailable(menu);
            return menu;
        }
        String name = String.valueOf(row.get("name"));
        int state = number(row.get("state"));
        int hours = number(row.get("hours"));
        @SuppressWarnings("unchecked")
        List<String> perks = (List<String>) row.get("perks");

        List<String> lore = new ArrayList<>();
        lore.add("§7Статус: " + row.get("status"));
        lore.add("§7Повтор: §f" + (hours <= 0 ? "один раз" : "раз в " + hours + " ч."));
        if (perks != null && !perks.isEmpty()) {
            lore.add("§7Эффекты: §f" + String.join("§7, §f", perks));
        }
        Item icon = row.get("icon") instanceof Item item ? item : Items.chest();
        header(menu, icon, "§l" + name, lore.toArray(new String[0]));

        // The kit items themselves; the marker keeps them in the window.
        for (int i = 0; i < INNER.length && i < items.size(); i++) {
            Item shown = items.get(i).clone();
            menu.set(INNER[i], Items.mark(shown), null);
        }
        if (items.size() > INNER.length) {
            menu.set(51, Items.make(Items.paper(), "§7…и ещё §f" + (items.size() - INNER.length) + "§7 предметов"), null);
        }

        if (state == 0) {
            menu.set(49, Items.make(Items.emerald(), "§a§lЗабрать набор", "§7Все предметы попадут в инвентарь,",
                    "§7что не поместится, упадёт рядом.", "", "§eНажми, чтобы забрать"), p -> {
                boolean ok = survival.claimKit(p, id);
                p.sendTip(ok ? "§a✔ Набор получен: " + name : "§c✖ Набор сейчас недоступен");
                plugin.go(p, () -> kits(p, 0));
            });
        } else {
            menu.set(49, Items.make(Items.redstone(), "§cСейчас недоступен", "§7Статус: " + row.get("status")), null);
        }
        return menu;
    }

    private int number(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    // ------------------------------------------------------------------ homes and warps

    ChestMenu homes(Player player, int page) {
        ChestMenu menu = window("Мои дома");
        footer(menu, () -> main(player));
        List<String> names = survival.homes(player);
        if (names == null) {
            notAvailable(menu);
            return menu;
        }
        header(menu, Items.bed(), "§b§lМои дома", "§7Дома: §f" + names.size() + "§7/§f" + survival.homesLimit(player),
                "", "§8Нажми на дом, чтобы телепортироваться");
        List<Button> buttons = new ArrayList<>();
        for (String name : names) {
            buttons.add(new Button(Items.make(Items.bed(), "§a§l" + name, "§7Телепорт в этот дом", "",
                    "§eНажми, чтобы телепортироваться"), command("home " + name)));
        }
        if (buttons.isEmpty()) {
            menu.set(22, Items.make(Items.paper(), "§7Домов пока нет", "§7Нажми «Создать дом» внизу."), null);
        }
        fill(menu, buttons, page, target -> homes(player, target));
        menu.set(47, Items.make(Items.nameTag(), "§a§lСоздать дом здесь", "§7Дом «home» в твоей текущей точке.",
                "§8Свое имя: §f/sethome <имя>", "", "§eНажми, чтобы создать"), command("sethome"));
        return menu;
    }

    ChestMenu warps(Player player, int page) {
        ChestMenu menu = window("Варпы");
        footer(menu, () -> main(player));
        List<String> names = survival.warps();
        if (names == null) {
            notAvailable(menu);
            return menu;
        }
        header(menu, Items.pearl(), "§d§lВарпы", "§7Доступно точек: §f" + names.size(), "", "§8Нажми на варп, чтобы телепортироваться");
        List<Button> buttons = new ArrayList<>();
        for (String name : names) {
            buttons.add(new Button(Items.make(Items.pearl(), "§d§l" + name, "§7Телепорт на варп", "",
                    "§eНажми, чтобы телепортироваться"), command("warp " + name)));
        }
        if (buttons.isEmpty()) {
            menu.set(22, Items.make(Items.paper(), "§7Варпов пока нет"), null);
        }
        fill(menu, buttons, page, target -> warps(player, target));
        return menu;
    }

    // ------------------------------------------------------------------ teleports

    ChestMenu teleports(Player player) {
        ChestMenu menu = window("Телепорты");
        footer(menu, () -> main(player));
        header(menu, Items.compass(), "§a§lТелепорты", "§7Спавн, дома, варпы и игроки");
        menu.set(20, section(Items.compass(), "§a§lСпавн", "Вернуться на спавн", "команда /spawn"), command("spawn"));
        menu.set(22, section(Items.bed(), "§b§lМои дома", "Телепорт домой", "список домов"), open(() -> homes(player, 0)));
        menu.set(24, section(Items.pearl(), "§d§lВарпы", "Точки сервера", "список варпов"), open(() -> warps(player, 0)));
        menu.set(29, section(Items.head(), "§e§lК игроку", "Отправить запрос на телепорт", "выбор из списка онлайн"),
                open(() -> players(player, 0)));
        menu.set(31, Items.make(Items.emerald(), "§a§lПринять запрос", "§7Принять телепорт к тебе", "", "§eНажми, чтобы принять"),
                command("tpaccept"));
        menu.set(33, Items.make(Items.redstone(), "§c§lОтклонить запрос", "§7Отказать в телепорте", "", "§eНажми, чтобы отклонить"),
                command("tpdeny"));
        return menu;
    }

    ChestMenu players(Player player, int page) {
        ChestMenu menu = window("Игроки");
        footer(menu, () -> teleports(player));
        List<Button> buttons = new ArrayList<>();
        for (Player online : plugin.getServer().getOnlinePlayers().values()) {
            if (online.getUniqueId().equals(player.getUniqueId())) {
                continue;
            }
            // a nickname with a space cannot be typed in a command, the first word is enough to find the player
            String target = online.getName().split(" ")[0];
            buttons.add(new Button(Items.make(Items.head(), "§f§l" + online.getName(), "§7Запрос на телепорт к игроку", "",
                    "§eНажми, чтобы отправить запрос"), command("tpa " + target)));
        }
        header(menu, Items.head(), "§e§lИгроки онлайн", "§7Кроме тебя: §f" + buttons.size(), "",
                "§8Выбери игрока, чтобы отправить запрос /tpa");
        if (buttons.isEmpty()) {
            menu.set(22, Items.make(Items.paper(), "§7Других игроков онлайн нет"), null);
        }
        fill(menu, buttons, page, target -> players(player, target));
        return menu;
    }

    // ------------------------------------------------------------------ shop, balance, clans

    ChestMenu shop(Player player) {
        ChestMenu menu = window("Магазин");
        footer(menu, () -> main(player));
        header(menu, Items.emerald(), "§a§lМагазин", "§7Покупки за монеты");
        menu.set(22, Items.make(Items.emerald(), "§a§lОткрыть магазин", "§7Категории и товары магазина", "",
                "§eНажми, чтобы открыть"), command("shop"));
        menu.set(31, Items.make(Items.paper(), "§7Подсказка", "§8Монеты зарабатываются на сервере,",
                "§8баланс и перевод — в разделе «Баланс»."), null);
        return menu;
    }
    ChestMenu balance(Player player) {
        ChestMenu menu = window("Баланс");
        footer(menu, () -> main(player));
        long balance = survival.balance(player.getUniqueId());
        header(menu, Items.gold(), "§6§lБаланс", "§7Твои монеты: §6" + coins(balance));
        menu.set(20, Items.make(Items.gold(), "§6§lМой баланс", "§7Показать баланс в чате", "", "§eНажми, чтобы показать"),
                command("balance"));
        menu.set(24, Items.make(Items.emerald(), "§a§lТоп богачей", "§7Рейтинг игроков по монетам", "", "§eНажми, чтобы открыть"),
                command("baltop"));
        menu.set(31, Items.make(Items.paper(), "§7Перевод монет", "§8Команда: §f/pay <ник> <сумма>"), null);
        return menu;
    }

    ChestMenu clans(Player player) {
        ChestMenu menu = window("Кланы");
        footer(menu, () -> main(player));
        header(menu, Items.banner(), "§9§lКланы", "§7Свой клан, приглашения и список");
        menu.set(20, Items.make(Items.banner(), "§9§lМеню клана", "§7Управление твоим кланом", "", "§eНажми, чтобы открыть"),
                command("clan"));
        menu.set(22, Items.make(Items.paper(), "§b§lСписок кланов", "§7Все кланы сервера", "", "§eНажми, чтобы открыть"),
                command("clan list"));
        menu.set(24, Items.make(Items.compass(), "§e§lМой клан", "§7Информация о твоём клане", "", "§eНажми, чтобы открыть"),
                command("clan info"));
        menu.set(31, Items.make(Items.paper(), "§7Все команды клана", "§8Команда: §f/clan help"), command("clan help"));
        return menu;
    }

    // ------------------------------------------------------------------ donate catalogue and dungeons

    private Config donateConfig() {
        Plugin donate = plugin.getServer().getPluginManager().getPlugin("NEXORA_Donate");
        if (donate == null || !donate.isEnabled()) return null;
        try {
            Object value = donate.getClass().getMethod("getConfig").invoke(donate);
            return value instanceof Config config ? config : null;
        } catch (ReflectiveOperationException | RuntimeException error) {
            plugin.getLogger().warning("Не удалось прочитать каталог NEXORA_Donate: " + error);
            return null;
        }
    }

    private Item donateIcon(String id) {
        switch (id.toLowerCase(java.util.Locale.ROOT)) {
            case "vip": return Items.stack("minecraft:diamond", 264, 0);
            case "premium": return Items.stack("minecraft:lapis_lazuli", 351, 4);
            case "creative": return Items.stack("minecraft:ender_eye", 381, 0);
            case "king": return Items.stack("minecraft:obsidian", 49, 0);
            case "phoenix": return Items.stack("minecraft:glowstone_dust", 348, 0);
            case "griefer": return Items.stack("minecraft:bone", 352, 0);
            case "magister": return Items.stack("minecraft:totem_of_undying", 449, 0);
            case "creator": return Items.star();
            case "guardians": return Items.stack("minecraft:emerald_block", 133, 0);
            default: return Items.star();
        }
    }

    ChestMenu donateCatalog(Player player) {
        ChestMenu menu = window("Донат");
        footer(menu, () -> main(player));
        Config cfg = donateConfig();
        if (cfg == null) {
            notAvailable(menu);
            return menu;
        }
        List<String> ids = cfg.getStringList("display-order");
        List<Button> buttons = new ArrayList<>();
        for (String id : ids) {
            String path = "privileges." + id;
            if (!cfg.exists(path + ".label")) continue;
            String label = cfg.getString(path + ".label", id);
            String shortInfo = cfg.getString(path + ".short", "");
            String price = cfg.getString(path + ".price", "§eСкоро на сайте");
            buttons.add(new Button(Items.make(donateIcon(id), label,
                    shortInfo.isEmpty() ? "§7Привилегия NEXORA" : "§7" + shortInfo,
                    "§7Стоимость: " + price,
                    "§7Точек дома: §f" + cfg.getInt(path + ".homes", 3),
                    "§7Команд открыто: §f" + cfg.getStringList(path + ".commands").size(),
                    "", "§eНажми, чтобы посмотреть возможности"),
                    open(() -> donateDetails(player, id))));
        }
        header(menu, Items.star(), "§d§lДонат NEXORA",
                "§7Выбери привилегию и посмотри её возможности",
                "§8Покупка доступна согласно настройкам сервера");
        if (buttons.isEmpty()) menu.set(22, Items.make(Items.paper(), "§7Каталог пока пуст"), null);
        fill(menu, buttons, 0, target -> donateCatalog(player));
        return menu;
    }

    ChestMenu donateDetails(Player player, String id) {
        ChestMenu menu = window("Привилегия");
        footer(menu, () -> donateCatalog(player));
        Config cfg = donateConfig();
        String path = "privileges." + id;
        if (cfg == null || !cfg.exists(path + ".label")) {
            menu.set(22, Items.make(Items.redstone(), "§cПривилегия не найдена"), null);
            return menu;
        }
        String label = cfg.getString(path + ".label", id);
        String description = cfg.getString(path + ".description", "§7Описание скоро появится.");
        String price = cfg.getString(path + ".price", "§eСкоро на сайте");
        List<String> benefits = cfg.getStringList(path + ".benefits");
        List<String> commands = cfg.getStringList(path + ".commands");
        String commandLine = commands.isEmpty() ? "§8Нет дополнительных команд" : "§f" + String.join("§7, §f", commands);
        header(menu, donateIcon(id), label, "§7" + description,
                "§7Домов: §f" + cfg.getInt(path + ".homes", 3),
                "§7Команды: " + commandLine, "", "§8ВОЗМОЖНОСТИ");
        List<Button> rows = new ArrayList<>();
        for (String benefit : benefits) {
            rows.add(new Button(Items.make(Items.emerald(), "§f" + benefit), null));
        }
        // Keep donor cosmetics as a separate, actionable entry in the main chest menu.
        rows.add(new Button(Items.make(Items.stack("minecraft:glowstone_dust", 348, 0),
                "§d§lПерсональная аура",
                "§7Косметическая частица вокруг персонажа",
                "§7Можно включить или отключить в любой момент",
                "", "§eНажми, чтобы переключить — /aura"),
                command("aura")));
        if (rows.isEmpty()) menu.set(22, Items.make(Items.paper(), "§7Описание возможностей скоро появится"), null);
        fill(menu, rows, 0, target -> donateDetails(player, id));
        menu.set(49, Items.make(Items.gold(), "§6§lСтоимость: " + price,
                cfg.getBoolean("purchase-enabled", false)
                        ? "§7Следуй инструкции сервера для покупки."
                        : "§8Покупка появится после запуска сайта NEXORA."), null);
        return menu;
    }



    // ------------------------------------------------------------------ farmer

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> farmerRows(Player player) {
        Plugin npc = plugin.getServer().getPluginManager().getPlugin("NEXORA_NPC");
        if (npc == null || !npc.isEnabled()) return null;
        try {
            Object value = npc.getClass().getMethod("farmerMenuRows", Player.class).invoke(npc, player);
            return value instanceof List<?> ? (List<Map<String, Object>>) value : null;
        } catch (ReflectiveOperationException | RuntimeException error) {
            plugin.getLogger().warning("Farmer menu bridge: " + error);
            return null;
        }
    }

    private int farmerCompleted(Player player) {
        Plugin npc = plugin.getServer().getPluginManager().getPlugin("NEXORA_NPC");
        if (npc == null || !npc.isEnabled()) return 0;
        try {
            Object value = npc.getClass().getMethod("farmerMenuCompleted", Player.class).invoke(npc, player);
            return value instanceof Number n ? n.intValue() : 0;
        } catch (ReflectiveOperationException | RuntimeException ignored) { return 0; }
    }

    private boolean farmerClaim(Player player, String id) {
        Plugin npc = plugin.getServer().getPluginManager().getPlugin("NEXORA_NPC");
        if (npc == null || !npc.isEnabled()) return false;
        try {
            Object value = npc.getClass().getMethod("farmerMenuClaim", Player.class, String.class)
                    .invoke(npc, player, id);
            return Boolean.TRUE.equals(value);
        } catch (ReflectiveOperationException | RuntimeException error) {
            plugin.getLogger().warning("Farmer claim bridge: " + error);
            player.sendMessage("§cНе удалось сдать урожай. Проверь NEXORA_NPC.");
            return false;
        }
    }

    private String farmerLast(Player player) {
        Plugin npc = plugin.getServer().getPluginManager().getPlugin("NEXORA_NPC");
        if (npc == null || !npc.isEnabled()) return "";
        try {
            Object value = npc.getClass().getMethod("farmerMenuLast", Player.class).invoke(npc, player);
            return value == null ? "" : String.valueOf(value);
        } catch (ReflectiveOperationException | RuntimeException ignored) { return ""; }
    }

    private String text(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value == null ? "" : String.valueOf(value);
    }

    private int number(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value instanceof Number n ? n.intValue() : 0;
    }

    ChestMenu farmer(Player player, int page) {
        ChestMenu menu = window("Фермер");
        footer(menu, () -> main(player));
        List<Map<String, Object>> rows = farmerRows(player);
        if (rows == null) {
            header(menu, Items.chest(), "§a§lФермер", "§cNEXORA_NPC не найден или не поддерживает меню.");
            return menu;
        }
        int done = farmerCompleted(player);
        header(menu, Items.stack("minecraft:hay_block", 170, 0), "§a§lФЕРМЕРСКАЯ ГИЛЬДИЯ",
                "§7Прогресс: §a" + done + "§7/§f" + rows.size() + " заданий",
                "§7Этап: §e" + Math.min(5, done / 8 + 1) + " §8| §7Каждые 8 заданий — новый этап",
                "", "§8Зелёные доступны, серые закрыты");
        List<Button> buttons = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String id = text(row, "id");
            String title = text(row, "title");
            String category = text(row, "category");
            int have = number(row, "have"), amount = number(row, "amount");
            boolean claimed = Boolean.TRUE.equals(row.get("claimed"));
            boolean unlocked = Boolean.TRUE.equals(row.get("unlocked"));
            String state = claimed ? "§a✔ Выполнено" : !unlocked ? "§8🔒 Закрыто" : "§e" + Math.min(have, amount) + "/" + amount;
            Item icon;
            try { icon = Item.fromString("minecraft:" + text(row, "item")); }
            catch (RuntimeException error) { icon = null; }
            if (icon == null || icon.isNull()) icon = Items.stack("minecraft:wheat", 296, 0);
            if (claimed) icon = Items.stack("minecraft:lime_dye", 351, 10);
            if (!unlocked && !claimed) icon = Items.barrier();
            Item button = Items.make(icon, (claimed ? "§a" : unlocked ? "§f" : "§8") + title,
                    "§7Категория: §f" + category, "§7Прогресс: " + state,
                    "§7Награда: §6" + text(row, "coins") + " монет",
                    "", unlocked && !claimed ? "§eНажми, чтобы открыть задание" : "§8Недоступно");
            buttons.add(new Button(button, unlocked && !claimed
                    ? p -> plugin.go(p, () -> farmerQuest(p, id)) : null));
        }
        fill(menu, buttons, page, target -> farmer(player, target));
        return menu;
    }

    private ChestMenu farmerQuest(Player player, String id) {
        ChestMenu menu = window("Задание фермера");
        footer(menu, () -> farmer(player, 0));
        List<Map<String, Object>> rows = farmerRows(player);
        Map<String, Object> row = null;
        if (rows != null) for (Map<String, Object> candidate : rows) {
            if (id.equals(text(candidate, "id"))) { row = candidate; break; }
        }
        if (row == null) {
            header(menu, Items.barrier(), "§cЗадание не найдено");
            return menu;
        }
        int have = number(row, "have"), amount = number(row, "amount");
        boolean unlocked = Boolean.TRUE.equals(row.get("unlocked"));
        boolean claimed = Boolean.TRUE.equals(row.get("claimed"));
        header(menu, Items.stack("minecraft:hay_block", 170, 0), "§a§l" + text(row, "title"),
                "§7Этап: §e" + text(row, "stage") + "§8/§75",
                "§7" + text(row, "description"),
                "", "§7Предметы: §f" + text(row, "item"),
                "§7Нужно: §e" + amount + " §8| §7У тебя: §e" + have + "/" + amount,
                "§7Награда: §6" + text(row, "coins") + " монет §8+ §a" + text(row, "xp") + " опыта",
                "", claimed ? "§aЗадание уже выполнено" : !unlocked ? "§8Сначала выполни предыдущие задания" :
                        have >= amount ? "§eУрожай готов к сдаче" : "§cСобери недостающий урожай",
                "", "§7Последний результат: " + (farmerLast(player).isEmpty() ? "§8—" : farmerLast(player)));
        if (!claimed && unlocked) {
            menu.set(22, Items.make(Items.emerald(), have >= amount ? "§a§lСДАТЬ УРОЖАЙ" : "§e§lПРОВЕРИТЬ ЗАДАНИЕ",
                    "§7Списание произойдёт только если", "§7в инвентаре есть весь урожай."),
                    p -> {
                        plugin.getLogger().info("[Фермер] кнопка сдачи: " + p.getName() + " задание " + id);
                        boolean ok = farmerClaim(p, id);
                        plugin.getLogger().info("[Фермер] результат сдачи " + id + ": " + ok);
                        plugin.go(p, () -> ok ? farmer(p, 0) : farmerQuest(p, id));
                    });
        } else {
            menu.set(22, Items.make(claimed ? Items.stack("minecraft:lime_dye", 351, 10) : Items.barrier(),
                    claimed ? "§a§lВЫПОЛНЕНО" : "§8§lЗАКРЫТО"), null);
        }
        menu.set(31, Items.make(Items.arrow(), "§e← К списку заданий"), p -> plugin.go(p, () -> farmer(p, 0)));
        return menu;
    }

}
