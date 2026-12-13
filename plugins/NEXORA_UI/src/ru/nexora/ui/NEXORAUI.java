package ru.nexora.ui;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerFormRespondedEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.UUID;

public final class NEXORAUI extends PluginBase implements Listener {
    private static final String PREFIX = "§9NEXORA §8» §r";
    private static final String MAIN = "NEXORA | ГЛАВНАЯ";
    private static final String PROFILE = "NEXORA | ПРОФИЛЬ";
    private static final String PRIVILEGES = "NEXORA | ПРИВИЛЕГИИ";
    private static final String MODES = "NEXORA | РЕЖИМЫ";
    private static final String SERVICES = "NEXORA | СЕРВИСЫ";
    private static final String SETTINGS = "NEXORA | НАСТРОЙКИ";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NEXORA_UI 0.2.0 включён. Команда /nexora");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Эту команду можно использовать только в игре.");
            return true;
        }
        if (!player.hasPermission("nexora.ui.open")) {
            player.sendMessage("§cУ тебя нет доступа к меню NEXORA.");
            return true;
        }
        openMain(player);
        return true;
    }

    private void openMain(Player p) {
        int online = getServer().getOnlinePlayers().size();
        FormWindowSimple f = new FormWindowSimple(MAIN,
            "§7ТВОЙ СЕРВЕР. ТВОИ ПРАВИЛА.\n\n§fИгрок: §b" + p.getName()
            + "\n§fОнлайн: §b" + online + "§7/§b" + getServer().getMaxPlayers()
            + "\n§fМир: §b" + p.getLevel().getName()
            + "\n\n§7Выбери нужный раздел:");
        f.addButton(new ElementButton("§9✦ ПРОФИЛЬ\n§7Статистика и привилегии"));
        f.addButton(new ElementButton("§9◈ РЕЖИМЫ\n§7Перемещение и миры"));
        f.addButton(new ElementButton("§9▣ СЕРВИСЫ\n§7Магазин и возможности"));
        f.addButton(new ElementButton("§9⚙ НАСТРОЙКИ\n§7Персональные функции"));
        f.addButton(new ElementButton("§cЗАКРЫТЬ"));
        p.showFormWindow(f);
    }

    @EventHandler
    public void onForm(PlayerFormRespondedEvent event) {
        if (!(event.getWindow() instanceof FormWindowSimple form) || form.getResponse() == null) return;
        Player p = event.getPlayer();
        String title = form.getTitle();
        if (title == null || !title.startsWith("NEXORA |")) return;
        int id = form.getResponse().getClickedButtonId();
        switch (title) {
            case MAIN -> {
                switch (id) {
                    case 0 -> openProfile(p);
                    case 1 -> openModes(p);
                    case 2 -> openServices(p);
                    case 3 -> openSettings(p);
                    default -> { }
                }
            }
            case PROFILE -> {
                if (id == 0) openPrivileges(p);
                else if (id == 1) openMain(p);
            }
            case PRIVILEGES, MODES, SERVICES, SETTINGS -> handleSubmenu(p, title, id);
            default -> { }
        }
    }

    private void openProfile(Player p) {
        UUID uuid = p.getUniqueId();
        String donationRank = pluginString("NEXORA_Donate", "getPrefix", uuid);
        if (donationRank.isBlank()) donationRank = "§7Игрок";
        String staffRank = pluginString("NEXORA_AdminRanks", "getPrefix", uuid);
        if (staffRank.isBlank()) staffRank = "§8Нет";
        String balance = pluginLong("NEXORA_Survival", "getBalance", uuid);
        String nexCoins = pluginLong("NEXORA_Donate", "getNexCoins", uuid);
        String text = "§fНик: §b" + p.getName()
            + "\n§fПривилегия: " + donationRank
            + "\n§fДолжность: " + staffRank
            + "\n§fБаланс: §e" + balance + " §6монет"
            + "\n§fNEXCoins: §b" + nexCoins
            + "\n§fЗдоровье: §b" + (int) p.getHealth() + "§7/§b" + (int) p.getMaxHealth()
            + "\n§fУровень: §b" + p.getExperienceLevel()
            + "\n§fМир: §b" + p.getLevel().getName()
            + "\n\n§7Данные загружаются из установленных плагинов NEXORA.";
        FormWindowSimple f = new FormWindowSimple(PROFILE, text);
        f.addButton(new ElementButton("§9Посмотреть привилегии"));
        f.addButton(new ElementButton("§cНазад"));
        p.showFormWindow(f);
    }

    private void openPrivileges(Player p) {
        UUID uuid = p.getUniqueId();
        String current = pluginString("NEXORA_Donate", "getPrefix", uuid);
        if (current.isBlank()) current = "§7Игрок";
        String staff = pluginString("NEXORA_AdminRanks", "getPrefix", uuid);
        if (staff.isBlank()) staff = "§8Нет";
        StringBuilder text = new StringBuilder("§fТекущая привилегия: ").append(current)
            .append("\n§fДолжность: ").append(staff)
            .append("\n\n§7Линейка привилегий NEXORA:")
            .append("\n§aВИП §8→ §bПРЕМИУМ §8→ §dКРЕАТИВ")
            .append("\n§6КОРОЛЬ §8→ §cФЕНИКС §8→ §4ГРИФЕР")
            .append("\n§5МАГИСТР §8→ §eСОЗДАТЕЛЬ §8→ §6ХРАНИТЕЛЬ")
            .append("\n\n§7Административные должности:");
        text.append("\n§7Мл. хелпер → Хелпер → Ст. хелпер")
            .append("\n§bМл. модер → Модер → Ст. модер → Админ");
        FormWindowSimple f = new FormWindowSimple(PRIVILEGES, text.toString());
        f.addButton(new ElementButton("§cНазад"));
        p.showFormWindow(f);
    }

    private void openModes(Player p) {
        FormWindowSimple f = new FormWindowSimple(MODES, "§7Выбери действие:");
        f.addButton(new ElementButton("§9СПАВН"));
        f.addButton(new ElementButton("§9СЛУЧАЙНАЯ ТЕЛЕПОРТАЦИЯ"));
        f.addButton(new ElementButton("§cНазад"));
        p.showFormWindow(f);
    }

    private void openServices(Player p) {
        FormWindowSimple f = new FormWindowSimple(SERVICES, "§7Сервисы NEXORA:");
        f.addButton(new ElementButton("§9МАГАЗИН МОНЕТ"));
        f.addButton(new ElementButton("§9БАЛАНС"));
        f.addButton(new ElementButton("§cНазад"));
        p.showFormWindow(f);
    }

    private void openSettings(Player p) {
        FormWindowSimple f = new FormWindowSimple(SETTINGS,
            "§7Персональные настройки сервера.\n\n§fОткрыть стандартные настройки Minecraft для этого мира.");
        f.addButton(new ElementButton("§9ОТКРЫТЬ НАСТРОЙКИ СЕРВЕРА"));
        f.addButton(new ElementButton("§cНазад"));
        p.showFormWindow(f);
    }

    private void handleSubmenu(Player p, String title, int id) {
        if (id < 0) return;
        if (id == (title.equals(PRIVILEGES) ? 0 : title.equals(SETTINGS) ? 1 : 2)) {
            if (title.equals(PRIVILEGES)) openProfile(p);
            else openMain(p);
            return;
        }
        String action = "";
        if (title.equals(MODES) && id == 0) action = "spawn";
        else if (title.equals(MODES) && id == 1) action = "rtp";
        else if (title.equals(SERVICES) && id == 0) action = "shop";
        else if (title.equals(SERVICES) && id == 1) action = "balance";
        else if (title.equals(SETTINGS) && id == 0) action = "settings";
        if (!action.isEmpty()) runConfiguredAction(p, action);
    }

    private String pluginString(String pluginName, String methodName, UUID uuid) {
        Object value = invoke(pluginName, methodName, new Class<?>[]{UUID.class}, uuid);
        return value instanceof String ? (String) value : "";
    }

    private String pluginLong(String pluginName, String methodName, UUID uuid) {
        Object value = invoke(pluginName, methodName, new Class<?>[]{UUID.class}, uuid);
        return value instanceof Number ? String.format(Locale.ROOT, "%,d", ((Number) value).longValue()) : "0";
    }

    private Object invoke(String pluginName, String methodName, Class<?>[] types, Object... args) {
        Plugin target = getServer().getPluginManager().getPlugin(pluginName);
        if (target == null || !target.isEnabled()) return null;
        try {
            Method method = target.getClass().getMethod(methodName, types);
            return method.invoke(target, args);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().warning("Не удалось получить данные " + pluginName + "." + methodName + ": " + exception.getMessage());
            return null;
        }
    }

    private void runConfiguredAction(Player p, String key) {
        String fallback = switch (key) {
            case "spawn" -> "spawn";
            case "rtp" -> "rtp";
            case "shop" -> "shop";
            case "balance" -> "balance";
            default -> "";
        };
        String command = getConfig().getString("actions." + key, fallback).trim();
        if (command.isEmpty()) {
            p.sendMessage(PREFIX + "§fРаздел §b" + key + " §fпока не подключён.");
            return;
        }
        if (command.startsWith("/")) command = command.substring(1);
        getServer().dispatchCommand(p, command);
    }
}
