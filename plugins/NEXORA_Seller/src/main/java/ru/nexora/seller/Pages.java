package ru.nexora.seller;

import cn.nukkit.Player;
import cn.nukkit.item.Item;

import java.time.LocalDate;
import java.util.List;

/** Draws the seller's main, category and daily secret-merchant pages. */
final class Pages {
    private static final int[] SPOTS = {20, 22, 24, 29, 31, 33, 38, 40, 42};
    static final int PER_PAGE = 45;
    private final NexoraSeller plugin;

    Pages(NexoraSeller plugin) { this.plugin = plugin; }

    void draw(SellerMenu menu, Player player) {
        Tally tally = plugin.tally(player);
        menu.reset();
        if (menu.secretPage) secret(menu, player, tally);
        else if (menu.category == null) main(menu, player, tally);
        else department(menu, player, tally);
        menu.fillFrame();
    }

    private void main(SellerMenu menu, Player player, Tally tally) {
        menu.set(4, balanceItem(player, tally), null);
        List<PriceBook.Category> categories = plugin.book().categories();
        for (int i = 0; i < categories.size() && i < SPOTS.length; i++) {
            PriceBook.Category category = categories.get(i);
            int pieces = tally.pieces(category);
            Item item = Icons.make(plugin.categoryIcon(category), category.title,
                    "§7" + category.description,
                    "§8В списке: §7" + category.entries.size() + " §8предметов",
                    pieces > 0 ? "§7У тебя: §f" + pieces + " шт. §8(≈ §e" + tally.value(category) + "§8)"
                            : "§8У тебя ничего из этого нет", "", "§e▶ Открыть отдел");
            menu.set(SPOTS[i], item, p -> plugin.openDepartment(p, category, 0));
        }
        upgradeButton(menu, player, 47);
        menu.set(49, Icons.make(Icons.emeraldBlock(), "§l§aПродать всё",
                tally.pieces > 0 ? "§7Всё, что скупщик берёт из твоего инвентаря" : "§8Сейчас нечего продавать",
                tally.pieces > 0 ? "§7Штук: §f" + tally.pieces : "",
                tally.pieces > 0 ? "§7Выручка: §e" + tally.value + " §6" + plugin.currency() : "",
                "", tally.pieces > 0 ? "§a▶ Нажми, чтобы продать" : ""), p -> plugin.sellEverything(p));
        menu.set(51, Icons.make(Icons.numeric(388, 0), "§l§dТАЙНЫЙ КУПЕЦ",
                "§7Шесть особых товаров с повышенной ценой",
                "§7Ассортимент обновляется каждый день",
                "§8Сегодня: §f" + LocalDate.now(), "", "§d▶ Открыть тайный ассортимент"),
                p -> plugin.openSecret(p));
        menu.set(53, Icons.make(Icons.barrier(), "§cЗакрыть"), p -> plugin.closeWindow(p));
    }

    private void secret(SellerMenu menu, Player player, Tally tally) {
        menu.set(4, Icons.make(Icons.numeric(388, 0), "§l§dТАЙНЫЙ КУПЕЦ",
                "§7Ассортимент дня: §f" + LocalDate.now(),
                "§7Цена выше обычной в §d×5",
                "§7Твоя прокачка скупщика: §e×" + plugin.multiplier(player),
                "", "§8Шесть товаров, обновление ежедневно"), null);
        List<PriceBook.Entry> entries = plugin.secretEntries();
        int[] slots = {20, 22, 24, 29, 31, 33};
        for (int i = 0; i < entries.size(); i++) {
            PriceBook.Entry entry = entries.get(i);
            int have = tally.count(entry);
            long price = plugin.secretPrice(player, entry);
            Item item = Icons.make(plugin.icon(entry), "§d" + entry.name,
                    "§7Тайная цена: §e" + price + " §6" + plugin.currency() + " §7за штуку",
                    have > 0 ? "§7У тебя: §f" + have + " шт. §8(§e" + price * have + "§8)"
                            : "§8У тебя нет этого предмета", "",
                    have > 0 ? "§d▶ Продать тайному купцу" : "§8Нечего продавать");
            if (have > 0) item.setCount(Math.max(1, Math.min(have, item.getMaxStackSize())));
            menu.set(slots[i], item, p -> plugin.sellSecretEntry(p, entry));
        }
        menu.set(45, Icons.make(Icons.arrow(), "§e← Назад к скупщику"), p -> plugin.openMain(p));
        upgradeButton(menu, player, 47);
        menu.set(52, balanceItem(player, tally), null);
        menu.set(53, Icons.make(Icons.barrier(), "§cЗакрыть"), p -> plugin.closeWindow(p));
    }

    private void upgradeButton(SellerMenu menu, Player player, int slot) {
        int level = plugin.level(player);
        double current = plugin.multiplier(player);
        if (level >= 5) {
            menu.set(slot, Icons.make(Icons.emeraldBlock(), "§a§lМАКСИМАЛЬНЫЙ УРОВЕНЬ",
                    "§7Цена продажи: §e×" + current, "§aУлучшение достигнуто!"), null);
        } else {
            long cost = new long[]{0L, 5_000L, 25_000L, 100_000L, 500_000L, 2_000_000L}[level + 1];
            double next = new double[]{1.0, 1.5, 2.0, 3.0, 4.0, 6.0}[level + 1];
            menu.set(slot, Icons.make(Icons.gold(), "§6§lУЛУЧШИТЬ СКУПЩИКА",
                    "§7Текущий уровень: §e" + (level + 1) + "/6",
                    "§7Текущая цена: §e×" + current,
                    "§7Следующая цена: §a×" + next,
                    "§7Стоимость: §e" + cost + " §6" + plugin.currency(),
                    "", "§e▶ Нажми для улучшения"), p -> plugin.upgradePrice(p));
        }
    }

    private void department(SellerMenu menu, Player player, Tally tally) {
        PriceBook.Category category = menu.category;
        List<PriceBook.Entry> entries = category.entries;
        int pages = Math.max(1, (entries.size() + PER_PAGE - 1) / PER_PAGE);
        menu.page = Math.max(0, Math.min(menu.page, pages - 1));
        int first = menu.page * PER_PAGE;
        for (int i = 0; i < PER_PAGE && first + i < entries.size(); i++) {
            PriceBook.Entry entry = entries.get(first + i);
            int have = tally.count(entry);
            int price = plugin.price(player, entry);
            Item item = Icons.make(plugin.icon(entry), "§f" + entry.name,
                    "§7Цена: §e" + price + " §6" + plugin.currency() + " §7за штуку",
                    have > 0 ? "§7У тебя: §f" + have + " шт. §8(§e" + (long) have * price + "§8)"
                            : "§8У тебя нет", "",
                    have > 0 ? "§a▶ Нажми, чтобы продать всё" : "§8Нечего продавать");
            if (have > 0) item.setCount(Math.max(1, Math.min(have, item.getMaxStackSize())));
            menu.set(i, item, p -> plugin.sellEntry(p, entry));
        }
        menu.set(45, Icons.make(Icons.arrow(), "§e← К отделам"), p -> plugin.openMain(p));
        if (menu.page > 0) {
            int target = menu.page - 1;
            menu.set(47, Icons.make(Icons.paper(), "§7◀ Предыдущая страница",
                    "§8Страница " + (menu.page + 1) + " из " + pages),
                    p -> plugin.openDepartment(p, category, target));
        }
        int pieces = tally.pieces(category);
        menu.set(49, Icons.make(Icons.emeraldBlock(), "§l§aПродать весь отдел",
                pieces > 0 ? "§7Штук: §f" + pieces : "§8В этом отделе нечего продавать",
                pieces > 0 ? "§7Выручка: §e" + tally.value(category) + " §6" + plugin.currency() : "",
                "", pieces > 0 ? "§a▶ Нажми, чтобы продать" : ""),
                p -> plugin.sellDepartment(p, category));
        if (menu.page < pages - 1) {
            int target = menu.page + 1;
            menu.set(51, Icons.make(Icons.paper(), "§7Следующая страница ▶",
                    "§8Страница " + (menu.page + 1) + " из " + pages),
                    p -> plugin.openDepartment(p, category, target));
        }
        menu.set(52, balanceItem(player, tally), null);
        menu.set(53, Icons.make(Icons.barrier(), "§cЗакрыть"), p -> plugin.closeWindow(p));
    }

    private Item balanceItem(Player player, Tally tally) {
        return Icons.make(Icons.gold(), "§6Твой баланс: §e" + plugin.balance(player.getUniqueId()) + " §6" + plugin.currency(),
                "§7Уровень скупщика: §e" + (plugin.level(player) + 1) + "/6 §8(×" + plugin.multiplier(player) + ")",
                tally.pieces > 0 ? "§7Можно продать: §f" + tally.pieces + " шт." : "§8Сейчас нечего продавать",
                tally.pieces > 0 ? "§7Оценка инвентаря: §e" + tally.value + " §6" + plugin.currency() : "");
    }
}
