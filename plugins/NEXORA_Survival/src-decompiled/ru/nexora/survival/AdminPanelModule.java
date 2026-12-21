package ru.nexora.survival;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowSimple;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Permission-aware Bedrock admin panel. Every action is checked against the
 * same cumulative staff/donor command policy used by chat commands.
 */
final class AdminPanelModule {
    private static final String PREFIX = NEXORASurvival.PREFIX;
    private static final String[] STAFF_LEVELS = {
        "junior_helper", "helper", "senior_helper", "junior_moder",
        "moder", "senior_moder", "admin", "staff"
    };

    private final NEXORASurvival plugin;

    AdminPanelModule(NEXORASurvival plugin) {
        this.plugin = plugin;
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        if (!command.equalsIgnoreCase("adminpanel") && !command.equalsIgnoreCase("apanel")) {
            return false;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cПанель доступна только игроку.");
            return true;
        }
        if (!can(player, "adminpanel")) {
            player.sendMessage(PREFIX + "§cУ твоего статуса нет доступа к админ-панели.");
            return true;
        }
        openRoot(player);
        return true;
    }

    private boolean can(Player player, String command) {
        return player.isOp() || plugin.rankBridge().hasCommand(player.getUniqueId(), command);
    }

    private void openRoot(Player player) {
        List<String> labels = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();

        if (can(player, "reports")) {
            labels.add("§cЖалобы §7— просмотр и обработка");
            actions.add(() -> plugin.getServer().dispatchCommand(player, "reports"));
        }
        if (can(player, "kick") || can(player, "mute") || can(player, "ban") || can(player, "tp")) {
            labels.add("§bИгроки онлайн §7— управление");
            actions.add(() -> openPlayers(player));
        }
        if (can(player, "adminrank")) {
            labels.add("§6Административные ранги");
            actions.add(() -> plugin.getServer().dispatchCommand(player, "adminrank list"));
        }
        if (can(player, "adminchat")) {
            labels.add("§dАдмин-чат");
            actions.add(() -> plugin.getServer().dispatchCommand(player, "adminchat"));
        }
        labels.add("§7Закрыть");

        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §cАДМИН-ПАНЕЛЬ",
                "§7Твой статус: §f" + plugin.rankBridge().rankId(player.getUniqueId())
                + "\n§7Доступные разделы определяются твоими правами.");
        for (String label : labels) form.addButton(new ElementButton(label));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int selected = form.getResponse().getClickedButtonId();
            if (selected >= 0 && selected < actions.size()) actions.get(selected).run();
        }));
        player.showFormWindow((FormWindow) form);
    }

    private void openPlayers(Player actor) {
        List<Player> targets = new ArrayList<>();
        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §bИГРОКИ ОНЛАЙН",
                "§7Выбери игрока для доступных действий.");
        for (Player target : plugin.getServer().getOnlinePlayers().values()) {
            if (target == actor) continue;
            if (!mayManage(actor, target)) continue;
            targets.add(target);
            form.addButton(new ElementButton("§f" + target.getName()
                    + "\n§7" + plugin.rankBridge().rankId(target.getUniqueId())));
        }
        form.addButton(new ElementButton("§cНазад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !actor.isOnline()) return;
            int selected = form.getResponse().getClickedButtonId();
            if (selected >= 0 && selected < targets.size()) {
                Player target = targets.get(selected);
                if (target.isOnline() && mayManage(actor, target)) openTargetActions(actor, target);
            } else if (selected == targets.size()) {
                openRoot(actor);
            }
        }));
        actor.showFormWindow((FormWindow) form);
    }

    private void openTargetActions(Player actor, Player target) {
        List<Runnable> actions = new ArrayList<>();
        FormWindowSimple form = new FormWindowSimple("§l§0NEXORA §8| §f" + target.getName(),
                "§7Выбери действие. Недоступные по рангу действия не отображаются.");
        if (can(actor, "tp")) {
            form.addButton(new ElementButton("§bТелепортироваться к игроку"));
            actions.add(() -> {
                if (target.isOnline()) actor.teleport(target.getLocation());
            });
        }
        if (can(actor, "kick")) {
            form.addButton(new ElementButton("§eКикнуть"));
            actions.add(() -> {
                if (target.isOnline()) target.kick("§cИсключён администрацией NEXORA.");
            });
        }
        if (can(actor, "mute")) {
            form.addButton(new ElementButton("§6Мут на 10 минут"));
            actions.add(() -> plugin.getServer().dispatchCommand(actor,
                    "mute " + target.getName() + " 10m Нарушение правил"));
        }
        if (can(actor, "ban")) {
            form.addButton(new ElementButton("§cБан на 1 день"));
            actions.add(() -> plugin.getServer().dispatchCommand(actor,
                    "ban " + target.getName() + " 1d Нарушение правил"));
        }
        form.addButton(new ElementButton("§7Назад"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !actor.isOnline()) return;
            int selected = form.getResponse().getClickedButtonId();
            if (selected >= 0 && selected < actions.size()) {
                if (!target.isOnline() || !mayManage(actor, target)) {
                    actor.sendMessage(PREFIX + "§cИгрок больше недоступен для этого действия.");
                    return;
                }
                actions.get(selected).run();
            } else if (selected == actions.size()) {
                openPlayers(actor);
            }
        }));
        actor.showFormWindow((FormWindow) form);
    }

    private boolean mayManage(Player actor, Player target) {
        if (actor.isOp()) return true;
        if (target.isOp()) return false;
        int actorLevel = staffLevel(plugin.rankBridge().rankId(actor.getUniqueId()));
        int targetLevel = staffLevel(plugin.rankBridge().rankId(target.getUniqueId()));
        return targetLevel < 0 || actorLevel > targetLevel;
    }

    private int staffLevel(String rank) {
        String normalized = rank == null ? "" : rank.toLowerCase(Locale.ROOT);
        for (int i = 0; i < STAFF_LEVELS.length; i++) {
            if (STAFF_LEVELS[i].equals(normalized)) return i;
        }
        return -1;
    }
}
