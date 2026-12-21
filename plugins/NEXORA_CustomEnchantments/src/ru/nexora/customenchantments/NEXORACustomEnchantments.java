package ru.nexora.customenchantments;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.Listener;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;

import java.util.Locale;

public final class NEXORACustomEnchantments extends PluginBase {
    private EnchantmentModule module;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateConfig();
        module = new EnchantmentModule(this);
        getServer().getPluginManager().registerEvents((Listener) module, (Plugin) this);
        getLogger().info("NEXORA_CustomEnchantments 1.1.0 включён: расширенные уровни до 255.");
    }

    private void migrateConfig() {
        int configVersion = getConfig().getInt("settings.config-version", 0);
        if (configVersion < 2) {
            // Previous releases shipped with max-level: 5. Upgrade existing server
            // configs once, otherwise saveDefaultConfig would leave that old cap active.
            getConfig().set("settings.max-level", 255);
            getConfig().set("settings.config-version", 2);
            saveConfig();
            getLogger().info("Конфигурация обновлена: максимальный уровень чар теперь 255.");
        }
    }

    private boolean hasUnifiedPermission(CommandSender sender, String permission) {
        if (sender.isOp()) return true;
        if (sender instanceof cn.nukkit.Player player) {
            cn.nukkit.plugin.Plugin donate = getServer().getPluginManager().getPlugin("NEXORA_Donate");
            if (donate != null && donate.isEnabled()) {
                try {
                    Object allowed = donate.getClass()
                            .getMethod("hasPermission", java.util.UUID.class, String.class)
                            .invoke(donate, player.getUniqueId(), permission);
                    if (allowed instanceof Boolean) return (Boolean) allowed;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                    // Fall back to the native permission system.
                }
            }
        }
        return sender.hasPermission(permission);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("ce")) return false;
        if (args.length == 0 || args[0].equalsIgnoreCase("list") || args[0].equalsIgnoreCase("список")) {
            module.sendList(sender);
            return true;
        }
        if (!hasUnifiedPermission(sender, "nexora.customenchantments.admin")) {
            sender.sendMessage(module.prefix() + "§cНедостаточно прав.");
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда доступна только игроку.");
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if ((action.equals("enchant") || action.equals("add") || action.equals("дать")) && args.length >= 3) {
            module.apply(player, args[1], parseLevel(args[2]));
            return true;
        }
        if ((action.equals("remove") || action.equals("clear") || action.equals("снять")) && args.length >= 2) {
            module.remove(player, args[1]);
            return true;
        }
        player.sendMessage(module.prefix() + "§f/ce list §7— список чар");
        player.sendMessage(module.prefix() + "§f/ce enchant <id> <уровень> §7— зачаровать предмет в руке");
        player.sendMessage(module.prefix() + "§f/ce remove <id|all> §7— снять зачарование");
        return true;
    }

    private int parseLevel(String value) {
        try { return Integer.parseInt(value); } catch (NumberFormatException ignored) { return 1; }
    }

    public EnchantmentModule getModule() { return module; }
}
