package ru.nexora.utilityitems;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.block.BlockGrowEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.item.Item;
import cn.nukkit.inventory.BaseInventory;
import cn.nukkit.inventory.InventoryType;
import cn.nukkit.event.inventory.InventoryClickEvent;
import cn.nukkit.event.inventory.InventoryTransactionEvent;
import cn.nukkit.inventory.transaction.action.InventoryAction;
import cn.nukkit.inventory.transaction.action.SlotChangeAction;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.inventory.BaseInventory;
import cn.nukkit.level.GlobalBlockPalette;
import cn.nukkit.level.Level;
import cn.nukkit.math.Vector3;
import cn.nukkit.nbt.NBTIO;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.network.protocol.BlockEntityDataPacket;
import cn.nukkit.network.protocol.ContainerOpenPacket;
import cn.nukkit.network.protocol.ContainerClosePacket;
import cn.nukkit.network.protocol.InventoryTransactionPacket;
import cn.nukkit.network.protocol.UpdateBlockPacket;
import cn.nukkit.network.protocol.types.NetworkInventoryAction;
import cn.nukkit.network.protocol.types.inventory.ContainerType;
import cn.nukkit.event.server.DataPacketReceiveEvent;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;


import java.util.Locale;

public final class NEXORAUtilityItems extends PluginBase implements Listener {
    private final Map<UUID, FarmSession> sessions = new HashMap<>();
    private final Map<UUID, Long> wateringCanCooldowns = new HashMap<>();
    private static final String PREFIX = "§6✦ NEXORA §8» ";
    private static final String HOE = "§aМотыга земледельца";
    private static final String CAN = "§bВолшебная лейка";
    private static final String SICKLE = "§6Серп жатвы";

    @Override public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("NEXORA_UtilityItems включён.");
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("farmitems") && !command.getName().equalsIgnoreCase("farm")) return false;
        if (!(sender instanceof Player player)) {
            sender.sendMessage(PREFIX + "§cКоманда доступна только в игре.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("menu")) {
            openMenu(player);
            return true;
        }
        if (args[0].equalsIgnoreCase("give")) {
            if (!sender.isOp() && !sender.hasPermission("nexora.utilityitems.admin")) {
                sender.sendMessage(PREFIX + "§cВыдавать предметы может только администрация.");
                return true;
            }
            if (args.length != 3) {
                sender.sendMessage(PREFIX + "§f/farmitems give <игрок> <hoe|can|sickle>");
                return true;
            }
            Player target = getServer().getPlayer(args[1]);
            if (target == null) { sender.sendMessage(PREFIX + "§cИгрок не найден."); return true; }
            Item item = createItem(args[2]);
            if (item == null) { sender.sendMessage(PREFIX + "§cНеизвестный предмет."); return true; }
            giveOrDrop(target, item, "admin grant");
            sender.sendMessage(PREFIX + "§aВыдано игроку §f" + target.getName() + "§a: " + item.getCustomName());
            target.sendMessage(PREFIX + "§aТебе выдан предмет: " + item.getCustomName());
            return true;
        }
        sender.sendMessage(PREFIX + "§f/farmitems §7— меню предметов; §f/farmitems give <игрок> <тип>");
        return true;
    }

    private void openMenu(Player player) {
        FarmSession session = sessions.computeIfAbsent(player.getUniqueId(), id -> new FarmSession());
        int token = ++session.token;
        if (session.menu != null) {
            int oldId = player.getWindowId(session.menu);
            if (oldId >= 0) {
                ContainerClosePacket close = new ContainerClosePacket();
                close.windowId = oldId;
                close.type = ContainerType.CONTAINER;
                close.wasServerInitiated = true;
                player.dataPacket(close);
            }
            player.removeWindow(session.menu);
            session.menu = null;
        }
        try {
            showFakeChest(player, session, "§l§6NEXORA §8| §aPvE предметы");
        } catch (IOException | RuntimeException error) {
            getLogger().error("Не удалось подготовить окно фермерских предметов", error);
            player.sendMessage(PREFIX + "§cНе удалось открыть меню. Подробности в консоли.");
            return;
        }
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (!player.isOnline() || session.token != token) return;
            FarmMenu menu = new FarmMenu(session);
            String[] types = {"hoe", "can", "sickle"};
            String[] descriptions = {
                "§7Вспахивает 3×3 только внутри твоего привата",
                "§7Ускоряет рост культур вокруг",
                "§7Собирает зрелую пшеницу, морковь, картофель и свёклу"
            };
            for (int i = 0; i < types.length; i++) {
                Item icon = createItem(types[i]);
                icon.setLore(descriptions[i], "§aНажми, чтобы получить предмет");
                menu.setItem(i + 10, icon);
            }
            menu.setItem(22, named(399, 0, "§6§lПРЕДМЕТЫ ДЛЯ ФЕРМЫ", "§7Выбери предмет ниже"));
            menu.setItem(40, named(166, 0, "§cЗакрыть", "§7Закрыть это меню"));
            session.menu = menu;
            if (player.addWindow(menu) == -1) {
                session.menu = null;
                restoreFakeChest(player, session);
                player.sendMessage(PREFIX + "§cНе удалось открыть меню. Попробуй ещё раз.");
            }
        }, 12);
    }

    private final class FarmSession {
        int token;
        int x, y, z;
        Level level;
        boolean placed;
        FarmMenu menu;
    }

    private final class FarmMenu extends BaseInventory {
        private final FarmSession session;
        FarmMenu(FarmSession session) { super(null, InventoryType.DOUBLE_CHEST); this.session = session; }
        @Override public String getTitle() { return "§l§6NEXORA §8| §aPvE предметы"; }
        @Override public void onOpen(Player player) {
            super.onOpen(player);
            ContainerOpenPacket packet = new ContainerOpenPacket();
            packet.windowId = player.getWindowId(this);
            packet.type = getType().getNetworkType();
            packet.x = session.x; packet.y = session.y; packet.z = session.z;
            player.dataPacket(packet);
            sendContents(player);
        }
        @Override public void onClose(Player player) {
            super.onClose(player);
            if (session.menu == this) session.menu = null;
            int token = ++session.token;
            getServer().getScheduler().scheduleDelayedTask(NEXORAUtilityItems.this, () -> {
                if (session.token == token && session.menu == null) restoreFakeChest(player, session);
            }, 3);
        }
    }

    private void showFakeChest(Player player, FarmSession session, String title) throws IOException {
        if (!session.placed) {
            Level level = player.getLevel();
            int x = player.getPosition().getFloorX();
            int y = Math.min(level.getDimensionData().getMaxHeight() - 1, player.getPosition().getFloorY() + 2);
            int z = player.getPosition().getFloorZ();
            session.level = level; session.x = x; session.y = y; session.z = z;
        }
        for (int half = 0; half < 2; half++) {
            UpdateBlockPacket block = new UpdateBlockPacket();
            block.blockRuntimeId = GlobalBlockPalette.getOrCreateRuntimeId(player.protocol, cn.nukkit.block.BlockID.CHEST, 0);
            block.flags = UpdateBlockPacket.FLAG_ALL_PRIORITY;
            block.x = session.x + half; block.y = session.y; block.z = session.z;
            player.dataPacket(block);
            BlockEntityDataPacket data = new BlockEntityDataPacket();
            data.x = session.x + half; data.y = session.y; data.z = session.z;
            data.namedTag = NBTIO.write(new CompoundTag().putString("id", "Chest")
                    .putInt("x", session.x + half).putInt("y", session.y).putInt("z", session.z)
                    .putString("CustomName", title).putInt("pairx", session.x + (half == 0 ? 1 : 0))
                    .putInt("pairz", session.z).putBoolean("pairlead", half == 0), ByteOrder.LITTLE_ENDIAN, true);
            player.dataPacket(data);
        }
        session.placed = true;
    }

    private void restoreFakeChest(Player player, FarmSession session) {
        if (!session.placed || !player.isOnline()) return;
        session.placed = false;
        Level level = session.level != null ? session.level : player.getLevel();
        for (int half = 0; half < 2; half++) {
            UpdateBlockPacket block = new UpdateBlockPacket();
            block.blockRuntimeId = GlobalBlockPalette.getOrCreateRuntimeId(player.protocol,
                    level.getBlock(new Vector3(session.x + half, session.y, session.z)).getFullId());
            block.flags = UpdateBlockPacket.FLAG_ALL_PRIORITY;
            block.x = session.x + half; block.y = session.y; block.z = session.z;
            player.dataPacket(block);
        }
    }

    @EventHandler public void onMenuPacket(DataPacketReceiveEvent event) {
        if (!(event.getPacket() instanceof InventoryTransactionPacket packet)
                || (packet.transactionType != InventoryTransactionPacket.TYPE_NORMAL
                && packet.transactionType != InventoryTransactionPacket.TYPE_MISMATCH)) return;
        Player player = event.getPlayer();
        FarmSession session = sessions.get(player.getUniqueId());
        FarmMenu menu = session == null ? null : session.menu;
        if (menu == null) return;
        int windowId = player.getWindowId(menu);
        for (NetworkInventoryAction action : packet.actions) {
            if (action == null || action.sourceType != NetworkInventoryAction.SOURCE_CONTAINER
                    || action.windowId != windowId || action.inventorySlot < 0 || action.inventorySlot >= 54) continue;
            event.setCancelled();
            handleMenuSlot(player, menu, action.inventorySlot);
            return;
        }
    }

    @EventHandler public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getInventory() instanceof FarmMenu menu)) return;
        event.setCancelled();
        handleMenuSlot(event.getPlayer(), menu, event.getSlot());
    }

    @EventHandler public void onMenuTransaction(InventoryTransactionEvent event) {
        for (InventoryAction action : event.getTransaction().getActionList()) {
            if (action instanceof SlotChangeAction change && change.getInventory() instanceof FarmMenu menu) {
                event.setCancelled();
                Player player = event.getTransaction().getSource();
                if (player != null) handleMenuSlot(player, menu, change.getSlot());
                return;
            }
        }
    }

    private void handleMenuSlot(Player player, FarmMenu menu, int slot) {
        FarmSession session = sessions.get(player.getUniqueId());
        if (session == null || session.menu != menu || player.getWindowId(menu) < 0) return;
        if (slot >= 10 && slot <= 12) {
            String[] types = {"hoe", "can", "sickle"};
            Item item = createItem(types[slot - 10]);
            if (player.getInventory().canAddItem(item)) {
                giveOrDrop(player, item, "menu grant");
                player.sendMessage(PREFIX + "§aПолучен предмет: " + item.getCustomName());
            } else player.sendMessage(PREFIX + "§cОсвободи место в инвентаре.");
        }
        int id = player.getWindowId(menu);
        if (id >= 0) {
            ContainerClosePacket close = new ContainerClosePacket();
            close.windowId = id; close.type = ContainerType.CONTAINER; close.wasServerInitiated = true;
            player.dataPacket(close);
        }
        player.removeWindow(menu);
    }

    private void giveOrDrop(Player player, Item item, String source) {
        if (item == null || item.isNull()) return;
        Item[] leftovers = player.getInventory().addItem(item);
        if (leftovers == null) return;
        for (Item leftover : leftovers) {
            if (leftover == null || leftover.isNull()) continue;
            player.getLevel().dropItem(player, leftover, null, true, 40);
            getLogger().warning("Не удалось поместить предмет (" + source + ") в инвентарь "
                    + player.getName() + "; остаток выброшен рядом с игроком.");
        }
    }

    private Item createItem(String type) {
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "hoe" -> named(293, 0, HOE, "§7Обрабатывает землю в области 3×3");
            case "can" -> named(351, 15, CAN, "§7Ускоряет рост культур в области 3×3");
            case "sickle" -> named(292, 0, SICKLE, "§7Собирает пшеницу, морковь, картофель и свёклу");
            default -> null;
        };
    }

    private Item named(int id, int meta, String name, String lore) {
        Item item = Item.get(id, meta, 1);
        item.setCustomName(name);
        item.setLore(lore, "§8NEXORA • Farming");
        return item;
    }

    private boolean is(Item item, String name) {
        return item != null && item.getCustomName() != null && item.getCustomName().equals(name);
    }

    @EventHandler public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        Item held = event.getItem();
        Block clicked = event.getBlock();
        if (clicked == null || held == null) return;

        if (is(held, HOE)) {
            // Отменяем ванильное действие всегда: кастомная мотыга не должна работать вне своего региона.
            event.setCancelled();
            if (!isHoeAreaInsideOwnedRegion(player, clicked)) {
                player.sendMessage(PREFIX + "§cМотыга работает только в твоём привате. Вся область 3×3 должна находиться внутри одного твоего региона.");
                return;
            }
            int tilled = 0;
            for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++) {
                Block soil = clicked.getLevel().getBlock(clicked.getFloorX()+dx, clicked.getFloorY(), clicked.getFloorZ()+dz);
                if (soil.getId()==3 || soil.getId()==2) {
                    clicked.getLevel().setBlock(soil, Block.get(60, 0), true, true); tilled++;
                }
            }
            if (tilled > 0) player.sendMessage(PREFIX + "§aОбработано блоков: §f" + tilled);
            else player.sendMessage(PREFIX + "§eВ области 3×3 нет подходящей земли.");
        } else if (is(held, CAN)) {
            // Лейка, как и мотыга, работает только внутри собственного привата.
            event.setCancelled();
            if (!isHoeAreaInsideOwnedRegion(player, clicked)) {
                player.sendMessage(PREFIX + "§cЛейка работает только в твоём привате. Вся область 3×3 должна находиться внутри одного твоего региона.");
                return;
            }

            long now = System.currentTimeMillis();
            long cooldownUntil = wateringCanCooldowns.getOrDefault(player.getUniqueId(), 0L);
            if (now < cooldownUntil) {
                long secondsLeft = (cooldownUntil - now + 999L) / 1000L;
                player.sendMessage(PREFIX + "§eЛейка перезаряжается. Подожди §f" + secondsLeft + " §eсек.");
                return;
            }

            int grown = growArea(clicked, 1);
            if (grown > 0) {
                wateringCanCooldowns.put(player.getUniqueId(), now + 30_000L);
                player.sendMessage(PREFIX + "§bЛейка ускорила рост культур: §f" + grown + " §7• перезарядка 30 сек.");
            } else {
                player.sendMessage(PREFIX + "§eВ области 3×3 нет культур, которые можно ускорить.");
            }
        } else if (is(held, SICKLE)) {
            event.setCancelled();
            if (ownedRegionAt(player, clicked.getLevel(), clicked.getFloorX(), clicked.getFloorZ()) == null) {
                player.sendMessage(PREFIX + "§cСерп работает только на твоём приватном участке.");
                return;
            }
            if (harvestWheat(clicked, player)) {
                player.sendMessage(PREFIX + "§6Урожай собран и пересажен.");
            }
        }
    }

    /**
     * Возвращает ID региона только если координата принадлежит именно игроку.
     * Используем фактическую проверку NEXORA_Regions, не дублируя формат regions.yml.
     */
    private String ownedRegionAt(Player player, Level level, int x, int z) {
        Plugin regionsPlugin = getServer().getPluginManager().getPlugin("NEXORA_Regions");
        if (regionsPlugin == null || !regionsPlugin.isEnabled()) return null;
        try {
            Field moduleField = regionsPlugin.getClass().getDeclaredField("regions");
            moduleField.setAccessible(true);
            Object module = moduleField.get(regionsPlugin);
            if (module == null) return null;

            Method claimMethod = module.getClass().getDeclaredMethod("claimKeyAt", Level.class, int.class, int.class);
            claimMethod.setAccessible(true);
            Object claimValue = claimMethod.invoke(module, level, x, z);
            if (!(claimValue instanceof String claimId) || claimId.isEmpty()) return null;

            Method ownerMethod = module.getClass().getDeclaredMethod("ownerOf", String.class);
            ownerMethod.setAccessible(true);
            Object ownerValue = ownerMethod.invoke(module, claimId);
            return player.getUniqueId().toString().equals(ownerValue) ? claimId : null;
        } catch (ReflectiveOperationException | RuntimeException error) {
            getLogger().warning("Не удалось проверить регион для мотыги: " + error.getMessage());
            return null;
        }
    }

    /**
     * Все девять блоков области должны находиться в одном и том же привате игрока.
     * Если хотя бы один блок выходит за границу, вспашка всей области запрещается.
     */
    private boolean isHoeAreaInsideOwnedRegion(Player player, Block center) {
        Level level = center.getLevel();
        String regionId = ownedRegionAt(player, level, center.getFloorX(), center.getFloorZ());
        if (regionId == null) return false;

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                String candidate = ownedRegionAt(player, level,
                        center.getFloorX() + dx, center.getFloorZ() + dz);
                if (!regionId.equals(candidate)) return false;
            }
        }
        return true;
    }

    @EventHandler public void onNaturalGrow(BlockGrowEvent event) {
        // Vanilla crop growth is intentionally unchanged.
    }

    private int growArea(Block center, int amount) {
        int count=0;
        for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++) {
            Block crop=center.getLevel().getBlock(center.getFloorX()+dx, center.getFloorY(), center.getFloorZ()+dz);
            if(growBlock(crop, amount)) count++;
        }
        return count;
    }

    private boolean growBlock(Block block, int amount) {
        int id=block.getId(), max;
        if(id==59 || id==141 || id==142 || id==104 || id==105) max=7;
        else if(id==244 || id==115) max=3;
        else if(id==127) max=2;
        else return false;
        int age=block.getDamage();
        if(age>=max) return false;
        block.getLevel().setBlock(block, Block.get(id, Math.min(max, age+amount)), true, true);
        return true;
    }

    private boolean harvestWheat(Block crop, Player player) {
        int id = crop.getId();
        if ((id != 59 && id != 141 && id != 142 && id != 244) || crop.getDamage() < (id == 244 ? 3 : 7)) return false;
        Item[] drops = crop.getDrops(Item.get(0));
        if (drops != null && drops.length > 0) {
            for (Item leftover : player.getInventory().addItem(drops)) {
                if (leftover != null && !leftover.isNull()) {
                    crop.getLevel().dropItem(player, leftover);
                }
            }
        }
        crop.getLevel().setBlock(crop, Block.get(id, 0), true, true);
        return true;
    }

    private void consumeOne(Player player, Item held) {
        if (player.isCreative()) return;
        if (held.getCount() <= 1) player.getInventory().setItemInHand(Item.get(0));
        else { held.setCount(held.getCount()-1); player.getInventory().setItemInHand(held); }
    }
}
