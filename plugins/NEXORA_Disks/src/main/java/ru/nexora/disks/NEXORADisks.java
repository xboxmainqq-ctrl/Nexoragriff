package ru.nexora.disks;

import cn.nukkit.Player;
import cn.nukkit.Server;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.item.EntityItem;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.item.Item;
import cn.nukkit.level.Level;
import cn.nukkit.level.format.FullChunk;
import cn.nukkit.math.Vector3;
import cn.nukkit.nbt.NBTIO;
import cn.nukkit.nbt.tag.CompoundTag;
import cn.nukkit.nbt.tag.DoubleTag;
import cn.nukkit.nbt.tag.FloatTag;
import cn.nukkit.nbt.tag.ListTag;
import cn.nukkit.plugin.PluginBase;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class NEXORADisks extends PluginBase implements Listener {
    private static final int DISK_COUNT = 3;
    private static final double ORBIT_RADIUS = 1.12;
    private static final double ORBIT_HEIGHT = 1.15;
    private static final int OUTBOUND_TICKS = 6;
    private static final int RETURN_TICKS = 8;
    private static final long HIT_COOLDOWN_MS = 850L;

    private final Set<UUID> active = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> lastHit = new ConcurrentHashMap<>();
    private final Map<UUID, List<OrbitDisk>> playerDisks = new ConcurrentHashMap<>();
    private final Map<UUID, DiskFlight> flights = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> nextDisk = new ConcurrentHashMap<>();
    private int tick;

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getScheduler().scheduleRepeatingTask(this, this::tickDisks, 1);
        getLogger().info("NEXORA Disks: физические диски и анимации загружены.");
    }

    @Override
    public void onDisable() {
        for (List<OrbitDisk> disks : playerDisks.values()) {
            for (OrbitDisk disk : disks) if (!disk.closed) disk.close();
        }
        playerDisks.clear();
        flights.clear();
        active.clear();
        lastHit.clear();
        nextDisk.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда доступна только игроку.");
            return true;
        }
        if (!player.hasPermission("nexora.disks.use") && !player.isOp()) {
            player.sendMessage("§cУ тебя нет прав на использование дисков.");
            return true;
        }
        UUID id = player.getUniqueId();
        if (args.length > 0 && (args[0].equalsIgnoreCase("off") || args[0].equalsIgnoreCase("выкл"))) {
            deactivate(player);
            player.sendMessage("§8✦ §dЭнергетические диски убраны.");
            return true;
        }
        if (active.contains(id)) {
            deactivate(player);
            player.sendMessage("§8✦ §7Энергетические диски отключены.");
        } else {
            active.add(id);
            ensureDisks(player);
            player.sendMessage("§8✦ §dЭнергетические диски активированы!");
            player.sendMessage("§7Ударь пустой рукой по цели — диск вылетит, атакует и вернётся.");
        }
        return true;
    }

    private void deactivate(Player player) {
        UUID id = player.getUniqueId();
        active.remove(id);
        flights.remove(id);
        lastHit.remove(id);
        nextDisk.remove(id);
        List<OrbitDisk> disks = playerDisks.remove(id);
        if (disks != null) for (OrbitDisk disk : disks) if (!disk.closed) disk.close();
    }

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        UUID id = player.getUniqueId();
        if (!active.contains(id) || flights.containsKey(id)) return;
        Entity target = event.getEntity();
        if (target == player || !target.isAlive() || target.getLevel() != player.getLevel()) return;
        if (hasSword(player)) return;

        Item hand = player.getInventory().getItemInHand();
        if (hand != null && !hand.isNull()) return;

        long now = System.currentTimeMillis();
        Long previous = lastHit.get(id);
        if (previous != null && now - previous < HIT_COOLDOWN_MS) return;
        lastHit.put(id, now);

        ensureDisks(player);
        List<OrbitDisk> disks = playerDisks.get(id);
        if (disks == null || disks.isEmpty()) return;
        int index = Math.floorMod(nextDisk.getOrDefault(id, 0), disks.size());
        nextDisk.put(id, index + 1);
        event.setCancelled(true);
        flights.put(id, new DiskFlight(index, target));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        deactivate(event.getPlayer());
    }

    private void ensureDisks(Player player) {
        UUID id = player.getUniqueId();
        List<OrbitDisk> existing = playerDisks.get(id);
        if (existing != null && existing.size() == DISK_COUNT && existing.stream().noneMatch(d -> d.closed)) return;
        if (existing != null) for (OrbitDisk disk : existing) if (!disk.closed) disk.close();

        List<OrbitDisk> created = new ArrayList<>();
        for (int i = 0; i < DISK_COUNT; i++) {
            OrbitDisk disk = createDisk(player, i);
            if (disk != null) created.add(disk);
        }
        if (created.size() == DISK_COUNT) playerDisks.put(id, created);
        else {
            for (OrbitDisk disk : created) if (!disk.closed) disk.close();
            player.sendMessage("§cНе удалось создать физические диски. Проверь консоль сервера.");
        }
    }

    private OrbitDisk createDisk(Player player, int index) {
        try {
            Level level = player.getLevel();
            int cx = player.getFloorX() >> 4;
            int cz = player.getFloorZ() >> 4;
            FullChunk chunk = level.getChunk(cx, cz, true);
            if (chunk == null) return null;
            double angle = Math.toRadians(tick * 9.0 + index * 120.0);
            double x = player.getX() + Math.cos(angle) * ORBIT_RADIUS;
            double z = player.getZ() + Math.sin(angle) * ORBIT_RADIUS;
            double y = player.getY() + ORBIT_HEIGHT;
            Item visual = Item.fromString("amethyst_shard");
            visual.setCount(1);
            CompoundTag nbt = new CompoundTag()
                    .putList(new ListTag<DoubleTag>("Pos")
                            .add(new DoubleTag("", x)).add(new DoubleTag("", y)).add(new DoubleTag("", z)))
                    .putList(new ListTag<DoubleTag>("Motion")
                            .add(new DoubleTag("", 0)).add(new DoubleTag("", 0)).add(new DoubleTag("", 0)))
                    .putList(new ListTag<FloatTag>("Rotation")
                            .add(new FloatTag("", 0)).add(new FloatTag("", 0)))
                    .putShort("Health", 5)
                    .putShort("Age", 0)
                    .putShort("PickupDelay", 32767)
                    .putByte("Invulnerable", 1)
                    .putCompound("Item", NBTIO.putItemHelper(visual, -1));
            OrbitDisk disk = new OrbitDisk(chunk, nbt);
            disk.setPickupDelay(32767);
            disk.setMergeable(false);
            disk.spawnToAll();
            return disk;
        } catch (Exception error) {
            getLogger().warning("Не удалось создать диск: " + error.getMessage());
            return null;
        }
    }

    private void tickDisks() {
        tick++;
        for (UUID id : new HashSet<>(active)) {
            Player player = Server.getInstance().getPlayer(id).orElse(null);
            if (player == null || !player.isOnline()) {
                List<OrbitDisk> removed = playerDisks.remove(id);
                if (removed != null) for (OrbitDisk disk : removed) if (!disk.closed) disk.close();
                active.remove(id);
                flights.remove(id);
                continue;
            }
            if (hasSword(player)) {
                // Keep the visual orbit, but suspend attacks while a sword is in inventory.
            }
            ensureDisks(player);
            List<OrbitDisk> disks = playerDisks.get(id);
            if (disks == null || disks.size() != DISK_COUNT) continue;

            DiskFlight flight = flights.get(id);
            for (int i = 0; i < disks.size(); i++) {
                OrbitDisk disk = disks.get(i);
                if (disk.closed) continue;
                if (flight != null && flight.diskIndex == i) {
                    animateFlight(player, disk, flight, id);
                } else {
                    moveToOrbit(player, disk, i);
                }
            }
        }
    }

    private void moveToOrbit(Player player, OrbitDisk disk, int index) {
        double angle = Math.toRadians(tick * 8.5 + index * 120.0);
        double x = player.getX() + Math.cos(angle) * ORBIT_RADIUS;
        double z = player.getZ() + Math.sin(angle) * ORBIT_RADIUS;
        double y = player.getY() + ORBIT_HEIGHT + Math.sin(angle * 1.6) * 0.10;
        moveDisk(disk, x, y, z, tick * 24.0 + index * 120.0);
    }

    private void animateFlight(Player player, OrbitDisk disk, DiskFlight flight, UUID id) {
        if (flight.target.closed || !flight.target.isAlive() || flight.target.getLevel() != player.getLevel()) {
            flights.remove(id);
            moveToOrbit(player, disk, flight.diskIndex);
            return;
        }
        flight.elapsed++;
        if (flight.elapsed <= OUTBOUND_TICKS) {
            double progress = flight.elapsed / (double) OUTBOUND_TICKS;
            double eased = progress * progress * (3.0 - 2.0 * progress);
            double startX = player.getX() + Math.cos(Math.toRadians(tick * 8.5 + flight.diskIndex * 120.0)) * ORBIT_RADIUS;
            double startZ = player.getZ() + Math.sin(Math.toRadians(tick * 8.5 + flight.diskIndex * 120.0)) * ORBIT_RADIUS;
            double startY = player.getY() + ORBIT_HEIGHT;
            double endX = flight.target.getX();
            double endY = flight.target.getY() + Math.max(0.5, flight.target.getHeight() * 0.65);
            double endZ = flight.target.getZ();
            moveDisk(disk, lerp(startX, endX, eased), lerp(startY, endY, eased),
                    lerp(startZ, endZ, eased), tick * 38.0);
            if (flight.elapsed == OUTBOUND_TICKS && !flight.damageApplied) {
                flight.damageApplied = true;
                applyDamage(player, flight.target, 5.0);
                showImpact(flight.target);
            }
            return;
        }
        int returning = flight.elapsed - OUTBOUND_TICKS;
        double progress = Math.min(1.0, returning / (double) RETURN_TICKS);
        double eased = progress * progress * (3.0 - 2.0 * progress);
        double angle = Math.toRadians(tick * 8.5 + flight.diskIndex * 120.0);
        double endX = player.getX() + Math.cos(angle) * ORBIT_RADIUS;
        double endZ = player.getZ() + Math.sin(angle) * ORBIT_RADIUS;
        double endY = player.getY() + ORBIT_HEIGHT;
        moveDisk(disk, lerp(flight.target.getX(), endX, eased),
                lerp(flight.target.getY() + Math.max(0.5, flight.target.getHeight() * 0.65), endY, eased),
                lerp(flight.target.getZ(), endZ, eased), tick * 38.0);
        if (returning >= RETURN_TICKS) {
            flights.remove(id);
            moveToOrbit(player, disk, flight.diskIndex);
        }
    }

    private double lerp(double from, double to, double progress) {
        return from + (to - from) * progress;
    }

    private void moveDisk(OrbitDisk disk, double x, double y, double z, double yaw) {
        disk.setPositionAndRotation(new Vector3(x, y, z), yaw % 360.0, 0);
        disk.setMotion(new Vector3(0, 0, 0));
        disk.updateMovement();
    }

    private boolean hasSword(Player player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            if (isSword(player.getInventory().getItem(slot))) return true;
        }
        return false;
    }

    private boolean isSword(Item item) {
        if (item == null || item.isNull()) return false;
        String name = item.getName();
        return name != null && name.toLowerCase(Locale.ROOT).contains("sword");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void applyDamage(Player attacker, Entity target, double damage) {
        try {
            Class<?> eventClass = Class.forName("cn.nukkit.event.entity.EntityDamageByEntityEvent");
            Class<?> causeClass = Class.forName("cn.nukkit.event.entity.EntityDamageEvent$DamageCause");
            Object cause = Enum.valueOf((Class<? extends Enum>) causeClass.asSubclass(Enum.class), "ENTITY_ATTACK");
            Object damageEvent = null;
            for (Constructor<?> constructor : eventClass.getConstructors()) {
                Class<?>[] p = constructor.getParameterTypes();
                if (p.length == 4 && p[0].isAssignableFrom(attacker.getClass())
                        && p[1].isAssignableFrom(target.getClass()) && p[2].isAssignableFrom(causeClass)
                        && (p[3] == float.class || p[3] == double.class)) {
                    damageEvent = constructor.newInstance(attacker, target, cause,
                            p[3] == float.class ? (float) damage : damage);
                    break;
                }
            }
            if (damageEvent == null) throw new NoSuchMethodException("EntityDamageByEntityEvent constructor");
            for (Method method : target.getClass().getMethods()) {
                if (method.getName().equals("attack") && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isAssignableFrom(eventClass)) {
                    method.invoke(target, damageEvent);
                    return;
                }
            }
            throw new NoSuchMethodException("Entity.attack(EntityDamageEvent)");
        } catch (ReflectiveOperationException error) {
            getLogger().warning("Не удалось нанести урон диском: " + error.getMessage());
        }
    }

    private void showImpact(Entity target) {
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8.0;
            showPortalParticle(target.getLevel(), new Vector3(
                    target.getX() + Math.cos(angle) * 0.65,
                    target.getY() + 1.0,
                    target.getZ() + Math.sin(angle) * 0.65));
        }
    }

    private void showPortalParticle(Level level, Vector3 pos) {
        try {
            Class<?> particleClass = Class.forName("cn.nukkit.level.particle.PortalParticle");
            Object particle = particleClass.getConstructor(Vector3.class).newInstance(pos);
            for (Method method : level.getClass().getMethods()) {
                if (method.getName().equals("addParticle") && method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isAssignableFrom(particleClass)) {
                    method.invoke(level, particle);
                    return;
                }
            }
        } catch (ReflectiveOperationException ignored) {
            // The moving item entities are the primary visual effect.
        }
    }

    private static final class DiskFlight {
        private final int diskIndex;
        private final Entity target;
        private int elapsed;
        private boolean damageApplied;

        private DiskFlight(int diskIndex, Entity target) {
            this.diskIndex = diskIndex;
            this.target = target;
        }
    }

    /**
     * A real Bedrock item entity using the built-in amethyst-shard texture.
     * It is non-pickable, non-mergeable, has no gravity, and is moved by the plugin.
     */
    private static final class OrbitDisk extends EntityItem {
        private OrbitDisk(FullChunk chunk, CompoundTag nbt) {
            super(chunk, nbt);
        }

        @Override
        public float getGravity() {
            return 0.0f;
        }

        @Override
        public float getDrag() {
            return 0.0f;
        }

        @Override
        public boolean attack(cn.nukkit.event.entity.EntityDamageEvent event) {
            return false;
        }

        @Override
        public boolean onUpdate(int currentTick) {
            this.age = 0;
            this.pickupDelay = 32767;
            return super.onUpdate(currentTick);
        }
    }
}
