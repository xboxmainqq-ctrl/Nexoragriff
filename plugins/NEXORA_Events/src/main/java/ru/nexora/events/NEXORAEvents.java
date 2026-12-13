package ru.nexora.events;

import cn.nukkit.Player;
import cn.nukkit.block.Block;
import cn.nukkit.blockentity.BlockEntity;
import cn.nukkit.blockentity.BlockEntityChest;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.block.BlockBreakEvent;
import cn.nukkit.event.entity.EntityDeathEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.item.Item;
import cn.nukkit.level.Level;
import cn.nukkit.level.Position;
import cn.nukkit.math.Vector3;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.nbt.tag.ListTag;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.BossBarColor;
import cn.nukkit.utils.DummyBossBar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class NEXORAEvents extends PluginBase implements Listener {
    private static final String PREFIX = "§6✦ NEXORA §8» §r";
    private static final int CHEST_ID = 54;
    private static final int MAGMA_ID = 213;
    private static final int OBSIDIAN_ID = 49;
    private static final int NETHERRACK_ID = 87;
    private static final int REDSTONE_BLOCK_ID = 152;

    private final Random random = new Random();
    private final Set<String> protectedBlocks = new HashSet<>();
    private final Map<String, Block> originalBlocks = new HashMap<>();
    private final Map<UUID, DummyBossBar> bossBars = new HashMap<>();
    private final List<Entity> meteorGuards = new ArrayList<>();

    private Level eventLevel;
    private int eventX;
    private int eventY;
    private int eventZ;
    private int chestY;
    private int openDelay;
    private int remainingToOpen;
    private int activeRemaining;
    private int activeDuration;
    private int autoStartIn;
    private int arrivalEffectsRemaining;
    private boolean eventActive;
    private boolean opened;
    private boolean rewardClaimed;
    private boolean bossDefeated;
    private Entity meteorBoss;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        openDelay = Math.max(1, getConfig().getInt("meteor.open-delay-seconds", 150));
        autoStartIn = Math.max(1, getConfig().getInt("auto-start.interval-minutes", 60)) * 60;
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().scheduleRepeatingTask(this, this::tick, 20);
        getLogger().info("NEXORA Events включён: метеорит появляется структурой и открывается по таймеру.");
    }

    @Override
    public void onDisable() {
        hideAllBossBars();
        removeMeteorGuards();
        eventActive = false;
        restoreMeteorStructure();
        protectedBlocks.clear();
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
        if (!command.getName().equalsIgnoreCase("meteor")) return false;
        if (!hasUnifiedPermission(sender, "nexora.events.admin")) {
            sender.sendMessage(PREFIX + "§cНедостаточно прав.");
            return true;
        }
        String action = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case "start" -> {
                if (eventActive) {
                    sender.sendMessage(PREFIX + "§eМетеоритное событие уже идёт.");
                } else if (spawnRandomStructure()) {
                    sender.sendMessage(PREFIX + "§aМетеорит создан. До открытия: " + formatTime(remainingToOpen));
                } else {
                    sender.sendMessage(PREFIX + "§cНе удалось найти подходящее место для метеорита.");
                }
            }
            case "stop" -> {
                if (!eventActive) {
                    sender.sendMessage(PREFIX + "§eСейчас нет активного метеоритного события.");
                } else {
                    eventActive = false;
                    hideAllBossBars();
                    removeMeteorGuards();
                    meteorBoss = null;
                    bossDefeated = false;
                    restoreMeteorStructure();
                    protectedBlocks.clear();
                    autoStartIn = Math.max(1, getConfig().getInt("auto-start.interval-minutes", 60)) * 60;
                    getServer().broadcastMessage(PREFIX + "§cМетеоритное событие остановлено администрацией.");
                }
            }
            case "status" -> {
                if (!eventActive) sender.sendMessage(PREFIX + "§7Событие не активно.");
                else if (!opened) sender.sendMessage(PREFIX + "§eМетеорит откроется через §6" + formatTime(remainingToOpen) + "§e.");
                else sender.sendMessage(PREFIX + "§aМетеорит открыт, исчезнет через §6" + formatTime(activeRemaining)
                        + "§e. Координаты: §f" + eventX + " " + chestY + " " + eventZ);
            }
            default -> sender.sendMessage(PREFIX + "§eИспользование: /meteor <start|stop|status>");
        }
        return true;
    }

    private void tick() {
        if (eventActive && arrivalEffectsRemaining > 0) {
            playMeteorArrivalEffects();
            arrivalEffectsRemaining--;
        }

        if (!eventActive) {
            if (getConfig().getBoolean("auto-start.enabled", true)) {
                autoStartIn--;
                if (autoStartIn <= 0) {
                    autoStartIn = Math.max(1, getConfig().getInt("auto-start.interval-minutes", 60)) * 60;
                    spawnRandomStructure();
                }
            }
            return;
        }

        if (!opened) {
            remainingToOpen--;
            updateBossBars();
            if (remainingToOpen <= 0) unlockMeteor();
            return;
        }

        activeRemaining--;
        updateBossBars();
        if (activeRemaining <= 0) finishEvent();
    }

    private boolean spawnRandomStructure() {
        Level level = resolveLevel();
        if (level == null) {
            getLogger().warning("Метеорит не создан: мир из meteor.world не загружен и основной мир недоступен.");
            return false;
        }

        Vector3 spawn = level.getSpawnLocation();
        int radius = Math.max(100, Math.min(10000, getConfig().getInt("meteor.search-radius", 1200)));
        int minDistance = Math.max(0, Math.min(radius, getConfig().getInt("meteor.minimum-distance-from-spawn", 250)));
        int originX = spawn.getFloorX();
        int originZ = spawn.getFloorZ();
        int selectedX = 0;
        int selectedZ = 0;
        int selectedY = Integer.MIN_VALUE;

        // Сначала пробуем случайные точки в заданном радиусе.
        for (int attempt = 0; attempt < 160; attempt++) {
            int dx = random.nextInt(radius * 2 + 1) - radius;
            int dz = random.nextInt(radius * 2 + 1) - radius;
            if ((long) dx * dx + (long) dz * dz < (long) minDistance * minDistance) continue;

            int x = originX + dx;
            int z = originZ + dz;
            int groundY = findSafeGround(level, x, z);
            if (groundY != Integer.MIN_VALUE) {
                selectedX = x;
                selectedZ = z;
                selectedY = groundY;
                break;
            }
        }

        // Если случайные координаты не подошли, тщательно сканируем область
        // вокруг спавна. Это не зависит от того, попала ли случайная точка в лес/воду.
        if (selectedY == Integer.MIN_VALUE) {
            for (int radiusAround = 16; radiusAround <= 192 && selectedY == Integer.MIN_VALUE; radiusAround += 16) {
                for (int dx = -radiusAround; dx <= radiusAround && selectedY == Integer.MIN_VALUE; dx += 8) {
                    for (int dz = -radiusAround; dz <= radiusAround; dz += 8) {
                        if (Math.abs(dx) != radiusAround && Math.abs(dz) != radiusAround) continue;
                        int x = originX + dx;
                        int z = originZ + dz;
                        int groundY = findSafeGround(level, x, z);
                        if (groundY == Integer.MIN_VALUE) continue;
                        selectedX = x;
                        selectedZ = z;
                        selectedY = groundY;
                        break;
                    }
                }
            }
        }

        // Последний гарантированный вариант — рядом с точкой спавна.
        // Минимальная дистанция из конфига здесь намеренно не применяется:
        // важнее создать событие, чем отменить его из-за ограничений поиска.
        if (selectedY == Integer.MIN_VALUE) {
            for (int radiusAround = 0; radiusAround <= 64 && selectedY == Integer.MIN_VALUE; radiusAround += 4) {
                for (int dx = -radiusAround; dx <= radiusAround && selectedY == Integer.MIN_VALUE; dx += 4) {
                    for (int dz = -radiusAround; dz <= radiusAround; dz += 4) {
                        int x = originX + dx;
                        int z = originZ + dz;
                        int groundY = findSafeGround(level, x, z);
                        if (groundY == Integer.MIN_VALUE) continue;
                        selectedX = x;
                        selectedZ = z;
                        selectedY = groundY;
                        break;
                    }
                }
            }
        }

        if (selectedY == Integer.MIN_VALUE) {
            // Безусловный резерв: точка рядом со спавном. Не отменяем ивент,
            // если сторонний генератор/провайдер не отдаёт корректную карту высот.
            selectedX = originX + 8;
            selectedZ = originZ + 8;
            try {
                level.loadChunk(selectedX >> 4, selectedZ >> 4, true);
            } catch (RuntimeException ignored) {
                // Продолжаем: координаты структуры всё равно резервные и фиксированные.
            }
            int fallbackY;
            try {
                fallbackY = level.getHighestBlockAt(selectedX, selectedZ);
            } catch (RuntimeException ignored) {
                fallbackY = 0;
            }
            if (fallbackY <= 0) fallbackY = spawn.getFloorY() - 1;
            if (fallbackY <= 0) fallbackY = 63;
            selectedY = fallbackY;
            getLogger().warning("Для метеорита использована резервная точка: "
                    + selectedX + " " + (selectedY + 1) + " " + selectedZ);
        }

        eventLevel = level;
        eventX = selectedX;
        eventY = selectedY + 1;
        eventZ = selectedZ;
        chestY = eventY + 1;
        openDelay = Math.max(1, getConfig().getInt("meteor.open-delay-seconds", 150));
        remainingToOpen = openDelay;
        activeRemaining = 0;
        activeDuration = Math.max(1, getConfig().getInt("meteor.duration-after-open-seconds", 120));
        arrivalEffectsRemaining = 10;
        opened = false;
        rewardClaimed = false;
        bossDefeated = false;
        meteorBoss = null;
        eventActive = true;
        protectedBlocks.clear();
        removeMeteorGuards();

        buildStructure();
        createLootChest();
        showBossBars();

        getServer().broadcastMessage("§6§l✦ МЕТЕОРИТНЫЙ УДАР ✦");
        getServer().broadcastMessage(PREFIX + "§eВ мире §f" + level.getName() + " §eобнаружен раскалённый метеорит!");
        getServer().broadcastMessage(PREFIX + "§eКоординаты: §f" + eventX + " " + chestY + " " + eventZ);
        getServer().broadcastMessage(PREFIX + "§eТайник откроется через §6" + formatTime(remainingToOpen) + "§e. Следите за небом!");
        playMeteorArrivalEffects();
        return true;
    }


    /**
     * Короткая серия визуальных и звуковых эффектов при появлении метеорита.
     * Reflection сохраняет совместимость с различиями particle/sound API Nukkit-MOT.
     */
    private void playMeteorArrivalEffects() {
        if (eventLevel == null) return;
        for (int i = 0; i < 16; i++) {
            double angle = (Math.PI * 2.0 * i) / 16.0;
            double x = eventX + 0.5 + Math.cos(angle) * (2.0 + random.nextDouble() * 2.0);
            double z = eventZ + 0.5 + Math.sin(angle) * (2.0 + random.nextDouble() * 2.0);
            emitParticle("cn.nukkit.level.particle.FlameParticle", new Vector3(x, eventY + 1.0 + random.nextDouble() * 2.0, z));
            if ((i & 1) == 0) emitParticle("cn.nukkit.level.particle.LavaParticle", new Vector3(x, eventY + 0.5, z));
        }
        emitParticle("cn.nukkit.level.particle.HugeExplodeSeedParticle", new Vector3(eventX + 0.5, eventY + 1.0, eventZ + 0.5));
        if (arrivalEffectsRemaining == 10 || arrivalEffectsRemaining == 0) playArrivalSound();
    }

    private void emitParticle(String className, Vector3 position) {
        try {
            Class<?> particleType = Class.forName(className);
            Object particle = particleType.getConstructor(Vector3.class).newInstance(position);
            for (java.lang.reflect.Method method : eventLevel.getClass().getMethods()) {
                if (!method.getName().equals("addParticle") || method.getParameterCount() != 1) continue;
                if (!method.getParameterTypes()[0].isAssignableFrom(particleType)) continue;
                method.invoke(eventLevel, particle);
                return;
            }
        } catch (ReflectiveOperationException | LinkageError ignored) {
            // Частица может отсутствовать в конкретной сборке Nukkit.
        }
    }

    private void playArrivalSound() {
        for (Player player : getServer().getOnlinePlayers().values()) {
            try {
                for (java.lang.reflect.Method method : player.getClass().getMethods()) {
                    if (!(method.getName().equals("playSound") || method.getName().equals("sendSound"))) continue;
                    if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != String.class) continue;
                    method.invoke(player, "random.explode");
                    break;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Звук необязателен: визуальные эффекты и оповещение продолжат работать.
            }
        }
    }

    private int findSafeGround(Level level, int x, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        try {
            // Создаём/загружаем чанк до проверки высоты поверхности.
            if (!level.loadChunk(chunkX, chunkZ, true)) return Integer.MIN_VALUE;

            int minY = level.getMinBlockY();
            int maxY = level.getMaxBlockY();
            int minSurfaceY = Math.max(minY + 2, getConfig().getInt("meteor.minimum-surface-y", 60));

            // Ищем именно верхнюю поверхность колонки, начиная с верхней границы мира.
            // Нельзя останавливаться на потолке пещеры: проверяем, что выше найденной
            // площадки до верхней границы мира нет твёрдых блоков.
            for (int y = maxY - 3; y >= minSurfaceY; y--) {
                Block ground = level.getBlock(new Vector3(x, y, z));
                int id = ground.getId();
                if (!ground.isSolid() || id == 8 || id == 9 || id == 10 || id == 11) continue;

                boolean clearColumn = true;
                for (int above = y + 1; above < maxY; above++) {
                    int aboveId = level.getBlock(new Vector3(x, above, z)).getId();
                    if (aboveId != 0) {
                        clearColumn = false;
                        break;
                    }
                }
                if (!clearColumn) continue;

                if (level.getBlock(new Vector3(x, y + 1, z)).getId() != 0) continue;
                if (level.getBlock(new Vector3(x, y + 2, z)).getId() != 0) continue;
                return y;
            }
        } catch (RuntimeException exception) {
            getLogger().warning("Ошибка поиска поверхности для метеорита в чанке " + chunkX + ", " + chunkZ + ": " + exception.getMessage());
        }
        return Integer.MIN_VALUE;
    }

    private Level resolveLevel() {
        // Строго закрепляем событие за миром nex. Другие миры не используются даже как fallback.
        final String worldName = "nex";
        Level configured = getServer().getLevelByName(worldName);
        if (configured == null) {
            try {
                getServer().loadLevel(worldName);
            } catch (RuntimeException exception) {
                getLogger().warning("Не удалось загрузить обязательный мир 'nex': " + exception.getMessage());
            }
            configured = getServer().getLevelByName(worldName);
        }
        if (configured == null) {
            getLogger().warning("Мир 'nex' не найден или не загружен. Метеорит ждёт доступности мира nex и не появится в другом мире.");
            return null;
        }
        return configured;
    }

    private void buildStructure() {
        // Широкая площадка-кратер 15x15 с кольцом из обсидиана и раскалённым ядром.
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                int distanceSquared = dx * dx + dz * dz;
                if (distanceSquared > 49) continue;
                int id;
                if (distanceSquared >= 36) id = OBSIDIAN_ID;
                else if (distanceSquared <= 5) id = MAGMA_ID;
                else if ((distanceSquared + Math.abs(dx * dz)) % 4 == 0) id = REDSTONE_BLOCK_ID;
                else id = NETHERRACK_ID;
                placeProtected(eventX + dx, eventY, eventZ + dz, id);
            }
        }

        // Неровные обломки метеорита вокруг центра, высотой до четырёх блоков.
        int[][] shards = {
            {5, 1, 1}, {-5, 1, -1}, {1, 1, 5}, {-1, 1, -5},
            {4, 2, 3}, {-4, 2, -3}, {3, 3, -4}, {-3, 3, 4},
            {6, 0, -2}, {-6, 0, 2}, {2, 0, 6}, {-2, 0, -6},
            {5, 1, -4}, {-5, 1, 4}, {0, 2, 6}, {0, 2, -6}
        };
        for (int[] shard : shards) {
            int id = shard[1] >= 2 ? OBSIDIAN_ID : (shard[1] == 1 ? MAGMA_ID : REDSTONE_BLOCK_ID);
            placeProtected(eventX + shard[0], eventY + shard[1], eventZ + shard[2], id);
        }

        // Несколько высоких выступов делают силуэт метеорита заметным издалека.
        int[][] pillars = {{-5, -4}, {5, -4}, {-5, 4}, {5, 4}};
        for (int[] pillar : pillars) {
            for (int h = 1; h <= 3; h++) {
                placeProtected(eventX + pillar[0], eventY + h, eventZ + pillar[1],
                        h == 3 ? MAGMA_ID : OBSIDIAN_ID);
            }
        }
        // Две соседние половины с pair NBT образуют настоящий двойной сундук на 54 слота.
        placeProtected(eventX, chestY, eventZ, CHEST_ID);
        placeProtected(eventX + 1, chestY, eventZ, CHEST_ID);
    }

    private void placeProtected(int x, int y, int z, int blockId) {
        String blockKey = key(x, y, z);
        if (!originalBlocks.containsKey(blockKey)) {
            originalBlocks.put(blockKey, eventLevel.getBlock(new Vector3(x, y, z)).clone());
        }
        eventLevel.setBlock(new Vector3(x, y, z), Block.get(blockId), true, true);
        protectedBlocks.add(key(x, y, z));
    }

    private void createLootChest() {
        BlockEntityChest first = createChestHalf(eventX, chestY, eventZ, eventX + 1, true);
        BlockEntityChest second = createChestHalf(eventX + 1, chestY, eventZ, eventX, false);
        if (first == null || second == null) {
            getLogger().warning("Не удалось создать обе половины двойного сундука метеорита.");
            return;
        }

        first.setName("§6✦ МЕТЕОРИТНЫЙ ТАЙНИК ✦");
        second.setName("§6✦ МЕТЕОРИТНЫЙ ТАЙНИК ✦");

        // Явно связываем блок-сущности. Иначе клиент может показать двойной сундук,
        // но серверная инвентаризация останется двумя независимыми половинами.
        first.createPair(second);
        cn.nukkit.inventory.BaseInventory inventory = first.getInventory();
        inventory.clearAll();
        if (inventory.getSize() < 54) {
            getLogger().warning("Двойной сундук не объединился в инвентарь на 54 слота (size=" + inventory.getSize() + ").");
            return;
        }

        // 54 ячейки: еда, строительные блоки, руды, оружие, броня и полезные ресурсы.
        // Заполняем обе половины отдельно, по 27 предметов в каждую.
        int[][] pool = {
            {260, 8}, {297, 12}, {320, 10}, {364, 12}, {366, 10}, { cookedFishItemId(), 10},
            {322, 3}, { goldenCarrotItemId(), 8}, {391, 12}, {392, 12}, {393, 10},
            {1, 32}, {4, 48}, {5, 32}, {20, 24}, {45, 24}, {49, 16}, { obsidianShardItemId(), 24},
            {42, 8}, {41, 8}, {57, 4}, {133, 8}, {152, 16}, {264, 12}, {266, 16}, {265, 16},
            {267, 1}, {276, 1}, {272, 1}, {258, 1}, {279, 1}, {261, 1}, {262, 32},
            {306, 1}, {307, 1}, {308, 1}, {309, 1}, { ironIngotItemId(), 16},
            {388, 12}, {331, 32}, {348, 16}, {377, 8}, {370, 2}, {368, 4}, {384, 16},
            {46, 8}, { TNTItemId(), 4}, {54, 4}, {58, 1}, { craftingTableItemId(), 4},
            {173, 8}, { glowstoneBlockItemId(), 8}, { blockOfQuartzItemId(), 12}, { seaLanternItemId(), 6}
        };

        for (int slot = 0; slot < 54; slot++) {
            int[] entry = pool[random.nextInt(pool.length)];
            int count = 1 + random.nextInt(Math.max(1, Math.min(entry[1], 16)));
            Item item = Item.get(entry[0], 0, count);
            inventory.setItem(slot, item);
        }

        // Ровно один случайный артефакт из каталога NEXORA_Artifacts.
        Item randomArtifactItem = createRandomArtifactsItem();
        if (randomArtifactItem != null) {
            int slot = random.nextInt(54);
            inventory.setItem(slot, randomArtifactItem);
            getLogger().info("В метеоритный сундук добавлен случайный артефакт из NEXORA_Artifacts.");
        } else {
            getLogger().warning("NEXORA_Artifacts не найден или каталог недоступен: артефакт в сундук не добавлен.");
        }

        first.spawnToAll();
        second.spawnToAll();
    }

    private BlockEntityChest createChestHalf(int x, int y, int z, int pairX, boolean pairLead) {
        Vector3 position = new Vector3(x, y, z);
        BlockEntity existing = eventLevel.getBlockEntity(position);
        if (existing instanceof BlockEntityChest chest) {
            return chest;
        }

        CompoundTag nbt = new CompoundTag("")
                .putList(new ListTag<>("Items"))
                .putString("id", BlockEntity.CHEST)
                .putInt("x", x).putInt("y", y).putInt("z", z)
                .putInt("pairx", pairX).putInt("pairz", z)
                .putBoolean("pairlead", pairLead);
        BlockEntity created = BlockEntity.createBlockEntity(
                BlockEntity.CHEST,
                eventLevel.getChunk(x >> 4, z >> 4),
                nbt
        );
        return created instanceof BlockEntityChest chest ? chest : null;
    }

    /**
     * Берёт один случайный предмет из каталога NEXORA_Artifacts.
     * Каталог и фабрика предмета закрыты внутри плагина, поэтому используем reflection.
     */
    @SuppressWarnings("unchecked")
    private Item createRandomArtifactsItem() {
        try {
            cn.nukkit.plugin.Plugin artifacts = getServer().getPluginManager().getPlugin("NEXORA_Artifacts");
            if (artifacts == null || !artifacts.isEnabled()) return null;

            ClassLoader loader = artifacts.getClass().getClassLoader();
            Class<?> catalog = Class.forName("ru.nexora.artifacts.Catalog", true, loader);
            java.lang.reflect.Method allMethod = catalog.getDeclaredMethod("all");
            allMethod.setAccessible(true);
            List<Object> goods = (List<Object>) allMethod.invoke(null);
            if (goods == null || goods.isEmpty()) return null;

            Object definition = goods.get(random.nextInt(goods.size()));
            java.lang.reflect.Method makeMethod = artifacts.getClass()
                    .getDeclaredMethod("make", definition.getClass(), int.class);
            makeMethod.setAccessible(true);
            Object produced = makeMethod.invoke(artifacts, definition, 1);
            if (!(produced instanceof Item item) || item.isNull()) return null;
            return item.clone();
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            getLogger().warning("Не удалось получить случайный артефакт из NEXORA_Artifacts: " + error.getMessage());
            return null;
        }
    }

    private int cookedFishItemId() { return  cookedFishItemIdValue(); }
    private int cookedFishItemIdValue() { return 350; }
    private int goldenCarrotItemId() { return  goldenCarrotItemIdValue(); }
    private int goldenCarrotItemIdValue() { return 396; }
    private int ironIngotItemId() { return 265; }
    private int TNTItemId() { return 46; }
    private int craftingTableItemId() { return 58; }
    private int glowstoneBlockItemId() { return 89; }
    private int blockOfQuartzItemId() { return 155; }
    private int seaLanternItemId() { return 169; }
    private int emeraldItemId() { return 388; }
    private int obsidianShardItemId() { return 49; }
    private int redstoneDustItemId() { return 331; }
    private int glowstoneDustItemId() { return 348; }
    private int blazePowderItemId() { return 377; }
    private int ghastTearItemId() { return 370; }
    private int diamondBlockItemId() { return 57; }

    private void showBossBars() {
        for (Player player : getServer().getOnlinePlayers().values()) showBossBar(player);
    }

    private void showBossBar(Player player) {
        if (!eventActive || !player.isOnline()) return;
        DummyBossBar old = bossBars.remove(player.getUniqueId());
        if (old != null) old.destroy();
        String title = opened
                ? "§cМетеорит исчезнет через §f" + formatTime(activeRemaining)
                : "§6Метеорит откроется через §f" + formatTime(remainingToOpen);
        float initialProgress = opened
                ? 100f * activeRemaining / Math.max(1, activeDuration)
                : 100f * remainingToOpen / Math.max(1, openDelay);
        DummyBossBar bar = new DummyBossBar.Builder(player)
                .text(title)
                .length(Math.max(0f, Math.min(100f, initialProgress)))
                .color(opened ? BossBarColor.RED : BossBarColor.YELLOW)
                .build();
        bossBars.put(player.getUniqueId(), bar);
        bar.create();
    }

    private void updateBossBars() {
        float progress;
        String title;
        if (opened) {
            progress = 100f * activeRemaining / Math.max(1, activeDuration);
            title = "§cМетеорит исчезнет через §f" + formatTime(activeRemaining);
        } else {
            progress = 100f * remainingToOpen / Math.max(1, openDelay);
            title = "§6Метеорит откроется через §f" + formatTime(remainingToOpen);
        }
        progress = Math.max(0f, Math.min(100f, progress));
        for (DummyBossBar bar : bossBars.values()) {
            bar.setText(title);
            bar.setLength(progress);
        }
    }

    private void unlockMeteor() {
        opened = true;
        remainingToOpen = 0;
        activeDuration = Math.max(1, getConfig().getInt("meteor.duration-after-open-seconds", 120));
        activeRemaining = activeDuration;
        spawnMeteorGuards();
        getServer().broadcastMessage(PREFIX + "§aМетеорит открыт! §eОн исчезнет через §6"
                + formatTime(activeRemaining) + "§e. Победите босса и успейте забрать добычу!");
        // Bossbar остаётся после открытия и отсчитывает время до удаления структуры.
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (!bossBars.containsKey(player.getUniqueId())) showBossBar(player);
        }
        updateBossBars();
    }

    @EventHandler
    public void onMeteorInteract(PlayerInteractEvent event) {
        if (!eventActive || event.getBlock() == null || event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getBlock();
        int clickedX = block.getFloorX();
        if ((clickedX != eventX && clickedX != eventX + 1) || block.getFloorY() != chestY || block.getFloorZ() != eventZ) return;
        if (!opened) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(PREFIX + "§cМетеорит ещё закрыт! Откроется через §6" + formatTime(remainingToOpen) + "§c.");
            return;
        }
        if (!bossDefeated) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(PREFIX + "§cСначала победите Стража метеорита!");
            return;
        }
        if (!rewardClaimed) {
            rewardClaimed = true;
            for (String raw : getConfig().getStringList("meteor.reward-commands")) {
                if (raw == null || raw.isBlank()) continue;
                String command = raw.replace("%player%", event.getPlayer().getName());
                getServer().dispatchCommand(getServer().getConsoleSender(), command);
            }
            event.getPlayer().sendMessage(PREFIX + "§aТы первым добрался до метеоритного тайника!");
        }
    }

    @EventHandler
    public void onMeteorBossDeath(EntityDeathEvent event) {
        if (!eventActive || meteorBoss == null || event.getEntity() != meteorBoss) return;
        bossDefeated = true;
        meteorBoss = null;
        getServer().broadcastMessage(PREFIX + "§aСтраж метеорита повержен! §eТеперь сундук доступен — забирайте награду!");
    }

    @EventHandler
    public void onMeteorBreak(BlockBreakEvent event) {
        if (!eventActive) return;
        Block block = event.getBlock();
        if (protectedBlocks.contains(key(block.getFloorX(), block.getFloorY(), block.getFloorZ()))) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(PREFIX + "§cНельзя разрушать метеорит во время события.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (eventActive) showBossBar(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        DummyBossBar bar = bossBars.remove(event.getPlayer().getUniqueId());
        if (bar != null) bar.destroy();
    }


    /**
     * Возвращает каждый затронутый блок в исходное состояние после события.
     * Поэтому кратер не остаётся навсегда и генерация мира снова работает обычно.
     */
    private void restoreMeteorStructure() {
        if (eventLevel == null || originalBlocks.isEmpty()) return;
        for (Map.Entry<String, Block> entry : new HashMap<>(originalBlocks).entrySet()) {
            String[] coordinates = entry.getKey().split(":");
            if (coordinates.length != 3) continue;
            try {
                int x = Integer.parseInt(coordinates[0]);
                int y = Integer.parseInt(coordinates[1]);
                int z = Integer.parseInt(coordinates[2]);
                Vector3 position = new Vector3(x, y, z);
                BlockEntity blockEntity = eventLevel.getBlockEntity(position);
                if (blockEntity != null) blockEntity.close();
                eventLevel.setBlock(position, entry.getValue().clone(), true, true);
            } catch (RuntimeException error) {
                getLogger().warning("Не удалось восстановить блок метеорита " + entry.getKey() + ": " + error.getMessage());
            }
        }
        originalBlocks.clear();
        protectedBlocks.clear();
        eventLevel = null;
    }

    private void finishEvent() {
        eventActive = false;
        hideAllBossBars();
        removeMeteorGuards();
        meteorBoss = null;
        bossDefeated = false;
        restoreMeteorStructure();
        protectedBlocks.clear();
        autoStartIn = Math.max(1, getConfig().getInt("auto-start.interval-minutes", 60)) * 60;
        getServer().broadcastMessage(PREFIX + "§7Метеорит исчез, территория восстановлена, обычная генерация мира продолжается.");
    }

    private void spawnMeteorGuards() {
        if (!getConfig().getBoolean("meteor.guards.enabled", true) || eventLevel == null) return;
        removeMeteorGuards();

        int guardCount = Math.max(0, Math.min(12, getConfig().getInt("meteor.guards.count", 4)));
        int bossHealth = Math.max(20, Math.min(500, getConfig().getInt("meteor.guards.boss-health", 120)));
        int guardHealth = Math.max(10, Math.min(100, getConfig().getInt("meteor.guards.guard-health", 35)));

        // Один усиленный босс в центре арены. Его смерть открывает доступ к сундуку.
        meteorBoss = spawnGuard("§c☠ Страж метеорита ☠", eventX + 2.5, chestY, eventZ + 2.5, bossHealth);
        bossDefeated = meteorBoss == null;
        if (bossDefeated) getLogger().warning("Босс метеорита не создан: сундук разблокирован, чтобы событие не зависло.");

        // Обычные стражи появляются по окружности и не перекрывают сундук.
        for (int i = 0; i < guardCount; i++) {
            double angle = (Math.PI * 2.0 * i) / Math.max(1, guardCount);
            double x = eventX + Math.cos(angle) * 5.0 + 0.5;
            double z = eventZ + Math.sin(angle) * 5.0 + 0.5;
            spawnGuard("§6Страж кратера", x, chestY, z, guardHealth);
        }
        getServer().broadcastMessage(PREFIX + "§cИз кратера появились стражи! Победите босса, чтобы забрать награду.");
    }

    private Entity spawnGuard(String name, double x, double y, double z, int health) {
        try {
            Position position = new Position(x, y, z, eventLevel);
            Entity entity = Entity.createEntity("Zombie", position);
            if (entity == null) {
                getLogger().warning("Не удалось создать моба-стража: " + name);
                return null;
            }
            entity.setNameTag(name);
            entity.setNameTagVisible(true);
            entity.setNameTagAlwaysVisible(true);
            entity.setMaxHealth(health);
            entity.setHealth(health);
            entity.spawnToAll();
            meteorGuards.add(entity);
            return entity;
        } catch (RuntimeException exception) {
            getLogger().warning("Ошибка создания стража метеорита: " + exception.getMessage());
            return null;
        }
    }

    private void removeMeteorGuards() {
        for (Entity entity : new ArrayList<>(meteorGuards)) {
            try {
                if (entity != null && !entity.isClosed()) entity.close();
            } catch (RuntimeException ignored) { }
        }
        meteorGuards.clear();
    }

    private void hideAllBossBars() {
        for (DummyBossBar bar : new ArrayList<>(bossBars.values())) {
            try { bar.destroy(); } catch (RuntimeException ignored) { }
        }
        bossBars.clear();
    }

    private String key(int x, int y, int z) {
        return x + ":" + y + ":" + z;
    }

    private String formatTime(int seconds) {
        int safe = Math.max(0, seconds);
        return String.format(Locale.ROOT, "%02d:%02d", safe / 60, safe % 60);
    }
}
