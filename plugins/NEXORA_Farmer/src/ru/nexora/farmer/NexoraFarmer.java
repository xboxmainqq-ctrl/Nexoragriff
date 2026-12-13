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
 * Farmer delivery quests. Everything happens in ordinary forms (no chest windows):
 * categories -> quests -> deliver. Items are taken only when the whole amount is in the inventory.
 */
public final class NexoraFarmer extends PluginBase {

    private static final String PREFIX = "§6✦ NEXORA §8» ";

    private record Quest(String id, String category, int itemId, int meta, boolean anyMeta,
                         String title, int amount, long coins, int xp, String description) { }

    private final List<Quest> quests = new ArrayList<>();
    private final List<String> categories = new ArrayList<>();
    private final TreeMap<Integer, Long> milestones = new TreeMap<>();
    private Config progress;
    private String title;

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

    /** An early build wrote milestones with numeric keys, which this server cannot read: replace such a config. */
    private void migrateOldConfig() {
        File cfg = new File(getDataFolder(), "config.yml");
        try {
            String text = java.nio.file.Files.readString(cfg.toPath(), java.nio.charset.StandardCharsets.UTF_8);
            if (text.matches("(?s).*\\n\\s+\\d+:\\s*\\d+\\s*\\n.*") || !text.contains("quests:")) {
                java.nio.file.Files.move(cfg.toPath(), new File(getDataFolder(), "config-old.yml").toPath(),
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                saveResource("config.yml", true);
                getLogger().warning("Старый config.yml заменён новым (копия: config-old.yml).");
            }
        } catch (Exception e) {
            getLogger().warning("Проверка config.yml не удалась: " + e);
        }
    }

    private void loadQuests() {
        quests.clear();
        categories.clear();
        milestones.clear();
        reloadConfig();
        title = getConfig().getString("title", "&2&lФЕРМЕР").replace('&', '§');
        for (Object o : getConfig().getList("quests", new ArrayList<>())) {
            if (!(o instanceof Map<?, ?> m)) continue;
            try {
                String item = String.valueOf(m.get("item"));
                String[] parts = item.split(":");
                int id = Integer.parseInt(parts[0].trim());
                boolean anyMeta = parts.length < 2;
                int meta = anyMeta ? 0 : Integer.parseInt(parts[1].trim());
                String category = String.valueOf(m.get("category"));
                Quest q = new Quest(String.valueOf(m.get("id")), category, id, meta, anyMeta,
                        String.valueOf(m.get("title")), num(m.get("amount")), num(m.get("coins")),
                        num(m.get("xp")), String.valueOf(m.get("description")));
                quests.add(q);
                if (!categories.contains(category)) categories.add(category);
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

    private static boolean matches(Item stack, Quest q) {
        if (stack == null || stack.isNull() || stack.getId() != q.itemId()) return false;
        return q.anyMeta() || stack.getDamage() == q.meta();
    }

    private int have(Player p, Quest q) {
        int total = 0;
        for (int slot = 0; slot < p.getInventory().getSize(); slot++) {
            Item it = p.getInventory().getItem(slot);
            if (matches(it, q)) total += it.getCount();
        }
        return total;
    }

    private void take(Player p, Quest q, int amount) {
        int left = amount;
        for (int slot = 0; slot < p.getInventory().getSize() && left > 0; slot++) {
            Item it = p.getInventory().getItem(slot);
            if (!matches(it, q)) continue;
            int use = Math.min(left, it.getCount());
            if (use >= it.getCount()) {
                p.getInventory().setItem(slot, Item.get(Item.AIR));
            } else {
                it.setCount(it.getCount() - use);
                p.getInventory().setItem(slot, it);
            }
            left -= use;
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

    /** Returns a message for the player and whether it succeeded. */
    private String deliver(Player p, Quest q, boolean[] ok) {
        ok[0] = false;
        if (done(p, q)) return "§cЭто задание уже выполнено.";
        int have = have(p, q);
        getLogger().info(p.getName() + " сдаёт " + q.id() + ": есть " + have + "/" + q.amount());
        if (have < q.amount()) return "§cНе хватает: " + have + "/" + q.amount() + " (" + itemName(q) + ")";
        take(p, q, q.amount());
        long reward = q.coins();
        progress.set("players." + p.getUniqueId() + "." + q.id(), true);
        int total = doneCount(p);
        long bonus = milestones.getOrDefault(total, 0L);
        if (bonus > 0 && !progress.getBoolean("players." + p.getUniqueId() + ".milestone" + total, false)) {
            progress.set("players." + p.getUniqueId() + ".milestone" + total, true);
            reward += bonus;
        } else {
            bonus = 0;
        }
        if (!deposit(p.getUniqueId(), reward)) {
            // roll everything back
            progress.remove("players." + p.getUniqueId() + "." + q.id());
            if (bonus > 0) progress.remove("players." + p.getUniqueId() + ".milestone" + total);
            p.getInventory().addItem(Item.get(q.itemId(), q.meta(), q.amount()));
            return "§cЭкономика сейчас недоступна, предметы возвращены.";
        }
        progress.save();
        if (q.xp() > 0) p.addExperience(q.xp());
        ok[0] = true;
        getLogger().info(p.getName() + " выполнил " + q.id() + ", награда " + reward);
        return "§aЗадание «" + q.title() + "» выполнено!\n§fНаграда: §6" + q.coins() + " монет §fи §a" + q.xp() + " опыта"
                + (bonus > 0 ? "\n§eБонус за " + total + " заданий: §6+" + bonus + " монет" : "");
    }

    // ---------- forms ----------

    private void openMain(Player p) {
        FormWindowSimple form = new FormWindowSimple(title,
                "§7Сдавай урожай и получай монеты и опыт.\n§fВыполнено: §a" + doneCount(p) + "§f/§a" + quests.size()
                        + "\n§7Каждое задание можно выполнить один раз.");
        for (String c : categories) {
            int total = 0, ok = 0;
            for (Quest q : quests) if (q.category().equals(c)) { total++; if (done(p, q)) ok++; }
            form.addButton(new ElementButton("§2" + c + "\n§7" + ok + "/" + total));
        }
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            int i = form.getResponse().getClickedButtonId();
            if (i >= 0 && i < categories.size()) openCategory(p, categories.get(i));
        }));
        p.showFormWindow(form);
    }

    private void openCategory(Player p, String category) {
        FormWindowSimple form = new FormWindowSimple(title + " §8» §a" + category, "§7Выбери задание.");
        List<Quest> list = new ArrayList<>();
        for (Quest q : quests) if (q.category().equals(category)) list.add(q);
        for (Quest q : list) {
            String state = done(p, q) ? "§8✔ выполнено" : "§e" + Math.min(have(p, q), q.amount()) + "/" + q.amount();
            form.addButton(new ElementButton((done(p, q) ? "§8" : "§a") + q.title() + "\n" + state));
        }
        form.addButton(new ElementButton("§cНазад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            int i = form.getResponse().getClickedButtonId();
            if (i == list.size()) openMain(p);
            else if (i >= 0 && i < list.size()) openQuest(p, list.get(i));
        }));
        p.showFormWindow(form);
    }

    private void openQuest(Player p, Quest q) {
        boolean claimed = done(p, q);
        int have = have(p, q);
        FormWindowSimple form = new FormWindowSimple("§2" + q.title(),
                "§7" + q.description() + "\n\n§fНужно: §e" + q.amount() + " §f" + itemName(q)
                        + "\n§fУ тебя: " + (have >= q.amount() ? "§a" : "§c") + have + "§f/" + q.amount()
                        + "\n§fНаграда: §6" + q.coins() + " монет §fи §a" + q.xp() + " опыта"
                        + (claimed ? "\n\n§8Задание уже выполнено." : ""));
        form.addButton(new ElementButton(claimed ? "§8Выполнено" : "§aСдать урожай"));
        form.addButton(new ElementButton("§cНазад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) return;
            int i = form.getResponse().getClickedButtonId();
            if (i == 1) { openCategory(p, q.category()); return; }
            if (i != 0 || claimed) { if (i == 0) openCategory(p, q.category()); return; }
            boolean[] ok = new boolean[1];
            String message = deliver(p, q, ok);
            p.sendMessage(PREFIX + message.replace("\n", " §7| "));
            FormWindowSimple result = new FormWindowSimple(ok[0] ? "§2Урожай сдан" : "§cСдача не удалась", message);
            result.addButton(new ElementButton("§aК заданиям"));
            result.addButton(new ElementButton("§7Закрыть"));
            result.addHandler(FormResponseHandler.withoutPlayer(ignored2 -> {
                if (!result.wasClosed() && result.getResponse().getClickedButtonId() == 0) openCategory(p, q.category());
            }));
            p.showFormWindow(result);
        }));
        p.showFormWindow(form);
    }

    // ---------- commands ----------

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] a) {
        if (command.getName().equalsIgnoreCase("farmer")) {
            if (!(sender instanceof Player p)) { sender.sendMessage("Только для игрока."); return true; }
            try {
                if (quests.isEmpty()) { p.sendMessage(PREFIX + "§cЗаданий нет: проверь config.yml и консоль."); return true; }
                openMain(p);
            } catch (Throwable e) {
                getLogger().error("Ошибка открытия меню фермера", e);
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
                if (!(sender instanceof Player p) || a.length < 2) { sender.sendMessage("§e/farmeradmin check <id задания>"); return true; }
                for (Quest q : quests) if (q.id().equals(a[1]))
                    sender.sendMessage("§f" + q.id() + ": предмет " + q.itemId() + ":" + q.meta() + " (" + itemName(q) + "), у тебя " + have(p, q) + "/" + q.amount());
            }
            default -> sender.sendMessage("§e/farmeradmin <reload|reset <ник>|check <id>>");
        }
        return true;
    }
}
