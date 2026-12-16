package ru.nexora.npc;

import cn.nukkit.Player;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.utils.Config;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindowSimple;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;

/**
 * One-time farmer delivery quests. Progress is the amount currently carried;
 * items are consumed only after the player confirms a complete delivery.
 */
final class FarmerQuests {
    private static final class Quest {
        final String id, category, item, title, description;
        final int amount, experience;
        final long coins;

        Quest(String id, String category, String item, String title, int amount,
              long coins, int experience, String description) {
            this.id = id;
            this.category = category;
            this.item = item;
            this.title = title;
            this.amount = amount;
            this.coins = coins;
            this.experience = experience;
            this.description = description;
        }
    }

    private static final List<Quest> QUESTS = List.of(
        q("wheat_64","Зерновые","wheat","Первые колосья",64,150,10,"Собери первый небольшой урожай пшеницы."),
        q("wheat_256","Зерновые","wheat","Запасы пшеницы",256,650,30,"Подготовь большой запас пшеницы."),
        q("wheat_1000","Зерновые","wheat","Золотое поле",1000,3000,100,"Сдай тысячу единиц пшеницы."),
        q("seeds_128","Зерновые","wheat_seeds","Запас семян",128,180,12,"Принеси семена для новых посевов."),
        q("beetroot_64","Зерновые","beetroot", "Свекольный урожай",64,220,15,"Собери свёклу."),
        q("beetroot_256","Зерновые","beetroot", "Свекольное поле",256,900,45,"Сдай большой урожай свёклы."),
        q("beet_seeds_128","Зерновые","beetroot_seeds","Семена свёклы",128,200,12,"Принеси семена свёклы."),
        q("carrot_64","Овощи","carrot","Морковный старт",64,180,12,"Собери морковь."),
        q("carrot_256","Овощи","carrot","Морковные запасы",256,800,40,"Сдай 256 морковок."),
        q("carrot_1000","Овощи","carrot","Морковный магнат",1000,3200,110,"Сдай тысячу морковок."),
        q("potato_64","Овощи","potato","Картофельный урожай",64,180,12,"Собери картофель."),
        q("potato_256","Овощи","potato","Картофельные поля",256,800,40,"Сдай 256 картофелин."),
        q("potato_1000","Овощи","potato","Картофельный король",1000,3200,110,"Сдай тысячу картофелин."),
        q("pumpkin_16","Овощи","pumpkin","Первые тыквы",16,180,12,"Выращивай и принеси тыквы."),
        q("pumpkin_64","Овощи","pumpkin","Тыквенный урожай",64,800,40,"Сдай 64 тыквы."),
        q("melon_64","Овощи","melon","Сладкий урожай",64,700,35,"Принеси ломтики арбуза."),
        q("melon_256","Овощи","melon","Арбузный сезон",256,2400,90,"Сдай 256 ломтиков арбуза."),
        q("apple_32","Фрукты и ягоды","apple","Яблочный сбор",32,250,15,"Собери яблоки."),
        q("apple_128","Фрукты и ягоды","apple","Яблочный сад",128,1100,55,"Принеси большой запас яблок."),
        q("sweet_berries_64","Фрукты и ягоды","sweet_berries","Колючий урожай",64,300,18,"Собери сладкие ягоды."),
        q("sweet_berries_256","Фрукты и ягоды","sweet_berries","Ягодный сезон",256,1300,60,"Сдай 256 сладких ягод."),
        q("glow_berries_32","Фрукты и ягоды","glow_berries","Светящиеся ягоды",32,450,25,"Принеси светящиеся ягоды."),
        q("glow_berries_128","Фрукты и ягоды","glow_berries","Сияющий урожай",128,1800,75,"Сдай 128 светящихся ягод."),
        q("cocoa_32","Фрукты и ягоды","cocoa_beans","Какао-бобы",32,350,20,"Собери какао-бобы."),
        q("cocoa_128","Фрукты и ягоды","cocoa_beans","Какао-плантация",128,1400,65,"Сдай 128 какао-бобов."),
        q("sugarcane_64","Растения","sugar_cane","Сахарный тростник",64,260,16,"Собери сахарный тростник."),
        q("sugarcane_256","Растения","sugar_cane","Тростниковая плантация",256,1100,55,"Сдай 256 тростника."),
        q("bamboo_64","Растения","bamboo","Бамбуковая роща",64,280,18,"Собери бамбук."),
        q("bamboo_256","Растения","bamboo","Бамбуковый лес",256,1200,55,"Сдай 256 бамбука."),
        q("cactus_64","Растения","cactus","Пустынный сбор",64,300,18,"Вырасти и собери кактусы."),
        q("cactus_256","Растения","cactus","Кактусовая ферма",256,1250,60,"Сдай 256 кактусов."),
        q("kelp_128","Растения","kelp","Морская ферма",128,350,20,"Собери ламинарии."),
        q("dried_kelp_64","Растения","dried_kelp","Сушёные водоросли",64,450,25,"Высуши и принеси водоросли."),
        q("nether_wart_32","Редкие культуры","nether_wart","Незерский урожай",32,550,30,"Собери незерский нарост."),
        q("nether_wart_128","Редкие культуры","nether_wart","Мастер Незера",128,2200,90,"Сдай 128 незерских наростов."),
        q("brown_mushroom_32","Грибы","brown_mushroom","Бурые грибы",32,280,18,"Собери бурые грибы."),
        q("red_mushroom_32","Грибы","red_mushroom","Красные грибы",32,280,18,"Собери красные грибы."),
        q("brown_mushroom_128","Грибы","brown_mushroom","Грибная ферма",128,1200,55,"Сдай 128 бурых грибов."),
        q("red_mushroom_128","Грибы","red_mushroom","Красная грибница",128,1200,55,"Сдай 128 красных грибов."),
        q("chorus_16","Редкие культуры","chorus_fruit","Плод Края",16,700,40,"Принеси плоды хоруса."),
        q("chorus_64","Редкие культуры","chorus_fruit","Сад Края",64,2600,100,"Сдай 64 плода хоруса."),
        q("flowers_64","Цветы и декор","dandelion","Цветочная поляна",64,300,18,"Собери одуванчики."),
        q("poppy_64","Цветы и декор","poppy","Красные маки",64,300,18,"Собери маки."),
        q("blue_orchid_32","Цветы и декор","blue_orchid","Голубые орхидеи",32,500,25,"Найди и собери голубые орхидеи."),
        q("allium_32","Цветы и декор","allium","Лиловый цветник",32,500,25,"Собери аллиум."),
        q("azure_bluet_32","Цветы и декор","azure_bluet","Лазурный цветник",32,500,25,"Собери хьюстоннию."),
        q("sunflower_16","Цветы и декор","sunflower","Солнечное поле",16,600,30,"Собери подсолнухи."),
        q("lilac_16","Цветы и декор","lilac","Сиреневый сад",16,600,30,"Собери сирень."),
        q("rose_bush_16","Цветы и декор","rose_bush","Розовый сад",16,600,30,"Собери розовые кусты."),
        q("peony_16","Цветы и декор","peony","Пионы",16,600,30,"Собери пионы."),
        q("sea_pickle_32","Растения","sea_pickle","Морские огурцы",32,500,25,"Выращивай морские огурцы на кораллах.")
    );

    private final NexoraNpc plugin;
    private final Config progress;

    FarmerQuests(NexoraNpc plugin) {
        this.plugin = plugin;
        this.progress = new Config(new File(plugin.getDataFolder(), "farmer-quests.yml"), Config.YAML);
    }

    private static Quest q(String id, String category, String item, String title, int amount,
                           long coins, int xp, String description) {
        return new Quest(id, category, item, title, amount, coins, xp, description);
    }

    void open(Player player) {
        List<String> categories = new ArrayList<>();
        for (Quest q : QUESTS) if (!categories.contains(q.category)) categories.add(q.category);
        FormWindowSimple form = new FormWindowSimple("§2§lФЕРМЕР", "§7Привет, земледелец!\n§fВыбирай задание. Каждое можно выполнить только один раз.");
        for (String category : categories) {
            int total = 0, done = 0;
            for (Quest q : QUESTS) if (q.category.equals(category)) {
                total++;
                if (isClaimed(player, q)) done++;
            }
            form.addButton(new ElementButton("§a" + category + "\n§7Выполнено: " + done + "/" + total));
        }
        form.addButton(new ElementButton("§eМои достижения"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            int index = form.getResponse().getClickedButtonId();
            if (index < 0) return;
            if (index == categories.size()) {
                showStats(player);
            } else if (index < categories.size()) {
                openCategory(player, categories.get(index));
            }
        }));
        player.showFormWindow(form);
    }

    private void openCategory(Player player, String category) {
        FormWindowSimple form = new FormWindowSimple("§2ФЕРМЕР §8» §a" + category, "§7Зелёные задания ещё доступны, серые уже выполнены.\n§7Предметы должны быть у тебя в инвентаре.");
        List<Quest> shown = new ArrayList<>();
        for (Quest q : QUESTS) if (q.category.equals(category)) {
            shown.add(q);
            int have = count(player, q);
            boolean claimed = isClaimed(player, q);
            String state = claimed ? "§8✔ Выполнено" : "§e" + Math.min(have, q.amount) + "/" + q.amount;
            form.addButton(new ElementButton((claimed ? "§8" : "§a") + q.title + "\n" + state));
        }
        form.addButton(new ElementButton("§cНазад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            int index = form.getResponse().getClickedButtonId();
            if (index < 0) return;
            if (index == shown.size()) open(player);
            else if (index < shown.size()) showQuest(player, shown.get(index));
        }));
        player.showFormWindow(form);
    }

    private void showQuest(Player player, Quest q) {
        int have = count(player, q);
        boolean claimed = isClaimed(player, q);
        FormWindowSimple form = new FormWindowSimple("§2ЗАДАНИЕ §8» §a" + q.title,
            "§7" + q.description + "\n\n§fНужно: §e" + q.amount + " §f" + itemName(q)
            + "\n§fВ инвентаре: §e" + have + "/" + q.amount
            + "\n\n§fНаграда: §6" + q.coins + " монет §7и §a" + q.experience + " опыта"
            + (claimed ? "\n\n§8Это задание уже выполнено." : ""));
        form.addButton(new ElementButton(claimed ? "§8Уже выполнено" : "§aСдать предметы"));
        form.addButton(new ElementButton("§cНазад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            int index = form.getResponse().getClickedButtonId();
            if (index == 1) openCategory(player, q.category);
            else if (index == 0 && !claimed) complete(player, q);
        }));
        player.showFormWindow(form);
    }

    private void complete(Player player, Quest q) {
        if (isClaimed(player, q)) {
            player.sendMessage("§6✦ NEXORA §8» §cЭто задание уже выполнено.");
            return;
        }
        Item template = Item.fromString("minecraft:" + q.item);
        if (template == null || template.getId() == Item.AIR) {
            player.sendMessage("§6✦ NEXORA §8» §cПредмет задания не найден: " + q.item);
            return;
        }
        int have = count(player, q);
        if (have < q.amount) {
            player.sendMessage("§6✦ NEXORA §8» §cНе хватает предметов: " + have + "/" + q.amount);
            showQuest(player, q);
            return;
        }
        Plugin economy = plugin.getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (economy == null || !economy.isEnabled()) {
            player.sendMessage("§6✦ NEXORA §8» §cЭкономика NEXORA_Survival сейчас недоступна. Предметы не списаны.");
            return;
        }
        if (!remove(player, template, q.amount)) {
            player.sendMessage("§6✦ NEXORA §8» §cНе удалось списать предметы. Попробуй ещё раз.");
            return;
        }
        try {
            Method deposit = economy.getClass().getMethod("deposit", UUID.class, long.class);
            deposit.invoke(economy, player.getUniqueId(), q.coins);
        } catch (ReflectiveOperationException ex) {
            // Return the items if the economy bridge is not compatible; never discard refund overflow.
            refundItems(player, Item.get(template.getId(), template.getDamage(), q.amount));
            player.sendMessage("§6✦ NEXORA §8» §cНе удалось начислить награду. Предметы возвращены.");
            plugin.getLogger().warning("Farmer quest economy bridge: " + ex.getMessage());
            return;
        }
        if (q.experience > 0) player.addExperience(q.experience);
        progress.set("claimed." + player.getUniqueId() + "." + q.id, true);
        progress.save();
        player.sendMessage("§6✦ NEXORA §8» §aЗадание выполнено: §f" + q.title);
        player.sendMessage("§6✦ NEXORA §8» §e+" + q.coins + " монет §7и §a+" + q.experience + " опыта");
        showQuest(player, q);
    }

    private int count(Player player, Quest q) {
        Item template = Item.fromString("minecraft:" + q.item);
        if (template == null || template.getId() == Item.AIR) return 0;
        int total = 0;
        for (Item item : player.getInventory().getContents().values()) {
            if (item != null && item.getId() == template.getId() && item.getDamage() == template.getDamage()) total += item.getCount();
        }
        return total;
    }

    private boolean remove(Player player, Item template, int amount) {
        Map<Integer, Item> before = new LinkedHashMap<>();
        Map<Integer, Item> after = new LinkedHashMap<>();
        int left = amount;
        for (int slot = 0; slot < player.getInventory().getSize() && left > 0; slot++) {
            Item stack = player.getInventory().getItem(slot);
            if (stack == null || stack.isNull()
                    || stack.getId() != template.getId() || stack.getDamage() != template.getDamage()) {
                continue;
            }
            int take = Math.min(left, stack.getCount());
            Item replacement = stack.clone();
            replacement.setCount(stack.getCount() - take);
            before.put(slot, stack.clone());
            after.put(slot, replacement.isNull() ? Item.get(Item.AIR) : replacement);
            left -= take;
        }
        if (left != 0) {
            return false;
        }

        List<Integer> applied = new ArrayList<>();
        for (Map.Entry<Integer, Item> change : after.entrySet()) {
            int slot = change.getKey();
            Item expected = change.getValue();
            if (!player.getInventory().setItem(slot, expected)) {
                rollback(player, before, applied);
                return false;
            }
            Item actual = player.getInventory().getItem(slot);
            boolean matches = expected == null || expected.isNull()
                    ? actual == null || actual.isNull()
                    : actual != null && !actual.isNull()
                        && actual.getCount() == expected.getCount()
                        && actual.equals(expected, true, true);
            if (!matches) {
                rollback(player, before, applied);
                // The current slot may have been modified by a listener before it returned.
                if (!player.getInventory().setItem(slot, before.get(slot))) {
                    plugin.getLogger().error("Farmer quest: не удалось восстановить слот " + slot
                            + " игрока " + player.getName() + " после отменённого списания.");
                }
                return false;
            }
            applied.add(slot);
        }
        return true;
    }

    private void rollback(Player player, Map<Integer, Item> before, List<Integer> applied) {
        for (int i = applied.size() - 1; i >= 0; i--) {
            int slot = applied.get(i);
            if (!player.getInventory().setItem(slot, before.get(slot))) {
                plugin.getLogger().error("Farmer quest: не удалось откатить слот " + slot
                        + " игрока " + player.getName() + " после ошибки списания.");
            }
        }
    }

    private void refundItems(Player player, Item item) {
        if (item == null || item.isNull()) {
            return;
        }
        for (Item leftover : player.getInventory().addItem(item)) {
            if (leftover != null && !leftover.isNull()) {
                player.getLevel().dropItem(player, leftover, null, true, 40);
                plugin.getLogger().warning("Farmer quest: остаток возврата выброшен рядом с " + player.getName() + ".");
            }
        }
    }

    private boolean isClaimed(Player player, Quest q) {
        return progress.getBoolean("claimed." + player.getUniqueId() + "." + q.id, false);
    }

    private void showStats(Player player) {
        int done = 0;
        for (Quest q : QUESTS) if (isClaimed(player, q)) done++;
        FormWindowSimple form = new FormWindowSimple("§2МОИ ДОСТИЖЕНИЯ", "§fВыполнено квестов: §a" + done + "§f/§a" + QUESTS.size()
            + "\n§7Все задания одноразовые. После сдачи предметов повторно получить награду нельзя.");
        form.addButton(new ElementButton("§aК заданиям"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (!form.wasClosed()) open(player);
        }));
        player.showFormWindow(form);
    }

    private String itemName(Quest q) {
        Item item = Item.fromString("minecraft:" + q.item);
        return item == null ? q.item : item.getName();
    }
}
