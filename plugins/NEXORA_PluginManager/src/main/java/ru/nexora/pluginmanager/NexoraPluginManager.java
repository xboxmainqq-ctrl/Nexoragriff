package ru.nexora.pluginmanager;

import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.plugin.InternalPlugin;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.plugin.PluginManager;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;

public final class NexoraPluginManager extends PluginBase {

    @Override
    public void onEnable() {
        getLogger().info("NEXORA PluginManager 1.0.0 включён. Команда: /plugin");
    }

    private boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender instanceof cn.nukkit.Player player) {
            cn.nukkit.plugin.Plugin donate = this.getServer().getPluginManager().getPlugin("NEXORA_Donate");
            if (donate != null && donate.isEnabled()) {
                try {
                    Object allowed = donate.getClass().getMethod("hasPermission", java.util.UUID.class, String.class)
                        .invoke(donate, player.getUniqueId(), permission);
                    if (Boolean.TRUE.equals(allowed)) return true;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Preserve native Nukkit permissions when the bridge is unavailable.
                }
            }
        }
        return sender.isOp() || sender.hasPermission(permission);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!this.hasUnifiedPermission(sender, "nexora.pluginmanager.admin")) {
            sender.sendMessage("§cНедостаточно прав. Требуется nexora.pluginmanager.admin");
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> listPlugins(sender);
            case "info" -> {
                if (args.length < 2) sender.sendMessage("§eИспользование: /plugin info <название>");
                else showInfo(sender, args[1]);
            }
            case "reload" -> {
                if (args.length < 2) sender.sendMessage("§eИспользование: /plugin reload <название>");
                else reloadOne(sender, args[1]);
            }
            case "reloadall" -> sender.sendMessage("§cКоманда /plugin reloadall отключена: массовая перезагрузка нарушает зависимости плагинов. Используй полный перезапуск сервера.");
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6§lNEXORA §fУправление плагинами");
        sender.sendMessage("§e/plugin list §7— список загруженных плагинов");
        sender.sendMessage("§e/plugin info <название> §7— информация о плагине");
        sender.sendMessage("§e/plugin reload <название> §7— выключить и снова включить плагин");
    }

    private void listPlugins(CommandSender sender) {
        Map<String, Plugin> plugins = getServer().getPluginManager().getPlugins();
        sender.sendMessage("§6Загружено плагинов: §f" + plugins.size());
        for (Plugin plugin : plugins.values()) {
            String state = plugin.isEnabled() ? "§aвключён" : "§cвыключен";
            sender.sendMessage(" §7• §f" + plugin.getName() + " §8v" + plugin.getDescription().getVersion() + " §7— " + state);
        }
    }

    private void showInfo(CommandSender sender, String name) {
        Plugin plugin = findPlugin(name);
        if (plugin == null) {
            sender.sendMessage("§cПлагин '" + name + "' не найден.");
            return;
        }
        sender.sendMessage("§6Информация о плагине");
        sender.sendMessage("§7Название: §f" + plugin.getName());
        sender.sendMessage("§7Версия: §f" + plugin.getDescription().getVersion());
        sender.sendMessage("§7Автор: §f" + String.join(", ", plugin.getDescription().getAuthors()));
        sender.sendMessage("§7Статус: " + (plugin.isEnabled() ? "§aвключён" : "§cвыключен"));
        sender.sendMessage("§7Файл: §f" + (plugin.getFile() == null ? "неизвестен" : plugin.getFile().getName()));
        sender.sendMessage("§7Зависимости: §f" + (plugin.getDescription().getDepend().isEmpty() ? "нет" : String.join(", ", plugin.getDescription().getDepend())));
    }

    private void reloadOne(CommandSender sender, String name) {
        Plugin plugin = findPlugin(name);
        if (plugin == null) {
            sender.sendMessage("§cПлагин '" + name + "' не найден.");
            return;
        }
        if (plugin == this || plugin == InternalPlugin.INSTANCE) {
            sender.sendMessage("§cНельзя перезагрузить сам менеджер или внутренний плагин Nukkit-MOT.");
            return;
        }
        String dependent = findEnabledDependent(plugin);
        if (dependent != null) {
            sender.sendMessage("§cНельзя перезагрузить " + plugin.getName()
                    + ": от него зависит включённый плагин " + dependent + ". Перезапусти сервер.");
            return;
        }
        sender.sendMessage("§eПерезагрузка " + plugin.getName() + "...");
        if (restartLifecycle(plugin)) sender.sendMessage("§a" + plugin.getName() + " снова включён.");
        else sender.sendMessage("§cНе удалось включить " + plugin.getName() + ". Проверь консоль сервера.");
    }

    private String findEnabledDependent(Plugin target) {
        String targetName = target.getName();
        for (Plugin candidate : getServer().getPluginManager().getPlugins().values()) {
            if (!candidate.isEnabled() || candidate == target) {
                continue;
            }
            if (declaresDependency(candidate, "getDepend", targetName)
                    || declaresDependency(candidate, "getSoftDepend", targetName)) {
                return candidate.getName();
            }
        }
        return null;
    }

    private boolean declaresDependency(Plugin plugin, String accessor, String targetName) {
        try {
            Method method = plugin.getDescription().getClass().getMethod(accessor);
            Object value = method.invoke(plugin.getDescription());
            if (value instanceof Iterable<?> dependencies) {
                for (Object dependency : dependencies) {
                    if (dependency != null && targetName.equalsIgnoreCase(dependency.toString())) {
                        return true;
                    }
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // Some Nukkit-MOT builds expose only hard dependencies.
        }
        return false;
    }

    private boolean restartLifecycle(Plugin plugin) {
        PluginManager manager = getServer().getPluginManager();
        try {
            manager.disablePlugin(plugin);
            manager.enablePlugin(plugin);
            return plugin.isEnabled();
        } catch (Throwable error) {
            getLogger().error("Ошибка перезагрузки плагина " + plugin.getName(), error);
            return false;
        }
    }

    private Plugin findPlugin(String name) {
        for (Plugin plugin : getServer().getPluginManager().getPlugins().values()) {
            if (plugin.getName().equalsIgnoreCase(name)) return plugin;
        }
        return null;
    }
}
