package ru.nexora.farmer;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.item.Item;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;

/**
 * Farmer delivery quests: one linear chain, the next quest opens only after the previous one is done.
 * The chest menu lives in NEXORA_Menus (it calls the public menu* methods below); /farmer falls back to forms.
 */
public final class NexoraFarmer extends PluginBase {

    private static final String PREFIX = "§6✦ NEXORA §8» ";
    private static final String[] STAGES = {"Новичок", "Земледелец", "Агроном", "Мастер-фермер", "Легенда полей"};

    private record Quest(String id, String key, int itemId, int meta, boolean anyMeta, String title, int amount, long coins,
                         int xp, String description, List<String> commands, String rewardText) { }

    private final List<Quest> quests = new ArrayList<>();
    private final TreeMap<Integer, Long> milestones = new TreeMap<>();
    private final Map<UUID, String> last = new HashMap<>();
    private Config progress;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateOldConfig();
        progress = new Config(new File(getDataFolder(), "progress.yml"), Config.YAML);
        try {
            loadQuests();
        } catch (Throwable e) {
            getLogger().error("Не удалось прочитать config.yml фермера", e);
        }
        getLogger().info("Фермер: заданий " + quests.size());
    }

    /** Configs of earlier builds (other quest format) are replaced; the old one is kept as config-old.yml. */
    private void migrateOldConfig() {
        File cfg = new File(getDataFolder(), "config.yml");
        try {
            String text = java.nio.file.Files.readString(cfg.toPath(), java.nio.charset.StandardCharsets.UTF_8);
            if (!text.contains("config-version: 3")) {
                java.nio.file.Files.move(cfg.toPath(), new File(getDataFolder(), "config-old.yml").toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                saveResource("config.yml", true);
                // progress of the old category quests does not apply to the new chain
                getLogger().warning("Старый config.yml заменён новым (копия: config-old.yml).");
            }
        } catch (Exception e) {
            getLogger().warning("Проверка config.yml не удалась: " + e);
        }
    }

    private void loadQuests() {
        quests.clear();
        milestones.clear();
        reloadConfig();
        for (Object o : getConfig().getList("quests", new ArrayList<>())) {
            if (!(o instanceof Map<?, ?> m)) continue;
            try {
                String[] parts = String.valueOf(m.get("item")).split(":");
                boolean anyMeta = parts.length < 2;
                List<String> commands = new ArrayList<>();
                if (m.get("commands") instanceof List<?> list) for (Object c : list) commands.add(String.valueOf(c));
                quests.add(new Quest(String.valueOf(m.get("id")), m.get("key") == null ? "" : String.valueOf(m.get("key")), Integer.parseInt(parts[0].trim()),
                        anyMeta ? 0 : Integer.parseInt(parts[1].trim()), anyMeta,
                        String.valueOf(m.get("title")), num(m.get("amount")), num(m.get("coins")), num(m.get("xp")),
                        String.valueOf(m.get("description")), commands,
                        m.get("reward-text") == null ? "" : String.valueOf(m.get("reward-text"))));
            } catch (RuntimeException e) {
                getLogger().warning("Неверное задание в config.yml: " + o + " (" + e + ")");
            }
        }
        for (Object o : getConfig().getList("milestones", new ArrayList<>())) {
            if (!(o instanceof Map<?, ?> m)) continue;
            try { milestones.put(num(m.get("count")), (long) num(m.get("coins"))); }
            catch (RuntimeException e) { getLogger().warning("Неверный бонус в config.yml: " + o); }
        }
    }

    private static int num(Object o) {
        return o instanceof Number n ? n.intValue() : Integer.parseInt(String.valueOf(o));
    }

    // ---------- progress / inventory ----------

    private boolean done(Player p, Quest q) {
        return progress.getBoolean("players." + p.getUniqueId() + "." + q.id(), false);
    }

    private int doneCount(Player p) {
        int n = 0;
        for (Quest q : quests) if (done(p, q)) n++;
        return n;
    }

    /** Index of the first quest that is not done yet (quests.size() when everything is done). */
    private int currentIndex(Player p) {
        for (int i = 0; i < quests.size(); i++) if (!done(p, quests.get(i))) return i;
        return quests.size();
    }

    /** The item of a quest as the game names it, from the Bedrock name (null when unknown). */
    private final Map<String, Item> namedItems = new HashMap<>();

    private Item named(Quest q) {
        if (q.key().isEmpty()) return null;
        return namedItems.computeIfAbsent(q.key(), k -> {
            try {
                Item item = Item.fromString("minecraft:" + k);
                return item == null || item.isNull() || item.getId() == Item.AIR ? Item.get(Item.AIR) : item;
            } catch (RuntimeException e) {
                return Item.get(Item.AIR);
            }
        });
    }

    /** Same item type by legacy id (and meta), by the game's own equality with the named item, or by name. */
    private boolean matches(Item stack, Quest q) {
        if (stack == null || stack.isNull() || stack.getId() == Item.AIR) return false;
        if (stack.getId() == q.itemId() && (q.anyMeta() || stack.getDamage() == q.meta())) return true;
        Item named = named(q);
        if (named == null || named.getId() == Item.AIR) return false;
        if (stack.getId() == named.getId() && stack.getDamage() == named.getDamage()) return true;
        try {
            if (stack.equals(named, true, false)) return true;
        } catch (RuntimeException ignored) { }
        return stack.getName().equals(named.getName());
    }

    private int have(Player p, Quest q) {
        int total = 0;
        for (int slot = 0; slot < p.getInventory().getSize(); slot++) {
            Item it = p.getInventory().getItem(slot);
            if (matches(it, q)) total += it.getCount();
        }
        return total;
    }

    private boolean take(Player p, Quest q, int amount) {
        Map<Integer, Item> before = new LinkedHashMap<>();
        Map<Integer, Item> after = new LinkedHashMap<>();
        int left = amount;
        for (int slot = 0; slot < p.getInventory().getSize() && left > 0; slot++) {
            Item stack = p.getInventory().getItem(slot);
            if (!matches(stack, q)) continue;
            int use = Math.min(left, stack.getCount());
            Item replacement = stack.clone();
            replacement.setCount(stack.getCount() - use);
            before.put(slot, stack.clone());
            after.put(slot, replacement.isNull() ? Item.get(Item.AIR) : replacement);
            left -= use;
        }
        if (left != 0) return false;

        List<Integer> applied = new ArrayList<>();
        for (Map.Entry<Integer, Item> change : after.entrySet()) {
            int slot = change.getKey();
            Item expected = change.getValue();
            if (!p.getInventory().setItem(slot, expected)) {
                rollbackTake(p, before, applied);
                return false;
            }
            Item actual = p.getInventory().getItem(slot);
            boolean matchesExpected = expected == null || expected.isNull()
                    ? actual == null || actual.isNull()
                    : actual != null && !actual.isNull()
                        && actual.getCount() == expected.getCount()
                        && actual.equals(expected, true, true);
            if (!matchesExpected) {
                rollbackTake(p, before, applied);
                if (!p.getInventory().setItem(slot, before.get(slot))) {
                    getLogger().error("Farmer: не удалось восстановить слот " + slot + " игрока " + p.getName());
                }
                return false;
            }
            applied.add(slot);
        }
        return true;
    }

    private void rollbackTake(Player p, Map<Integer, Item> before, List<Integer> applied) {
        for (int i = applied.size() - 1; i >= 0; i--) {
            int slot = applied.get(i);
            if (!p.getInventory().setItem(slot, before.get(slot))) {
                getLogger().error("Farmer: не удалось откатить слот " + slot + " игрока " + p.getName());
            }
        }
    }

    private void refund(Player p, Item item) {
        if (item == null || item.isNull()) return;
        for (Item leftover : p.getInventory().addItem(item)) {
            if (leftover != null && !leftover.isNull()) {
                p.getLevel().dropItem(p, leftover, null, true, 40);
                getLogger().warning("Farmer: остаток возврата выброшен рядом с " + p.getName());
            }
        }
    }

    private String itemName(Quest q) {
        try { return Item.get(q.itemId(), q.meta(), 1).getName(); } catch (RuntimeException e) { return "id " + q.itemId(); }
    }

    private boolean deposit(UUID id, long coins) {
        Plugin eco = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (eco == null || !eco.isEnabled()) return false;
        try {
            Method m = eco.getClass().getMethod("deposit", UUID.class, long.class);
            m.invoke(eco, id, coins);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            Throwable c = e.getCause() != null ? e.getCause() : e;
            getLogger().warning("Не удалось начислить монеты: " + c);
            return false;
        }
    }

    // ---------- delivery ----------

    private void say(Player p, String message) {
        last.put(p.getUniqueId(), message.replace("\n", " §7| "));
        p.sendMessage(PREFIX + message.replace("\n", " §7| "));
        p.sendPopup(message.split("\n")[0]);
    }

    /** Delivers the player's current quest if it is the quest with this id. Returns true on success. */
    private boolean deliver(Player p, String id) {
        int index = currentIndex(p);
        Quest q = null;
        int at = -1;
        for (int i = 0; i < quests.size(); i++) if (quests.get(i).id().equals(id)) { q = quests.get(i); at = i; break; }
        if (q == null) { say(p, "§cЗадание не найдено."); return false; }
        if (done(p, q)) { say(p, "§cЭто задание уже выполнено."); return false; }
        if (at != index) { say(p, "§cСначала выполни предыдущие задания."); return false; }
        int have = have(p, q);
        getLogger().info(p.getName() + " сдаёт " + q.id() + ": есть " + have + "/" + q.amount());
        if (have < q.amount()) {
            say(p, "§cНе хватает: " + have + "/" + q.amount() + " (" + itemName(q) + ")");
            return false;
        }
        if (!take(p, q, q.amount())) {
            say(p, "§cНе удалось безопасно списать урожай. Предметы не потеряны, попробуй ещё раз.");
            return false;
        }
        long reward = q.coins();
        progress.set("players." + p.getUniqueId() + "." + q.id(), true);
        int total = doneCount(p);
        long bonus = milestones.getOrDefault(total, 0L);
        String bonusKey = "players." + p.getUniqueId() + ".milestone" + total;
        if (bonus > 0 && !progress.getBoolean(bonusKey, false)) {
            progress.set(bonusKey, true);
            reward += bonus;
        } else {
            bonus = 0;
        }
        if (!deposit(p.getUniqueId(), reward)) {
            progress.remove("players." + p.getUniqueId() + "." + q.id());
            if (bonus > 0) progress.remove(bonusKey);
            refund(p, Item.get(q.itemId(), q.meta(), q.amount()));
            say(p, "§cЭкономика сейчас недоступна, предметы возвращены.");
            return false;
        }
        progress.save();
        if (q.xp() > 0) p.addExperience(q.xp());
        for (String command : q.commands()) {
            try {
                getServer().dispatchCommand(getServer().getConsoleSender(), command.replace("{player}", p.getName()));
            } catch (RuntimeException e) {
                getLogger().warning("Команда награды не выполнена: " + command + " (" + e + ")");
            }
        }
        getLogger().info(p.getName() + " выполнил " + q.id() + ", награда " + reward);
        say(p, "§aЗадание «" + q.title() + "» выполнено!\n§fНаграда: §6" + q.coins() + " монет§f, §a" + q.xp() + " опыта"
                + (q.rewardText().isEmpty() ? "" : "§f, §b" + q.rewardText())
                + (bonus > 0 ? "\n§eБонус этапа: §6+" + bonus + " монет" : ""));
        return true;
    }

    // ---------- bridge for the chest menu (NEXORA_Menus calls these by reflection) ----------

    public List<Map<String, Object>> menuRows(Player p) {
        List<Map<String, Object>> rows = new ArrayList<>();
        int current = currentIndex(p);
        for (int i = 0; i < quests.size(); i++) {
            Quest q = quests.get(i);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", q.id()); row.put("index", i); row.put("title", q.title());
            row.put("description", q.description()); row.put("itemId", q.itemId()); row.put("itemMeta", q.meta());
            row.put("itemName", itemName(q)); row.put("amount", q.amount()); row.put("coins", q.coins());
            row.put("xp", q.xp()); row.put("rewardText", q.rewardText());
            row.put("have", i == current ? have(p, q) : 0);
            row.put("claimed", i < current);
            row.put("current", i == current);
            row.put("unlocked", i <= current);
            row.put("stage", i / 8 + 1);
            row.put("stageName", STAGES[Math.min(STAGES.length - 1, i / 8)]);
            rows.add(row);
        }
        return rows;
    }

    public int menuCompleted(Player p) { return currentIndex(p); }

    public String menuLast(Player p) { return last.getOrDefault(p.getUniqueId(), ""); }

    // ---------- fallback forms (when the chest menu plugin is missing) ----------

    private void openForm(Player p) {
        int index = currentIndex(p);
        if (index >= quests.size()) {
            say(p, "§aТы выполнил все фермерские задания!");
            return;
        }
        Quest q = quests.get(index);
        int have = have(p, q);
        String previous = last.getOrDefault(p.getUniqueId(), "");
        FormWindowSimple form = new FormWindowSimple("§2" + q.title() + " §8(" + (index + 1) + "/" + quests.size() + ")",
                (previous.isEmpty() ? "" : "§7Последний результат: §f" + previous + "\n\n") + "§7" + q.description() + "\n\n§fНужно: §e" + q.amount() + " §f" + itemName(q)
                        + "\n§fУ тебя: " + (have >= q.amount() ? "§a" : "§c") + have + "§f/" + q.amount()
                        + "\n§fНаграда: §6" + q.coins() + " монет§f, §a" + q.xp() + " опыта"
                        + (q.rewardText().isEmpty() ? "" : "§f, §b" + q.rewardText()));
        form.addButton(new ElementButton("§aСдать урожай"));
        form.addButton(new ElementButton("§6Путь заданий (просмотр)"));
        form.addButton(new ElementButton("§7Закрыть"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            int id = form.getResponse().getClickedButtonId();
            if (id == 0) {
                if (deliver(p, q.id())) openForm(p);
            } else if (id == 1) {
                reopen(p);
            }
        }));
        p.showFormWindow(form);
    }

    // ---------- commands ----------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] a) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("farmer") || name.equals("farmerdeliver") || name.equals("farmerform")) {
            if (!(sender instanceof Player p)) { sender.sendMessage("Только для игрока."); return true; }
            try {
                if (quests.isEmpty()) { p.sendMessage(PREFIX + "§cЗаданий нет: проверь config.yml и консоль."); return true; }
                if (name.equals("farmerform")) {
                    openForm(p);
                } else if (name.equals("farmerdeliver")) {
                    if (a.length > 0) {
                        boolean ok = deliver(p, a[0]);
                        p.sendTitle(ok ? "§a§lУрожай сдан" : "§c§lНе удалось", last.getOrDefault(p.getUniqueId(), ""), 5, 50, 10);
                    }
                } else {
                    openForm(p);
                }
            } catch (Throwable e) {
                getLogger().error("Ошибка меню фермера", e);
                p.sendMessage(PREFIX + "§cОшибка меню: " + e);
            }
            return true;
        }
        if (!sender.hasPermission("nexora.farmer.admin")) { sender.sendMessage("§cНет прав."); return true; }
        String sub = a.length == 0 ? "" : a[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> { loadQuests(); sender.sendMessage("§aЗаданий: " + quests.size()); }
            case "reset" -> {
                if (a.length < 2) { sender.sendMessage("§e/farmeradmin reset <ник>"); return true; }
                Player t = getServer().getPlayer(a[1]);
                if (t == null) { sender.sendMessage("§cИгрок не в сети."); return true; }
                progress.remove("players." + t.getUniqueId());
                progress.save();
                sender.sendMessage("§aПрогресс сброшен.");
            }
            case "check" -> {
                if (!(sender instanceof Player p)) { sender.sendMessage("Только для игрока."); return true; }
                int i = currentIndex(p);
                if (i >= quests.size()) { sender.sendMessage("§aВсё выполнено."); return true; }
                Quest q = quests.get(i);
                sender.sendMessage("§f" + q.id() + ": предмет " + q.itemId() + ":" + q.meta() + " (" + itemName(q) + "), у тебя " + have(p, q) + "/" + q.amount());
                Item named = named(q);
                sender.sendMessage("§7По имени «" + q.key() + "»: " + (named == null ? "нет" : named.getId() + ":" + named.getDamage() + " " + named.getName()));
                for (int slot = 0; slot < p.getInventory().getSize(); slot++) {
                    Item it = p.getInventory().getItem(slot);
                    if (it != null && !it.isNull())
                        sender.sendMessage("§8слот " + slot + ": §7" + it.getId() + ":" + it.getDamage() + " ×" + it.getCount() + " " + it.getName());
                }
            }
            default -> sender.sendMessage("§e/farmeradmin <reload|reset <ник>|check>");
        }
        return true;
    }

    /** Chest menu when NEXORA_Menus is installed, forms otherwise. */
    private void reopen(Player p) {
        if (!p.isOnline()) return;
        Plugin menus = getServer().getPluginManager().getPlugin("NEXORA_Menus");
        if (menus != null && menus.isEnabled()) getServer().dispatchCommand(p, "menu farmer");
        else openForm(p);
    }
}
