package ru.nexora.donate;

import cn.nukkit.Player;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.utils.Config;
import ru.nexora.api.economy.PremiumCurrencyService;

import java.io.File;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Premium wallet backed by NEXORA_DATA. Kept separate from Survival coins. */
final class NexCoinsModule implements Listener {
    private final NEXORADonate plugin;
    private final PremiumCurrencyService wallet;
    private final Config legacyData;
    private final ConcurrentMap<UUID, Long> balanceCache = new ConcurrentHashMap<>();

    NexCoinsModule(NEXORADonate plugin, PremiumCurrencyService wallet) {
        this.plugin = plugin;
        this.wallet = wallet;
        this.legacyData = new Config(new File(plugin.getDataFolder(), "nexcoins.yml"), Config.YAML);
        migrateLegacyBalances();
    }

    private void migrateLegacyBalances() {
        for (String rawId : legacyData.getSection("balances").getKeys(false)) {
            UUID playerId;
            try { playerId = UUID.fromString(rawId); }
            catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Skipped invalid UUID in legacy NEXCoins wallet: " + rawId);
                continue;
            }
            long legacyBalance = Math.max(0L, legacyData.getLong("balances." + rawId, 0L));
            wallet.initializePremiumAccount(playerId, legacyBalance).thenCompose(created -> wallet.getPremiumBalance(playerId))
                    .whenComplete((balance, error) -> {
                        if (error != null) plugin.getLogger().error("Could not migrate NEXCoins for " + rawId, error);
                        else balanceCache.put(playerId, balance);
                    });
        }
    }

    long balance(UUID uuid) { return uuid == null ? 0L : balanceCache.getOrDefault(uuid, 0L); }

    void refreshBalance(UUID uuid, java.util.function.LongConsumer callback) {
        wallet.getPremiumBalance(uuid).whenComplete((amount, error) -> plugin.runMain(() -> {
            if (error != null) {
                plugin.getLogger().error("NEXCoins balance lookup failed.", error);
                callback.accept(-1L);
                return;
            }
            balanceCache.put(uuid, amount);
            callback.accept(amount);
        }));
    }

    boolean deposit(UUID uuid, long amount) {
        if (uuid == null || amount <= 0L) return false;
        wallet.depositPremium(uuid, amount).whenComplete((updated, error) -> plugin.runMain(() -> {
            if (error != null) plugin.getLogger().error("NEXCoins deposit failed.", error);
            else balanceCache.put(uuid, updated);
        }));
        return true;
    }

    boolean withdraw(UUID uuid, long amount) {
        if (uuid == null || amount <= 0L) return false;
        wallet.withdrawPremium(uuid, amount).whenComplete((updated, error) -> plugin.runMain(() -> {
            if (error != null) plugin.getLogger().error("NEXCoins withdrawal failed.", error);
            else balanceCache.put(uuid, updated);
        }));
        return true;
    }

    void flush() { legacyData.save(); }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        legacyData.set("names." + player.getUniqueId(), player.getName());
        legacyData.save();
        refreshBalance(player.getUniqueId(), ignored -> { });
    }

    boolean handle(CommandSender sender, String command, String[] args) {
        if (command.equals("nexcoins")) {
            if (!(sender instanceof Player) && args.length == 0) {
                sender.sendMessage("§eИспользуй: /nexcoins <игрок>");
                return true;
            }
            if (args.length == 0) {
                Player player = (Player) sender;
                refreshBalance(player.getUniqueId(), amount -> {
                    if (amount >= 0) sender.sendMessage("§8[§b✦ §lNEXORA§8] §7Твой баланс: §b§l" + amount + " NEXCoins");
                    else sender.sendMessage("§cНе удалось получить баланс NEXCoins.");
                });
                return true;
            }
            if (!isManager(sender)) { sender.sendMessage("§cНедостаточно прав."); return true; }
            Player target = plugin.getServer().getPlayer(args[0]);
            if (target == null) { sender.sendMessage("§cИгрок должен быть онлайн."); return true; }
            refreshBalance(target.getUniqueId(), amount -> {
                if (amount >= 0) sender.sendMessage("§8[§b✦ §lNEXORA§8] §7Баланс §f" + target.getName() + "§7: §b§l" + amount + " NEXCoins");
                else sender.sendMessage("§cНе удалось получить баланс NEXCoins.");
            });
            return true;
        }

        if (!isManager(sender)) { sender.sendMessage("§cНедостаточно прав."); return true; }
        if (args.length != 3) { sender.sendMessage("§e/nexcoin <give|take|set> <игрок> <количество>"); return true; }
        Player target = plugin.getServer().getPlayer(args[1]);
        if (target == null) { sender.sendMessage("§cИгрок должен быть онлайн."); return true; }
        long amount;
        try { amount = Long.parseLong(args[2]); }
        catch (NumberFormatException exception) { amount = -1L; }
        String action = args[0].toLowerCase(java.util.Locale.ROOT);
        if (amount < 0L || amount > 1_000_000_000L || (amount == 0L && !action.equals("set"))) {
            sender.sendMessage("§cУкажи корректное количество от 1 до 1 000 000 000 (для set можно 0).");
            return true;
        }
        java.util.concurrent.CompletionStage<Long> operation;
        switch (action) {
            case "give" -> operation = wallet.depositPremium(target.getUniqueId(), amount);
            case "take" -> operation = wallet.withdrawPremium(target.getUniqueId(), amount);
            case "set" -> operation = wallet.setPremiumBalance(target.getUniqueId(), amount);
            default -> { sender.sendMessage("§e/nexcoin <give|take|set> <игрок> <количество>"); return true; }
        }
        operation.whenComplete((updated, error) -> plugin.runMain(() -> {
            if (error != null) {
                sender.sendMessage("§cОперация не выполнена: проверь баланс или лимит.");
                plugin.getLogger().warning("NEXCoins operation failed: " + error.getMessage());
                return;
            }
            balanceCache.put(target.getUniqueId(), updated);
            sender.sendMessage("§aБаланс NEXCoins игрока §f" + target.getName() + "§a: §b" + updated);
            if (target.isOnline()) target.sendMessage("§8[§b✦ §lNEXORA§8] §7Твой баланс NEXCoins: §b§l" + updated);
        }));
        return true;
    }

    private boolean isManager(CommandSender sender) {
        if (sender.isOp()) return true;
        if (sender instanceof Player player) return plugin.hasCentralPermission(player.getUniqueId(), "nexora.donate.manage");
        return sender.hasPermission("nexora.donate.manage");
    }
}
