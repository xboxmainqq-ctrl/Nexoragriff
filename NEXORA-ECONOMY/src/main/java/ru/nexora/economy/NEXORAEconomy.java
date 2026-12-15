package ru.nexora.economy;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import cn.nukkit.utils.ConfigSection;
import ru.nexora.api.NEXORAAPI;
import ru.nexora.api.economy.EconomyAccount;
import ru.nexora.api.economy.EconomyService;
import ru.nexora.api.player.PlayerProfileService;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

public final class NEXORAEconomy extends PluginBase implements Listener {
    private static final String PREFIX = "§6✦ NEXORA §8» ";
    private EconomyService economy;
    private PlayerProfileService profiles;
    private CompletableFuture<Void> migration = CompletableFuture.completedFuture(null);

    @Override
    public void onEnable() {
        NEXORAAPI api = NEXORAAPI.getInstance();
        if (api == null) {
            getLogger().error("NEXORA_API is not initialized; disabling NEXORA_ECONOMY.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        economy = api.getServiceManager().get(EconomyService.class).orElse(null);
        profiles = api.getServiceManager().get(PlayerProfileService.class).orElse(null);
        if (economy == null || profiles == null) {
            getLogger().error("NEXORA_DATA economy/profile services are unavailable; disabling NEXORA_ECONOMY.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        migrateLegacyBalances();
        getLogger().info("NEXORA_ECONOMY v1.0.0 enabled. Economy is provided by NEXORA_DATA.");
    }

    @Override
    public void onDisable() {
        getLogger().info("NEXORA_ECONOMY disabled.");
    }

    private void migrateLegacyBalances() {
        String configured = getConfig().getString("economy.migration.legacy-file", "../NEXORA_Survival/economy.yml");
        File legacy = new File(getDataFolder(), configured);
        try {
            legacy = legacy.getCanonicalFile();
        } catch (Exception exception) {
            getLogger().error("Cannot resolve legacy economy file.", exception);
            return;
        }
        if (!legacy.isFile()) {
            getLogger().info("Legacy Survival economy file not found; no balance migration is needed.");
            return;
        }

        Config old = new Config(legacy, Config.YAML);
        ConfigSection balances = old.getSection("balances");
        List<CompletableFuture<?>> imports = new ArrayList<>();
        int count = 0;
        for (String rawId : balances.getKeys(false)) {
            UUID playerId;
            try {
                playerId = UUID.fromString(rawId);
            } catch (IllegalArgumentException ignored) {
                getLogger().warning("Skipped invalid UUID in legacy economy: " + rawId);
                continue;
            }
            long value = Math.max(0L, old.getLong("balances." + rawId, 0L));
            imports.add(economy.initializeAccount(playerId, BigDecimal.valueOf(value)).toCompletableFuture());
            String legacyName = old.getString("names." + rawId, rawId.substring(0, 8));
            imports.add(profiles.findById(playerId).thenCompose(existing -> existing.isPresent()
                    ? CompletableFuture.completedFuture(existing.get())
                    : profiles.loadOrCreate(playerId, legacyName)).toCompletableFuture());
            count++;
        }
        migration = CompletableFuture.allOf(imports.toArray(CompletableFuture[]::new));
        int imported = count;
        migration.whenComplete((ignored, error) -> {
            if (error != null) {
                getLogger().error("Legacy balance migration failed. The old economy.yml was not modified.", error);
            } else {
                getLogger().info("Legacy balance migration checked " + imported
                        + " accounts. Existing SQLite accounts were preserved; no legacy file was changed.");
            }
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        migration.handle((ignored, migrationError) -> null).thenCompose(ignored -> economy.initializeAccount(
                        player.getUniqueId(),
                        BigDecimal.valueOf(Math.max(0L, getConfig().getLong("economy.start-balance", 100L)))))
                .thenCompose(created -> profiles.loadOrCreate(player.getUniqueId(), player.getName()))
                .whenComplete((profile, error) -> {
                    if (error != null) {
                        getLogger().error("Could not initialize economy/profile for " + player.getName(), error);
                    }
                });
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        return switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "balance" -> { balance(sender, args); yield true; }
            case "pay" -> { pay(sender, args); yield true; }
            case "baltop" -> { baltop(sender); yield true; }
            case "eco" -> { eco(sender, args); yield true; }
            default -> false;
        };
    }

    private void balance(CommandSender sender, String[] args) {
        Player target;
        if (args.length > 0) {
            target = getServer().getPlayer(args[0]);
            if (target == null) {
                sender.sendMessage(PREFIX + "§cИгрок не найден или не в сети.");
                return;
            }
        } else if (sender instanceof Player player) {
            target = player;
        } else {
            sender.sendMessage("§e/balance <игрок>");
            return;
        }
        Player selected = target;
        economy.getBalance(selected.getUniqueId()).whenComplete((amount, error) -> runMain(() -> {
            if (error != null) {
                sender.sendMessage(PREFIX + "§cНе удалось получить баланс.");
                getLogger().error("Balance lookup failed.", error);
                return;
            }
            sender.sendMessage(PREFIX + (selected == sender ? "§7Твой баланс: " : "§7Баланс §f" + selected.getName() + "§7: ")
                    + money(amount));
        }));
    }

    private void pay(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "§cКоманда доступна только игроку.");
            return;
        }
        if (args.length < 2) {
            player.sendMessage("§e/pay <игрок> <сумма>");
            return;
        }
        Player target = getServer().getPlayer(args[0]);
        if (target == null) {
            player.sendMessage(PREFIX + "§cИгрок не найден или не в сети.");
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(PREFIX + "§cНельзя переводить деньги самому себе.");
            return;
        }
        BigDecimal amount = parseAmount(args[1]);
        if (amount == null) {
            player.sendMessage(PREFIX + "§cСумма должна быть положительным целым числом.");
            return;
        }
        economy.transfer(player.getUniqueId(), target.getUniqueId(), amount, "Игроку " + target.getName())
                .whenComplete((transactions, error) -> runMain(() -> {
                    if (error != null) {
                        player.sendMessage(PREFIX + "§cПеревод не выполнен: недостаточно средств или ошибка базы.");
                        getLogger().warning("Transfer failed: " + error.getMessage());
                        return;
                    }
                    player.sendMessage(PREFIX + "§aПереведено §f" + target.getName() + "§a: " + money(amount));
                    if (target.isOnline()) {
                        target.sendMessage(PREFIX + "§f" + player.getName() + " §aотправил тебе " + money(amount));
                    }
                }));
    }

    private void baltop(CommandSender sender) {
        economy.getTopBalances(10).whenComplete((rows, error) -> runMain(() -> {
            if (error != null) {
                sender.sendMessage(PREFIX + "§cНе удалось загрузить рейтинг.");
                getLogger().error("Economy leaderboard failed.", error);
                return;
            }
            sender.sendMessage("§6✦ NEXORA §8» §6Самые богатые игроки:");
            if (rows.isEmpty()) {
                sender.sendMessage("§7Пока никого нет.");
                return;
            }
            int place = 1;
            for (EconomyAccount row : rows) {
                sender.sendMessage("§8" + place++ + ". §f" + row.lastKnownName() + " §8— " + money(row.balance()));
            }
        }));
    }

    private void eco(CommandSender sender, String[] args) {
        if (!sender.hasPermission("nexora.economy.admin") && !sender.isOp()) {
            sender.sendMessage(PREFIX + "§cНедостаточно прав.");
            return;
        }
        if (args.length < 3) {
            sender.sendMessage("§e/eco <give|take|set> <игрок> <сумма>");
            return;
        }
        Player target = getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage(PREFIX + "§cИгрок не найден или не в сети.");
            return;
        }
        BigDecimal amount = parseAmount(args[2], true);
        if (amount == null) {
            sender.sendMessage(PREFIX + "§cУкажи целую сумму от 0 до 1 000 000 000.");
            return;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        CompletionStage<?> operation;
        if (action.equals("give")) {
            operation = economy.deposit(target.getUniqueId(), amount, "Администратор: выдача");
        } else if (action.equals("take")) {
            if (amount.signum() == 0) { sender.sendMessage(PREFIX + "§cСумма должна быть больше нуля."); return; }
            operation = economy.withdraw(target.getUniqueId(), amount, "Администратор: снятие");
        } else if (action.equals("set")) {
            operation = economy.getBalance(target.getUniqueId()).thenCompose(current -> {
                int comparison = amount.compareTo(current);
                if (comparison > 0) return economy.deposit(target.getUniqueId(), amount.subtract(current), "Администратор: установка баланса");
                if (comparison < 0) return economy.withdraw(target.getUniqueId(), current.subtract(amount), "Администратор: установка баланса");
                return CompletableFuture.completedFuture(null);
            });
        } else {
            sender.sendMessage("§e/eco <give|take|set> <игрок> <сумма>");
            return;
        }
        operation.whenComplete((ignored, error) -> runMain(() -> {
            if (error != null) {
                sender.sendMessage(PREFIX + "§cОперация не выполнена.");
                getLogger().warning("Admin economy operation failed: " + error.getMessage());
            } else {
                economy.getBalance(target.getUniqueId()).whenComplete((balance, balanceError) -> runMain(() -> {
                    if (balanceError == null) {
                        sender.sendMessage(PREFIX + "§aБаланс §f" + target.getName() + "§a: " + money(balance));
                    }
                }));
            }
        }));
    }

    private BigDecimal parseAmount(String raw) { return parseAmount(raw, false); }

    private BigDecimal parseAmount(String raw, boolean allowZero) {
        try {
            long value = Long.parseLong(raw.replace("_", "").replace(",", "").trim());
            if (value < 0 || value > 1_000_000_000L || (!allowZero && value == 0)) return null;
            return BigDecimal.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String money(BigDecimal value) {
        return "§e" + value.setScale(0, RoundingMode.DOWN).toPlainString()
                + " §6" + getConfig().getString("economy.currency", "монет");
    }

    private void runMain(Runnable task) {
        getServer().getScheduler().scheduleTask(this, task);
    }
}
