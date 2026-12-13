/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.plugin.InternalPlugin
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.plugin.PluginManager
 */
package ru.nexora.pluginmanager;

import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.plugin.InternalPlugin;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.plugin.PluginManager;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

public final class NexoraPluginManager
extends PluginBase {
    public void onEnable() {
        this.getLogger().info("NEXORA PluginManager 1.0.0 \u0432\u043a\u043b\u044e\u0447\u0451\u043d. \u041a\u043e\u043c\u0430\u043d\u0434\u0430: /plugin");
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("nexora.pluginmanager.admin")) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432. \u0422\u0440\u0435\u0431\u0443\u0435\u0442\u0441\u044f nexora.pluginmanager.admin");
            return true;
        }
        if (args.length == 0) {
            this.sendHelp(sender);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list": {
                this.listPlugins(sender);
                break;
            }
            case "info": {
                if (args.length < 2) {
                    sender.sendMessage("\u00a7e\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /plugin info <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435>");
                    break;
                }
                this.showInfo(sender, args[1]);
                break;
            }
            case "reload": {
                if (args.length < 2) {
                    sender.sendMessage("\u00a7e\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /plugin reload <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435>");
                    break;
                }
                this.reloadOne(sender, args[1]);
                break;
            }
            case "reloadall": {
                this.reloadAll(sender);
                break;
            }
            default: {
                this.sendHelp(sender);
            }
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("\u00a76\u00a7lNEXORA \u00a7f\u0423\u043f\u0440\u0430\u0432\u043b\u0435\u043d\u0438\u0435 \u043f\u043b\u0430\u0433\u0438\u043d\u0430\u043c\u0438");
        sender.sendMessage("\u00a7e/plugin list \u00a77\u2014 \u0441\u043f\u0438\u0441\u043e\u043a \u0437\u0430\u0433\u0440\u0443\u0436\u0435\u043d\u043d\u044b\u0445 \u043f\u043b\u0430\u0433\u0438\u043d\u043e\u0432");
        sender.sendMessage("\u00a7e/plugin info <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435> \u00a77\u2014 \u0438\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f \u043e \u043f\u043b\u0430\u0433\u0438\u043d\u0435");
        sender.sendMessage("\u00a7e/plugin reload <\u043d\u0430\u0437\u0432\u0430\u043d\u0438\u0435> \u00a77\u2014 \u0432\u044b\u043a\u043b\u044e\u0447\u0438\u0442\u044c \u0438 \u0441\u043d\u043e\u0432\u0430 \u0432\u043a\u043b\u044e\u0447\u0438\u0442\u044c \u043f\u043b\u0430\u0433\u0438\u043d");
        sender.sendMessage("\u00a7e/plugin reloadall \u00a77\u2014 \u043f\u0435\u0440\u0435\u0437\u0430\u043f\u0443\u0441\u0442\u0438\u0442\u044c \u0436\u0438\u0437\u043d\u0435\u043d\u043d\u044b\u0439 \u0446\u0438\u043a\u043b \u0432\u0441\u0435\u0445 \u043f\u043b\u0430\u0433\u0438\u043d\u043e\u0432");
    }

    private void listPlugins(CommandSender sender) {
        Map plugins = this.getServer().getPluginManager().getPlugins();
        sender.sendMessage("\u00a76\u0417\u0430\u0433\u0440\u0443\u0436\u0435\u043d\u043e \u043f\u043b\u0430\u0433\u0438\u043d\u043e\u0432: \u00a7f" + plugins.size());
        for (Plugin plugin : plugins.values()) {
            String state = plugin.isEnabled() ? "\u00a7a\u0432\u043a\u043b\u044e\u0447\u0451\u043d" : "\u00a7c\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d";
            sender.sendMessage(" \u00a77\u2022 \u00a7f" + plugin.getName() + " \u00a78v" + plugin.getDescription().getVersion() + " \u00a77\u2014 " + state);
        }
    }

    private void showInfo(CommandSender sender, String name) {
        Plugin plugin = this.findPlugin(name);
        if (plugin == null) {
            sender.sendMessage("\u00a7c\u041f\u043b\u0430\u0433\u0438\u043d '" + name + "' \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d.");
            return;
        }
        sender.sendMessage("\u00a76\u0418\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f \u043e \u043f\u043b\u0430\u0433\u0438\u043d\u0435");
        sender.sendMessage("\u00a77\u041d\u0430\u0437\u0432\u0430\u043d\u0438\u0435: \u00a7f" + plugin.getName());
        sender.sendMessage("\u00a77\u0412\u0435\u0440\u0441\u0438\u044f: \u00a7f" + plugin.getDescription().getVersion());
        sender.sendMessage("\u00a77\u0410\u0432\u0442\u043e\u0440: \u00a7f" + String.join((CharSequence)", ", plugin.getDescription().getAuthors()));
        sender.sendMessage("\u00a77\u0421\u0442\u0430\u0442\u0443\u0441: " + (plugin.isEnabled() ? "\u00a7a\u0432\u043a\u043b\u044e\u0447\u0451\u043d" : "\u00a7c\u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d"));
        sender.sendMessage("\u00a77\u0424\u0430\u0439\u043b: \u00a7f" + (plugin.getFile() == null ? "\u043d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u0435\u043d" : plugin.getFile().getName()));
        sender.sendMessage("\u00a77\u0417\u0430\u0432\u0438\u0441\u0438\u043c\u043e\u0441\u0442\u0438: \u00a7f" + (plugin.getDescription().getDepend().isEmpty() ? "\u043d\u0435\u0442" : String.join((CharSequence)", ", plugin.getDescription().getDepend())));
    }

    private void reloadOne(CommandSender sender, String name) {
        Plugin plugin = this.findPlugin(name);
        if (plugin == null) {
            sender.sendMessage("\u00a7c\u041f\u043b\u0430\u0433\u0438\u043d '" + name + "' \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d.");
            return;
        }
        if (plugin == this || plugin == InternalPlugin.INSTANCE) {
            sender.sendMessage("\u00a7c\u041d\u0435\u043b\u044c\u0437\u044f \u043f\u0435\u0440\u0435\u0437\u0430\u0433\u0440\u0443\u0437\u0438\u0442\u044c \u0441\u0430\u043c \u043c\u0435\u043d\u0435\u0434\u0436\u0435\u0440 \u0438\u043b\u0438 \u0432\u043d\u0443\u0442\u0440\u0435\u043d\u043d\u0438\u0439 \u043f\u043b\u0430\u0433\u0438\u043d Nukkit-MOT.");
            return;
        }
        sender.sendMessage("\u00a7e\u041f\u0435\u0440\u0435\u0437\u0430\u0433\u0440\u0443\u0437\u043a\u0430 " + plugin.getName() + "...");
        if (this.restartLifecycle(plugin)) {
            sender.sendMessage("\u00a7a" + plugin.getName() + " \u0441\u043d\u043e\u0432\u0430 \u0432\u043a\u043b\u044e\u0447\u0451\u043d.");
        } else {
            sender.sendMessage("\u00a7c\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0432\u043a\u043b\u044e\u0447\u0438\u0442\u044c " + plugin.getName() + ". \u041f\u0440\u043e\u0432\u0435\u0440\u044c \u043a\u043e\u043d\u0441\u043e\u043b\u044c \u0441\u0435\u0440\u0432\u0435\u0440\u0430.");
        }
    }

    private void reloadAll(CommandSender sender) {
        PluginManager manager = this.getServer().getPluginManager();
        ArrayList ordered = new ArrayList(manager.getPlugins().values());
        ordered.removeIf(plugin -> plugin == this || plugin == InternalPlugin.INSTANCE);
        sender.sendMessage("\u00a7e\u041f\u0435\u0440\u0435\u0437\u0430\u043f\u0443\u0441\u043a \u0436\u0438\u0437\u043d\u0435\u043d\u043d\u043e\u0433\u043e \u0446\u0438\u043a\u043b\u0430 " + ordered.size() + " \u043f\u043b\u0430\u0433\u0438\u043d\u043e\u0432...");
        int disabled = 0;
        int enabled = 0;
        ArrayList reverse = new ArrayList(ordered);
        Collections.reverse(reverse);
        for (Plugin plugin2 : reverse) {
            try {
                if (!plugin2.isEnabled()) continue;
                manager.disablePlugin(plugin2);
                ++disabled;
            }
            catch (Throwable error) {
                this.getLogger().error("\u041e\u0448\u0438\u0431\u043a\u0430 \u043e\u0442\u043a\u043b\u044e\u0447\u0435\u043d\u0438\u044f " + plugin2.getName(), error);
            }
        }
        for (Plugin plugin2 : ordered) {
            try {
                if (!plugin2.isEnabled()) {
                    manager.enablePlugin(plugin2);
                }
                if (plugin2.isEnabled()) {
                    ++enabled;
                    continue;
                }
                this.getLogger().error("\u041f\u043b\u0430\u0433\u0438\u043d \u043e\u0441\u0442\u0430\u043b\u0441\u044f \u0432\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043d\u044b\u043c \u043f\u043e\u0441\u043b\u0435 reloadall: " + plugin2.getName());
            }
            catch (Throwable error) {
                this.getLogger().error("\u041e\u0448\u0438\u0431\u043a\u0430 \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u0438\u044f " + plugin2.getName(), error);
            }
        }
        sender.sendMessage("\u00a7a\u0413\u043e\u0442\u043e\u0432\u043e. \u0412\u044b\u043a\u043b\u044e\u0447\u0435\u043d\u043e: \u00a7f" + disabled + "\u00a7a, \u0441\u043d\u043e\u0432\u0430 \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u043e: \u00a7f" + enabled);
        if (enabled != ordered.size()) {
            sender.sendMessage("\u00a7c\u041d\u0435\u043a\u043e\u0442\u043e\u0440\u044b\u0435 \u043f\u043b\u0430\u0433\u0438\u043d\u044b \u043d\u0435 \u0437\u0430\u043f\u0443\u0441\u0442\u0438\u043b\u0438\u0441\u044c. \u041f\u043e\u0434\u0440\u043e\u0431\u043d\u043e\u0441\u0442\u0438 \u0432 \u043a\u043e\u043d\u0441\u043e\u043b\u0438.");
        }
    }

    private boolean restartLifecycle(Plugin plugin) {
        PluginManager manager = this.getServer().getPluginManager();
        try {
            manager.disablePlugin(plugin);
            manager.enablePlugin(plugin);
            return plugin.isEnabled();
        }
        catch (Throwable error) {
            this.getLogger().error("\u041e\u0448\u0438\u0431\u043a\u0430 \u043f\u0435\u0440\u0435\u0437\u0430\u0433\u0440\u0443\u0437\u043a\u0438 \u043f\u043b\u0430\u0433\u0438\u043d\u0430 " + plugin.getName(), error);
            return false;
        }
    }

    private Plugin findPlugin(String name) {
        for (Plugin plugin : this.getServer().getPluginManager().getPlugins().values()) {
            if (!plugin.getName().equalsIgnoreCase(name)) continue;
            return plugin;
        }
        return null;
    }
}

