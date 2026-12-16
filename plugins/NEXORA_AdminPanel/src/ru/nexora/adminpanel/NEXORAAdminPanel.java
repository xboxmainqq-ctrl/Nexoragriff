package ru.nexora.adminpanel;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerFormRespondedEvent;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.element.ElementInput;
import cn.nukkit.form.window.FormWindowCustom;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class NEXORAAdminPanel extends PluginBase implements Listener {
    private String accessPermission;
    private String chatPermission;
    private boolean includeOperators;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        accessPermission = getConfig().getString("access-permission", "nexora.adminpanel.access");
        chatPermission = getConfig().getString("chat-permission", "nexora.adminpanel.chat");
        includeOperators = getConfig().getBoolean("include-operators", true);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NEXORA_AdminPanel 1.0.0 включён. Команда: /adminpanel");
    }

    private boolean hasCentralPermission(Player player, String permission) {
        if (player == null || permission == null || permission.isBlank()) return false;
        Plugin central = getServer().getPluginManager().getPlugin("NEXORA_Permissions");
        if (central == null || !central.isEnabled()) return false;
        try {
            Object result = central.getClass().getMethod("hasPermission", UUID.class, String.class)
                    .invoke(central, player.getUniqueId(), permission);
            return Boolean.TRUE.equals(result);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    private boolean hasPermission(CommandSender sender, String permission) {
        if (sender.isOp()) return true;
        if (sender instanceof Player player) return hasCentralPermission(player, permission);
        return sender.hasPermission(permission);
    }

    private boolean hasPanelAccess(CommandSender sender) {
        return hasPermission(sender, accessPermission);
    }

    private boolean isStaff(Player player) {
        return (includeOperators && player.isOp()) || hasCentralPermission(player, accessPermission);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String name = command.getName().toLowerCase(Locale.ROOT);
        if (name.equals("adminpanel")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("§cПанель доступна только в игре.");
                return true;
            }
            if (!hasPanelAccess(player)) {
                player.sendMessage("§cУ тебя нет доступа к панели администрации.");
                return true;
            }
            openMain(player);
            return true;
        }
        if (name.equals("adminchat")) {
            if (args.length == 0) {
                sender.sendMessage("§cИспользование: /adminchat <сообщение>");
                return true;
            }
            if (!hasPermission(sender, chatPermission)) {
                sender.sendMessage("§cНет доступа к административному чату.");
                return true;
            }
            String message = String.join(" ", args);
            String author = sender instanceof Player p ? p.getName() : "CONSOLE";
            String line = "§9[АДМИН-ЧАТ] §b" + author + "§7: §f" + message;
            for (Player online : getServer().getOnlinePlayers().values()) {
                if (isStaff(online) || hasCentralPermission(online, chatPermission)) online.sendMessage(line);
            }
            getLogger().info("[ADMIN CHAT] " + author + ": " + message);
            return true;
        }
        return false;
    }

    private void openMain(Player player) {
        int online = getServer().getOnlinePlayers().size();
        int staff = staffPlayers().size();
        int max = getServer().getMaxPlayers();
        FormWindowSimple form = new FormWindowSimple("§l§9NEXORA §f| §1ADMIN PANEL",
                "§9СИСТЕМА УПРАВЛЕНИЯ СЕРВЕРОМ\n"
                + "§fИгроки онлайн: §b" + online + "§7/§b" + max + "\n"
                + "§fАдминистрация онлайн: §b" + staff + "\n"
                + "§fТвой аккаунт: §a" + player.getName() + "\n\n"
                + "§7Выбери нужный раздел:");
        form.addButton(new ElementButton("§9Игроки онлайн\n§7Поиск и управление"));
        form.addButton(new ElementButton("§9Администрация онлайн\n§7Список персонала"));
        form.addButton(new ElementButton("§9Жалобы и репорты\n§7Открыть список обращений"));
        form.addButton(new ElementButton("§9Админ-чат\n§7Закрытое общение"));
        form.addButton(new ElementButton("§9Статистика сервера\n§7Онлайн и показатели"));
        form.addButton(new ElementButton("§cЗакрыть"));
        player.showFormWindow(form);
    }

    @EventHandler
    public void onForm(PlayerFormRespondedEvent event) {
        Player player = event.getPlayer();
        if (!hasPanelAccess(player)) return;
        if (event.getWindow() instanceof FormWindowCustom custom
                && custom.getTitle() != null && custom.getTitle().contains("АДМИН-ЧАТ")
                && custom.getResponse() != null) {
            String message = custom.getResponse().getInputResponse(0);
            if (message != null && !message.trim().isEmpty()) {
                getServer().dispatchCommand(player, "adminchat " + message.trim());
            }
            return;
        }
        if (!(event.getWindow() instanceof FormWindowSimple form) || form.getResponse() == null) return;
        String title = form.getTitle();
        if (title == null || !title.contains("NEXORA") && !title.contains("АДМИН-ЧАТ")
                && !title.contains("ОБРАЩЕНИЯ") && !title.contains("ИГРОКИ")
                && !title.contains("АДМИНИСТРАЦИЯ") && !title.contains("СТАТИСТИКА")
                && !title.contains("УПРАВЛЕНИЕ:")) return;
        int button = form.getResponse().getClickedButtonId();
        if (title.contains("ADMIN PANEL")) {
            switch (button) {
                case 0 -> openPlayers(player);
                case 1 -> openStaff(player);
                case 2 -> openReports(player);
                case 3 -> openAdminChat(player);
                case 4 -> openStats(player);
                default -> { }
            }
        } else if (title.contains("ИГРОКИ")) {
            if (button >= 0) openPlayerActions(player, button);
        } else if (title.contains("АДМИНИСТРАЦИЯ")) {
            openMain(player);
        } else if (title.contains("ОБРАЩЕНИЯ")) {
            if (button == 0) getServer().dispatchCommand(player, "reports");
            else openMain(player);
        } else if (title.contains("СТАТИСТИКА")) {
            openMain(player);
        } else if (title.contains("АДМИН-ЧАТ")) {
            player.sendMessage("§9NEXORA §8» §fНапиши: §b/adminchat <сообщение>");
            openMain(player);
        } else if (title.contains("УПРАВЛЕНИЕ:")) {
            if (button == 0) {
                player.sendMessage("§9NEXORA §8» §fДля кика используй §b/kick <ник> <причина>");
            } else if (button == 1) {
                player.sendMessage("§9NEXORA §8» §fДля мута используй §b/mute <ник> <время> <причина>");
            } else if (button == 2) {
                player.sendMessage("§9NEXORA §8» §fДля бана используй §b/ban <ник> <время> <причина>");
            }
            openPlayers(player);
        }
    }

    private void openPlayers(Player player) {
        List<Player> online = new ArrayList<>(getServer().getOnlinePlayers().values());
        online.sort(Comparator.comparing(p -> p.getName().toLowerCase(Locale.ROOT)));
        FormWindowSimple form = new FormWindowSimple("§l§9ИГРОКИ ОНЛАЙН", "§7Выбери игрока для просмотра действий.");
        for (Player target : online) {
            form.addButton(new ElementButton("§f" + target.getName() + "\n§7" + target.getLevel().getName()
                    + " §8| §7" + target.getFloorX() + ", " + target.getFloorY() + ", " + target.getFloorZ()));
        }
        form.addButton(new ElementButton("§cНазад"));
        player.showFormWindow(form);
    }

    private void openPlayerActions(Player player, int index) {
        List<Player> online = new ArrayList<>(getServer().getOnlinePlayers().values());
        online.sort(Comparator.comparing(p -> p.getName().toLowerCase(Locale.ROOT)));
        if (index < 0 || index >= online.size()) { openMain(player); return; }
        Player target = online.get(index);
        FormWindowSimple form = new FormWindowSimple("§l§9УПРАВЛЕНИЕ: " + target.getName(),
                "§fИгрок: §b" + target.getName() + "\n§fМир: §b" + target.getLevel().getName()
                + "\n§fКоординаты: §b" + target.getFloorX() + ", " + target.getFloorY() + ", " + target.getFloorZ());
        form.addButton(new ElementButton("§9Kick"));
        form.addButton(new ElementButton("§9Mute"));
        form.addButton(new ElementButton("§9Ban"));
        form.addButton(new ElementButton("§cНазад"));
        player.showFormWindow(form);
    }

    private void openStaff(Player player) {
        List<Player> staff = staffPlayers();
        FormWindowSimple form = new FormWindowSimple("§l§9АДМИНИСТРАЦИЯ ОНЛАЙН",
                "§fСейчас на сервере: §b" + staff.size() + "\n§7Список сотрудников:");
        if (staff.isEmpty()) form.addButton(new ElementButton("§7Сейчас никого нет"));
        for (Player member : staff) {
            form.addButton(new ElementButton("§b" + member.getName() + "\n§7" + (member.isOp() ? "Оператор" : "Сотрудник")));
        }
        form.addButton(new ElementButton("§cНазад"));
        player.showFormWindow(form);
    }

    private List<Player> staffPlayers() {
        List<Player> result = new ArrayList<>();
        for (Player online : getServer().getOnlinePlayers().values()) if (isStaff(online)) result.add(online);
        result.sort(Comparator.comparing(p -> p.getName().toLowerCase(Locale.ROOT)));
        return result;
    }

    private void openReports(Player player) {
        FormWindowSimple form = new FormWindowSimple("§l§9ОБРАЩЕНИЯ",
                "§fСистема обращений NEXORA\n\n"
                + "§7Для просмотра действующих репортов нажми кнопку ниже.\n"
                + "§7Будет вызвана встроенная система NEXORA_Survival.");
        form.addButton(new ElementButton("§9Открыть /reports"));
        form.addButton(new ElementButton("§cНазад"));
        player.showFormWindow(form);
    }

    private void openAdminChat(Player player) {
        if (!hasCentralPermission(player, chatPermission) && !player.isOp()) {
            player.sendMessage("§cНет доступа к административному чату.");
            return;
        }
        FormWindowCustom form = new FormWindowCustom("§l§9АДМИН-ЧАТ");
        form.addElement(new ElementInput("Сообщение для администрации", "Введите текст..."));
        player.showFormWindow(form);
    }

    private void openStats(Player player) {
        int online = getServer().getOnlinePlayers().size();
        int staff = staffPlayers().size();
        FormWindowSimple form = new FormWindowSimple("§l§9СТАТИСТИКА СЕРВЕРА",
                "§fИгроков онлайн: §b" + online + "§7/§b" + getServer().getMaxPlayers()
                + "\n§fАдминистрации онлайн: §b" + staff
                + "\n§fМир игрока: §b" + player.getLevel().getName()
                + "\n\n§7Подробные TPS и память добавим следующим этапом.");
        form.addButton(new ElementButton("§9Обновить"));
        form.addButton(new ElementButton("§cНазад"));
        player.showFormWindow(form);
    }
}
