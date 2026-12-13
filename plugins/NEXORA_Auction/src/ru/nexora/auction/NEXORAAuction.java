package ru.nexora.auction;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.item.Item;
import cn.nukkit.level.Position;
import cn.nukkit.nbt.NBTIO;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindowSimple;

import java.io.File;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Persistent auction integrated with NEXORA_Survival's normal coin economy. */
public final class NEXORAAuction extends PluginBase implements Listener {
    private static final String PREFIX = "§6✦ NEXORA §8» ";
    private static final long LISTING_LIFETIME = 7L * 24L * 60L * 60L * 1000L;
    private Config data;
    private Plugin survival;
    private String currency;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().error("Не удалось создать папку NEXORA_Auction.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveDefaultConfig();
        data = new Config(new File(getDataFolder(), "auction.yml"), Config.YAML);
        survival = getServer().getPluginManager().getPlugin("NEXORA_Survival");
        if (survival == null || !survival.isEnabled()) {
            getLogger().error("Для аукциона требуется включённый NEXORA_Survival.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        currency = survival.getConfig().getString("economy.currency", getConfig().getString("currency", "монет"));
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NEXORA_Auction включён. Команды: /ah, /ah sell <цена>, /ah mine, /ah cancel <id>");
    }

    @Override
    public void onDisable() {
        if (data != null) data.save();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cАукцион доступен только игроку.");
            return true;
        }
        if (args.length == 0) {
            openAuction(player);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "sell" -> sellCommand(player, args);
            case "mine" -> showMine(player);
            case "cancel" -> cancelCommand(player, args);
            default -> player.sendMessage(PREFIX + "§eКоманды: §f/ah §7— аукцион, §f/ah sell <цена> [кол-во] §7— продать предмет в руке, §f/ah mine §7— мои лоты, §f/ah cancel <id> §7— снять лот.");
        }
        return true;
    }

    private void sellCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(PREFIX + "§eИспользуй: §f/ah sell <цена> [количество]");
            return;
        }
        long price;
        try {
            price = Long.parseLong(args[1]);
        } catch (NumberFormatException exception) {
            player.sendMessage(PREFIX + "§cЦена должна быть целым числом.");
            return;
        }
        long maxPrice = Math.max(1L, getConfig().getLong("max-price", 1_000_000_000L));
        if (price <= 0L || price > maxPrice) {
            player.sendMessage(PREFIX + "§cЦена должна быть от 1 до " + maxPrice + ".");
            return;
        }
        Item hand = player.getInventory().getItemInHand();
        if (hand == null || hand.isNull() || hand.getCount() <= 0) {
            player.sendMessage(PREFIX + "§cВозьми предмет в руку, который хочешь выставить.");
            return;
        }
        int count = hand.getCount();
        if (args.length >= 3) {
            try {
                count = Integer.parseInt(args[2]);
            } catch (NumberFormatException exception) {
                player.sendMessage(PREFIX + "§cКоличество должно быть целым числом.");
                return;
            }
        }
        if (count <= 0 || count > hand.getCount()) {
            player.sendMessage(PREFIX + "§cВ руке только " + hand.getCount() + " предмет(ов).");
            return;
        }
        int maxListings = Math.max(1, getConfig().getInt("max-active-listings", 5));
        if (countListings(player.getUniqueId()) >= maxListings) {
            player.sendMessage(PREFIX + "§cУ тебя уже максимальное количество активных лотов: " + maxListings + ".");
            return;
        }
        Item lot = hand.clone();
        lot.setCount(count);
        try {
            String encoded = encodeItem(lot);
            long id = data.getLong("next-id", 1L);
            data.set("next-id", id + 1L);
            String path = "listings." + id;
            data.set(path + ".seller", player.getUniqueId().toString());
            data.set(path + ".seller-name", player.getName());
            data.set(path + ".price", price);
            data.set(path + ".item", encoded);
            data.set(path + ".created", System.currentTimeMillis());
            data.save();

            if (count == hand.getCount()) {
                player.getInventory().setItemInHand(Item.get(0, 0, 0));
            } else {
                hand.setCount(hand.getCount() - count);
                player.getInventory().setItemInHand(hand);
            }
            player.sendMessage(PREFIX + "§aЛот №" + id + " выставлен: §f" + lot.getName() + " §7×" + count
                    + " §aза §e" + price + " " + currency + "§a. Используй §f/ah§a.");
        } catch (Exception exception) {
            getLogger().error("Не удалось сохранить лот аукциона", exception);
            player.sendMessage(PREFIX + "§cНе удалось выставить предмет. Предмет остался у тебя.");
        }
    }

    private void openAuction(Player player) {
        List<Long> ids = activeListingIds();
        FormWindowSimple form = new FormWindowSimple(
                getConfig().getString("menu-title", "§l§0АУКЦИОН NEXORA"),
                "§7Выбери лот, чтобы посмотреть подробности и купить его.\n§7Твой баланс: §e" + balance(player.getUniqueId()) + " " + currency
        );
        int shown = 0;
        for (Long id : ids) {
            if (shown++ >= 20) break;
            String path = "listings." + id;
            String seller = data.getString(path + ".seller-name", "Неизвестно");
            long price = data.getLong(path + ".price", 0L);
            try {
                Item item = decodeItem(data.getString(path + ".item", ""));
                form.addButton(new ElementButton("§f" + safeName(item) + " §7×" + item.getCount()
                        + "\n§e" + price + " " + currency + " §8| §7" + seller));
            } catch (Exception exception) {
                form.addButton(new ElementButton("§cЛот №" + id + " (ошибка данных)"));
            }
        }
        if (ids.isEmpty()) form.setContent("§7Пока нет выставленных предметов.\n§eВозьми предмет в руку и используй §f/ah sell <цена>§e.");
        form.addButton(new ElementButton("§cЗакрыть"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed() || !player.isOnline()) return;
            int index = form.getResponse().getClickedButtonId();
            if (index >= 0 && index < Math.min(ids.size(), 20)) openListing(player, ids.get(index));
        }));
        player.showFormWindow(form);
    }

    private void openListing(Player buyer, long id) {
        String path = "listings." + id;
        if (!data.exists(path)) {
            buyer.sendMessage(PREFIX + "§cЭтот лот уже продан или снят.");
            openAuction(buyer);
            return;
        }
        try {
            Item item = decodeItem(data.getString(path + ".item", ""));
            UUID sellerId = UUID.fromString(data.getString(path + ".seller", ""));
            String sellerName = data.getString(path + ".seller-name", "Неизвестно");
            long price = data.getLong(path + ".price", 0L);
            if (sellerId.equals(buyer.getUniqueId())) {
                buyer.sendMessage(PREFIX + "§cНельзя купить собственный лот. Используй §f/ah cancel " + id + "§c.");
                return;
            }
            FormWindowSimple form = new FormWindowSimple("§l§0ЛОТ №" + id,
                    "§fПредмет: §e" + safeName(item) + " §7×" + item.getCount()
                            + "\n§fПродавец: §b" + sellerName
                            + "\n§fЦена: §e" + price + " " + currency
                            + "\n§fТвой баланс: §e" + balance(buyer.getUniqueId()) + " " + currency);
            form.addButton(new ElementButton("§aКУПИТЬ"));
            form.addButton(new ElementButton("§7Назад"));
            form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
                if (form.wasClosed() || !buyer.isOnline()) return;
                int choice = form.getResponse().getClickedButtonId();
                if (choice == 0) purchase(buyer, id);
                else if (choice == 1) openAuction(buyer);
            }));
            buyer.showFormWindow(form);
        } catch (Exception exception) {
            getLogger().error("Не удалось открыть лот " + id, exception);
            buyer.sendMessage(PREFIX + "§cДанные этого лота повреждены. Сообщи администрации.");
        }
    }

    private void purchase(Player buyer, long id) {
        String path = "listings." + id;
        if (!data.exists(path)) {
            buyer.sendMessage(PREFIX + "§cЛот уже недоступен.");
            openAuction(buyer);
            return;
        }
        try {
            UUID sellerId = UUID.fromString(data.getString(path + ".seller", ""));
            if (sellerId.equals(buyer.getUniqueId())) {
                buyer.sendMessage(PREFIX + "§cНельзя купить собственный лот.");
                return;
            }
            long price = data.getLong(path + ".price", 0L);
            if (price <= 0L || balance(buyer.getUniqueId()) < price) {
                buyer.sendMessage(PREFIX + "§cНедостаточно денег. Нужно: §e" + price + " " + currency + "§c.");
                return;
            }
            Item item = decodeItem(data.getString(path + ".item", ""));
            if (!withdraw(buyer.getUniqueId(), price)) {
                buyer.sendMessage(PREFIX + "§cНе удалось списать деньги. Попробуй ещё раз.");
                return;
            }
            data.remove(path);
            data.save();
            deposit(sellerId, price);
            giveOrDrop(buyer, item);
            buyer.sendMessage(PREFIX + "§aТы купил §f" + safeName(item) + " §7×" + item.getCount()
                    + " §aза §e" + price + " " + currency + "§a.");
            Player seller = getServer().getPlayer(sellerId).orElse(null);
            if (seller != null) seller.sendMessage(PREFIX + "§aТвой лот №" + id + " купили за §e" + price + " " + currency + "§a.");
        } catch (Exception exception) {
            getLogger().error("Ошибка покупки лота " + id, exception);
            buyer.sendMessage(PREFIX + "§cНе удалось завершить покупку. Обратись к администрации.");
        }
    }

    private void showMine(Player player) {
        List<Long> own = new ArrayList<>();
        for (Long id : activeListingIds()) {
            if (data.getString("listings." + id + ".seller", "").equals(player.getUniqueId().toString())) own.add(id);
        }
        if (own.isEmpty()) {
            player.sendMessage(PREFIX + "§7У тебя нет активных лотов.");
            return;
        }
        StringBuilder text = new StringBuilder("§7Твои лоты:\n");
        for (Long id : own) {
            String path = "listings." + id;
            text.append("§e#").append(id).append(" §f").append(data.getString(path + ".seller-name", player.getName()))
                    .append(" §7— §e").append(data.getLong(path + ".price", 0L)).append(" ").append(currency).append("\n");
        }
        player.sendMessage(PREFIX + text);
        player.sendMessage(PREFIX + "§7Чтобы снять лот: §f/ah cancel <id>");
    }

    private void cancelCommand(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage(PREFIX + "§eИспользуй: §f/ah cancel <id>");
            return;
        }
        long id;
        try {
            id = Long.parseLong(args[1]);
        } catch (NumberFormatException exception) {
            player.sendMessage(PREFIX + "§cID лота должен быть числом.");
            return;
        }
        String path = "listings." + id;
        if (!data.exists(path) || !data.getString(path + ".seller", "").equals(player.getUniqueId().toString())) {
            player.sendMessage(PREFIX + "§cТакого твоего активного лота нет.");
            return;
        }
        try {
            Item item = decodeItem(data.getString(path + ".item", ""));
            data.remove(path);
            data.save();
            giveOrDrop(player, item);
            player.sendMessage(PREFIX + "§aЛот №" + id + " снят. Предмет возвращён.");
        } catch (Exception exception) {
            getLogger().error("Не удалось вернуть лот " + id, exception);
            player.sendMessage(PREFIX + "§cНе удалось вернуть предмет. Обратись к администрации, лот сохранён.");
        }
    }

    private int countListings(UUID uuid) {
        int count = 0;
        for (Long id : activeListingIds()) {
            if (data.getString("listings." + id + ".seller", "").equals(uuid.toString())) count++;
        }
        return count;
    }

    private List<Long> activeListingIds() {
        List<Long> ids = new ArrayList<>();
        for (String key : data.getSection("listings").getKeys(false)) {
            try {
                long id = Long.parseLong(key);
                if (System.currentTimeMillis() - data.getLong("listings." + key + ".created", 0L) > LISTING_LIFETIME) {
                    // Expired lots are not silently deleted: seller can still cancel and recover them.
                    continue;
                }
                ids.add(id);
            } catch (NumberFormatException ignored) { }
        }
        ids.sort(Comparator.reverseOrder());
        return ids;
    }

    private long balance(UUID uuid) {
        try {
            return ((Number) survival.getClass().getMethod("getBalance", UUID.class).invoke(survival, uuid)).longValue();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().error("Не удалось прочитать баланс NEXORA_Survival", exception);
            return 0L;
        }
    }

    private boolean withdraw(UUID uuid, long amount) {
        try {
            return (Boolean) survival.getClass().getMethod("withdraw", UUID.class, long.class).invoke(survival, uuid, amount);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().error("Не удалось списать деньги через NEXORA_Survival", exception);
            return false;
        }
    }

    private void deposit(UUID uuid, long amount) {
        try {
            survival.getClass().getMethod("deposit", UUID.class, long.class).invoke(survival, uuid, amount);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            getLogger().error("Не удалось начислить деньги через NEXORA_Survival", exception);
        }
    }

    private String encodeItem(Item item) throws Exception {
        CompoundTag tag = item.getNamedTag();
        if (tag == null) tag = new CompoundTag();
        return Base64.getEncoder().encodeToString(NBTIO.write(tag, ByteOrder.LITTLE_ENDIAN, true))
                + "|" + item.getId() + "|" + item.getDamage() + "|" + item.getCount();
    }

    private Item decodeItem(String encoded) throws Exception {
        String[] parts = encoded.split("\\|", 4);
        if (parts.length != 4) throw new IllegalArgumentException("Invalid item data");
        int itemId = Integer.parseInt(parts[1]);
        int damage = Integer.parseInt(parts[2]);
        int count = Integer.parseInt(parts[3]);
        Item item = Item.get(itemId, damage, count);
        byte[] bytes = Base64.getDecoder().decode(parts[0]);
        if (bytes.length > 0) item.setNamedTag(NBTIO.read(bytes, ByteOrder.LITTLE_ENDIAN, true));
        item.setCount(count);
        return item;
    }

    private String safeName(Item item) {
        String name = item.hasCustomName() ? item.getCustomName() : item.getName();
        return name == null || name.isBlank() ? "Предмет" : name.replace("§", "");
    }

    private void giveOrDrop(Player player, Item item) {
        Item[] leftovers = player.getInventory().addItem(item);
        for (Item leftover : leftovers) {
            if (leftover != null && !leftover.isNull()) player.getLevel().dropItem(player, leftover);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Keep auction listings persistent; no temporary inventory items are stored on quit.
        // Expired lots remain recoverable with /ah cancel <id>.
    }
}
