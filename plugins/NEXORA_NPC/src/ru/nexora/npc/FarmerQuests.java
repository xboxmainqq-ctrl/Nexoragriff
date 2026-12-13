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
public final class FarmerQuests {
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
        q("melon_64","Овощи","melon_slice","Сладкий урожай",64,700,35,"Принеси ломтики арбуза."),
        q("melon_256","Овощи","melon_slice","Арбузный сезон",256,2400,90,"Сдай 256 ломтиков арбуза."),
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
    ).subList(0, 40);

    private final NexoraNpc plugin;
    private final Config progress;

    FarmerQuests(NexoraNpc plugin) {
        this.plugin = plugin;
        this.progress = new Config(new File(plugin.getDataFolder(), "farmer-quests.yml"), Config.YAML);
    }


    /** Chat line plus an on-screen popup, because the chest menu is reopened right after a claim. */
    private void tell(Player player, String text) {
        last.put(player.getUniqueId(), text);
        player.sendMessage("§6✦ NEXORA §8» " + text);
        player.sendPopup(text);
    }

    private final Map<UUID, String> last = new HashMap<>();

    /** Result of the player's last delivery attempt, shown inside the chest menu. */
    public String lastResult(Player player) {
        return last.getOrDefault(player.getUniqueId(), "");
    }

    /** Snapshot consumed by the chest-menu plugin. */
    public List<Map<String, Object>> menuRows(Player player) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (int i = 0; i < QUESTS.size(); i++) {
            Quest q = QUESTS.get(i);
            boolean claimed = isClaimed(player, q);
            boolean unlocked = true;
            for (int j = 0; j < i; j++) {
                if (!isClaimed(player, QUESTS.get(j))) { unlocked = false; break; }
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", q.id); row.put("category", q.category); row.put("item", q.item);
            row.put("title", q.title); row.put("description", q.description);
            row.put("amount", q.amount); row.put("coins", q.coins); row.put("xp", q.experience);
            row.put("have", count(player, q)); row.put("claimed", claimed);
            row.put("unlocked", unlocked); row.put("stage", i / 8 + 1);
            rows.add(row);
        }
        return rows;
    }

    public int menuCompleted(Player player) {
        int done = 0;
        for (Quest q : QUESTS) if (isClaimed(player, q)) done++;
        return done;
    }

    public boolean menuClaim(Player player, String id) {
        plugin.getLogger().info("[Фермер] нажата сдача " + id + " игроком " + player.getName());
        try {
            return menuClaim0(player, id);
        } catch (Throwable error) {
            plugin.getLogger().error("[Фермер] сбой при сдаче " + id, error);
            tell(player, "§cОшибка при сдаче: " + error);
            return false;
        }
    }

    /** Delivery outside the chest window: runs after the menu closed, then shows the result as a form. */
    void deliver(Player player, String id) {
        boolean ok = menuClaim(player, id);
        FormWindowSimple form = new FormWindowSimple(ok ? "§2Урожай сдан" : "§cСдача не удалась",
                lastResult(player).isEmpty() ? "Нет данных." : lastResult(player));
        form.addButton(new ElementButton("§aК заданиям"));
        form.addButton(new ElementButton("§7Закрыть"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            if (form.getResponse().getClickedButtonId() == 0) {
                plugin.getServer().dispatchCommand(player, "menu farmer");
            }
        }));
        player.showFormWindow(form);
    }

    private boolean menuClaim0(Player player, String id) {
        for (int i = 0; i < QUESTS.size(); i++) {
            Quest q = QUESTS.get(i);
            if (!q.id.equals(id)) continue;
            for (int j = 0; j < i; j++) {
                if (!isClaimed(player, QUESTS.get(j))) {
                    tell(player, "§cСначала выполни предыдущее задание.");
                    return false;
                }
            }
            return complete(player, q);
        }
        return false;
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

    private boolean complete(Player player, Quest q) {
        if (isClaimed(player, q)) {
            player.sendMessage("§6✦ NEXORA §8» §cЭто задание уже выполнено.");
            return false;
        }
        Item template = template(q);
        if (template == null || template.getId() == Item.AIR) {
            tell(player, "§cПредмет задания не найден: " + q.item);
            return false;
        }
        int have = count(player, q);
        plugin.getLogger().info("[Фермер] " + player.getName() + " сдаёт " + q.id + ": есть " + have + "/" + q.amount
                + ", предмет " + template.getId() + ":" + template.getDamage() + " (" + template.getName() + ")");
        if (have < q.amount) {
            tell(player, "§cНе хватает предметов: " + have + "/" + q.amount + " (" + template.getName() + ")");
            return false;
        }
        Plugin economy = plugin.getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (economy == null || !economy.isEnabled()) {
            tell(player, "§cЭкономика NEXORA_Survival сейчас недоступна. Предметы не списаны.");
            return false;
        }
        if (!remove(player, template, q.amount)) {
            tell(player, "§cНе удалось списать предметы. Попробуй ещё раз.");
            return false;
        }
        try {
            Method deposit = economy.getClass().getMethod("deposit", UUID.class, long.class);
            int questIndex = QUESTS.indexOf(q);
            boolean stageComplete = (questIndex + 1) % 8 == 0;
            long stageBonus = stageComplete ? ((questIndex + 1) / 8) * 1000L : 0L;
            deposit.invoke(economy, player.getUniqueId(), q.coins + stageBonus);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // Return the items if the economy bridge is not compatible.
            player.getInventory().addItem(Item.get(template.getId(), template.getDamage(), q.amount));
            tell(player, "§cНе удалось начислить награду. Предметы возвращены.");
            Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
            plugin.getLogger().warning("[Фермер] Ошибка выдачи награды: " + cause);
            return false;
        }
        if (q.experience > 0) player.addExperience(q.experience);
        int questIndex = QUESTS.indexOf(q);
        boolean stageComplete = (questIndex + 1) % 8 == 0;
        int stageBonusXp = stageComplete ? ((questIndex + 1) / 8) * 50 : 0;
        if (stageBonusXp > 0) player.addExperience(stageBonusXp);
        progress.set("claimed." + player.getUniqueId() + "." + q.id, true);
        progress.save();
        tell(player, "§aЗадание выполнено: §f" + q.title);
        plugin.getLogger().info("[Фермер] " + player.getName() + " выполнил " + q.id + ", награда " + q.coins);
        player.sendMessage("§6✦ NEXORA §8» §e+" + q.coins + " монет §7и §a+" + q.experience + " опыта");
        if (stageComplete) player.sendMessage("§6✦ NEXORA §8» §aЭтап " + ((questIndex + 1) / 8) + " завершён! Бонус: §6+" + (((questIndex + 1) / 8) * 1000L) + " монет §7и §a+" + stageBonusXp + " опыта");
        return true;
    }

    /** Legacy numeric ids of the crops (the same ids NEXORA_Survival's sell-prices use), "id" or "id:meta". */
    private static final Map<String, String> LEGACY = Map.ofEntries(
        Map.entry("wheat", "296"), Map.entry("wheat_seeds", "295"), Map.entry("beetroot", "457"),
        Map.entry("beetroot_seeds", "458"), Map.entry("carrot", "391"), Map.entry("potato", "392"),
        Map.entry("pumpkin", "86"), Map.entry("melon_slice", "360"), Map.entry("apple", "260"),
        Map.entry("sweet_berries", "477"), Map.entry("cocoa_beans", "351:3"), Map.entry("sugar_cane", "338"),
        Map.entry("cactus", "81"), Map.entry("kelp", "335"), Map.entry("dried_kelp", "464"),
        Map.entry("nether_wart", "372"), Map.entry("brown_mushroom", "39"), Map.entry("red_mushroom", "40"),
        Map.entry("chorus_fruit", "432"), Map.entry("dandelion", "37"), Map.entry("poppy", "38"),
        Map.entry("blue_orchid", "38:1"), Map.entry("allium", "38:2"), Map.entry("azure_bluet", "38:3"),
        Map.entry("sunflower", "175"), Map.entry("lilac", "175:1"), Map.entry("rose_bush", "175:4"),
        Map.entry("peony", "175:5")
    );

    private final Map<String, Item> templates = new HashMap<>();

    /** Resolve a quest item: legacy numeric id first (what the server's other plugins use), then Bedrock names. */
    private Item template(Quest q) {
        Item cached = templates.get(q.item);
        if (cached != null) return cached;
        Item found = null;
        String legacy = LEGACY.get(q.item);
        if (legacy != null) {
            try {
                String[] parts = legacy.split(":");
                Item item = Item.get(Integer.parseInt(parts[0]), parts.length > 1 ? Integer.parseInt(parts[1]) : 0, 1);
                if (item != null && !item.isNull() && item.getId() != Item.AIR) found = item;
            } catch (RuntimeException ignored) { }
        }
        for (String name : new String[]{"minecraft:" + q.item, q.item}) {
            if (found != null) break;
            try {
                Item item = Item.fromString(name);
                if (item != null && !item.isNull() && item.getId() != Item.AIR) found = item;
            } catch (RuntimeException ignored) { }
        }
        if (found != null) templates.put(q.item, found);
        return found;
    }

    /** Same item type: same id and meta, or the game's own equality, or (last resort) the same display name. */
    private static boolean matches(Item stack, Item template) {
        if (stack == null || stack.isNull() || stack.getId() == Item.AIR) return false;
        if (stack.getId() == template.getId() && stack.getDamage() == template.getDamage()) return true;
        try {
            if (stack.equals(template, true, false)) return true;
        } catch (RuntimeException ignored) { }
        return stack.getId() == template.getId() && template.getDamage() == 0
                && stack.getName().equals(template.getName());
    }

    private int count(Player player, Quest q) {
        Item template = template(q);
        if (template == null) return 0;
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            Item item = player.getInventory().getItem(slot);
            if (matches(item, template)) total += item.getCount();
        }
        return total;
    }

    private boolean remove(Player player, Item template, int amount) {
        int available = 0;
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            Item stack = player.getInventory().getItem(slot);
            if (matches(stack, template)) available += stack.getCount();
        }
        if (available < amount) return false;

        int left = amount;
        for (int slot = 0; slot < player.getInventory().getSize() && left > 0; slot++) {
            Item stack = player.getInventory().getItem(slot);
            if (!matches(stack, template)) continue;
            int take = Math.min(left, stack.getCount());
            int remain = stack.getCount() - take;
            if (remain <= 0) player.getInventory().setItem(slot, Item.get(Item.AIR));
            else {
                stack.setCount(remain);
                player.getInventory().setItem(slot, stack);
            }
            left -= take;
        }
        return left == 0;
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
        Item item = template(q);
        return item == null ? q.item : item.getName();
    }
}
