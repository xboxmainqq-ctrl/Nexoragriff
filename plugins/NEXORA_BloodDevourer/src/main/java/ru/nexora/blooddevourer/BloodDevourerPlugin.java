package ru.nexora.blooddevourer;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.EntityLiving;
import cn.nukkit.entity.custom.CustomEntity;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.event.entity.EntityDeathEvent;
import cn.nukkit.level.Level;
import cn.nukkit.level.Position;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.network.protocol.BossEventPacket;
import cn.nukkit.utils.Config;
import ru.nexora.blooddevourer.entity.BloodDevourerEntity;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class BloodDevourerPlugin extends PluginBase implements Listener {
    private static final long SECOND = 1000L;
    private Entity boss;
    private long spawnedAt;
    private long nextClawAt;
    private long nextSlamAt;
    private long nextSpawnAt;
    private Config state;
    private int tick;
    private String lastKiller;
    private long slamSequence;
    private long nextDefenseAt;
    private long defenseUntil;
    // 0 = normal, 1 = blood fury, 2 = final frenzy.
    private int bossPhase;
    private long bossBarEntityId;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        state = new Config(new File(getDataFolder(), "state.yml"), Config.YAML);
        try {
            BloodDevourerEntity.register();
            getLogger().info("Custom entity registered: " + BloodDevourerEntity.IDENTIFIER);
        } catch (RuntimeException ex) {
            getLogger().warning("Custom entity registration failed: " + ex.getMessage());
        }
        getServer().getPluginManager().registerEvents(this, this);
        nextSpawnAt = state.getLong("next-spawn-at", 0L);
        if (nextSpawnAt <= 0L) {
            scheduleNextSpawn();
        }
        getServer().getScheduler().scheduleRepeatingTask(this, this::tickBoss, 10);
        getLogger().info("NEXORA Blood Devourer enabled. Next event: " + nextSpawnAt);
    }

    @Override
    public void onDisable() {
        despawnBoss("plugin shutdown");
        if (state != null) {
            state.set("next-spawn-at", nextSpawnAt);
            state.save();
        }
    }

    private void scheduleNextSpawn() {
        int min = Math.max(1, getConfig().getInt("boss.spawn-min-hours", 6));
        int max = Math.max(min, getConfig().getInt("boss.spawn-max-hours", 12));
        long hours = ThreadLocalRandom.current().nextLong(min, max + 1L);
        nextSpawnAt = System.currentTimeMillis() + hours * 60L * 60L * 1000L;
        if (state != null) {
            state.set("next-spawn-at", nextSpawnAt);
            state.save();
        }
    }

    private void tickBoss() {
        tick += 10;
        if (boss == null || boss.isClosed()) {
            boss = null;
            if (System.currentTimeMillis() >= nextSpawnAt) {
                spawnBoss();
            }
            return;
        }
        int lifetime = Math.max(60, getConfig().getInt("boss.fight-time-seconds", 900));
        updateBossBar(lifetime);
        if (System.currentTimeMillis() - spawnedAt >= lifetime * SECOND) {
            getServer().broadcastMessage("§cКровавый пожиратель не был побеждён и исчез с арены!");
            despawnBoss("time limit");
            scheduleNextSpawn();
            return;
        }
        if (!(boss instanceof EntityLiving)) return;
        long now = System.currentTimeMillis();
        updateBossPhase((EntityLiving) boss);
        if (now >= nextDefenseAt) {
            int duration = Math.max(1, getConfig().getInt("boss.defense.duration-seconds", 4));
            defenseUntil = now + duration * SECOND;
            nextDefenseAt = now + Math.max(duration + 1,
                getConfig().getInt("boss.defense.cooldown-seconds", 18)) * SECOND;
            getServer().broadcastMessage("§5☠ Кровавый пожиратель поднял кровавый щит! §dЕго защита усилена.");
        }
        Player target = findTarget();
        if (target == null) return;

        double dx = target.x - boss.x;
        double dz = target.z - boss.z;
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance > 0.001 && distance > 2.4) {
            double phaseSpeed = bossPhase >= 2 ? 1.35 : bossPhase == 1 ? 1.15 : 1.0;
            double speed = Math.max(0.05, getConfig().getDouble("boss.move-speed", 0.22)) * phaseSpeed;
            boss.move(dx / distance * speed, 0, dz / distance * speed);
            boss.updateMovement();
        }

        if (distance <= getConfig().getDouble("boss.claw.range", 3.2) && now >= nextClawAt) {
            // Sweeping strike damages every player close to the boss.
            double phaseDamage = bossPhase >= 2 ? 1.45 : bossPhase == 1 ? 1.2 : 1.0;
            double phaseRadius = bossPhase >= 2 ? 1.25 : bossPhase == 1 ? 1.1 : 1.0;
            double cleaveRadius = getConfig().getDouble("boss.claw.multi-target-radius", 3.6) * phaseRadius;
            float clawDamage = (float) (getConfig().getDouble("boss.claw.damage", 8) * phaseDamage);
            for (Player player : getServer().getOnlinePlayers().values()) {
                if (player.isOnline() && player.getLevel() == boss.getLevel()
                        && boss.distanceSquared(player) <= cleaveRadius * cleaveRadius) {
                    damagePlayer(player, clawDamage);
                    player.sendMessage("§4Кровавый пожиратель рассёк вас когтями!");
                }
            }
            double cooldownScale = bossPhase >= 2 ? 0.65 : bossPhase == 1 ? 0.8 : 1.0;
            long clawCooldown = Math.max(1L, Math.round(getConfig().getInt("boss.claw.cooldown-seconds", 2) * cooldownScale));
            nextClawAt = now + clawCooldown * SECOND;
        } else if (now >= nextSlamAt && distance <= getConfig().getDouble("boss.slam.range", 7)) {
            prepareSlamAttack();
            double cooldownScale = bossPhase >= 2 ? 0.75 : bossPhase == 1 ? 0.9 : 1.0;
            long slamCooldown = Math.max(4L, Math.round(getConfig().getInt("boss.slam.cooldown-seconds", 12) * cooldownScale));
            nextSlamAt = now + slamCooldown * SECOND;
        }
    }

    private void updateBossPhase(EntityLiving living) {
        double maxHealth = Math.max(1.0, living.getMaxHealth());
        double healthRatio = living.getHealth() / maxHealth;
        double furyAt = getConfig().getDouble("boss.phases.fury-health", 0.65);
        double frenzyAt = getConfig().getDouble("boss.phases.frenzy-health", 0.30);
        int nextPhase = healthRatio <= frenzyAt ? 2 : healthRatio <= furyAt ? 1 : 0;
        if (nextPhase <= bossPhase) return;

        bossPhase = nextPhase;
        if (bossPhase == 1) {
            getServer().broadcastMessage("§c☠ Кровавый пожиратель впал в §4ЯРОСТЬ§c! Его удары стали быстрее и сильнее.");
        } else {
            getServer().broadcastMessage("§4☠ КРОВАВЫЙ ПОЖИРАТЕЛЬ §cвпадает в §4§lКРОВАВОЕ БЕЗУМИЕ§c! Берегитесь его ударов!");
        }
        int hp = Math.max(0, (int) living.getHealth());
        int max = Math.max(1, (int) living.getMaxHealth());
        boss.setNameTag("§4§lКРОВАВЫЙ ПОЖИРАТЕЛЬ §c❤ " + hp + "/" + max + phaseLabel());
        boss.setNameTagVisible(true);
        boss.setNameTagAlwaysVisible(true);
    }

    private String phaseLabel() {
        if (bossPhase >= 2) return " §4[БЕЗУМИЕ]";
        if (bossPhase == 1) return " §c[ЯРОСТЬ]";
        return "";
    }

    private Player findTarget() {
        Player nearest = null;
        double best = Math.pow(getConfig().getInt("boss.target-range", 48), 2);
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (!player.isOnline() || player.getLevel() != boss.getLevel()) continue;
            double distance = boss.distanceSquared(player);
            if (distance < best) {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }

    private void damagePlayer(Player player, float damage) {
        player.attack(new EntityDamageByEntityEvent(boss, player,
            EntityDamageEvent.DamageCause.ENTITY_ATTACK, damage));
    }

    private void prepareSlamAttack() {
        final Entity source = boss;
        if (source == null || source.isClosed()) return;
        source.setNameTag("§4§lКРОВАВЫЙ ПОЖИРАТЕЛЬ §c⚠ ГОТОВИТ УДАР!");
        source.getLevel().addSound(source, cn.nukkit.level.Sound.BLOCK_BELL_HIT);
        double warningRadius = getConfig().getDouble("boss.slam.range", 7) * (bossPhase >= 2 ? 1.25 : bossPhase == 1 ? 1.1 : 1.0);
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (player.isOnline() && player.getLevel() == source.getLevel() && source.distanceSquared(player) <= warningRadius * warningRadius) {
                player.sendMessage("§c☠ Кровавый пожиратель замахивается! §fУходите от него!");
            }
        }
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (boss != source || source.isClosed()) return;
            slamAttack();
        }, 18);
    }

    private void slamAttack() {
        boss.setNameTag("§4§lКРОВАВЫЙ ПОЖИРАТЕЛЬ §c☠" + phaseLabel());
        boss.getLevel().addSound(boss, cn.nukkit.level.Sound.BLOCK_BELL_HIT);
        double phaseDamage = bossPhase >= 2 ? 1.45 : bossPhase == 1 ? 1.2 : 1.0;
        double phaseRadius = bossPhase >= 2 ? 1.3 : bossPhase == 1 ? 1.12 : 1.0;
        double radius = getConfig().getDouble("boss.slam.range", 7) * phaseRadius;
        float damage = (float) (getConfig().getDouble("boss.slam.damage", 14) * phaseDamage);
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (player.getLevel() == boss.getLevel() && boss.distanceSquared(player) <= radius * radius) {
                damagePlayer(player, damage);
                player.sendMessage("§4Ударная волна разрывает землю под ногами!");
            }
        }
        final Entity source = boss;
        final long sequence = ++slamSequence;
        final double centerX = boss.x, centerY = boss.y, centerZ = boss.z;
        final double ringScale = bossPhase >= 2 ? 1.25 : bossPhase == 1 ? 1.1 : 1.0;
        final double[] rings = bossPhase >= 2
            ? new double[] {
                getConfig().getDouble("boss.slam.wave-one-radius", 2.4) * ringScale,
                getConfig().getDouble("boss.slam.wave-two-radius", 4.5) * ringScale,
                getConfig().getDouble("boss.slam.wave-three-radius", 6.5) * ringScale,
                getConfig().getDouble("boss.slam.wave-four-radius", 8.2) * ringScale
            }
            : new double[] {
                getConfig().getDouble("boss.slam.wave-one-radius", 2.4) * ringScale,
                getConfig().getDouble("boss.slam.wave-two-radius", 4.5) * ringScale,
                getConfig().getDouble("boss.slam.wave-three-radius", 6.5) * ringScale
            };
        final float waveDamage = (float) (getConfig().getDouble("boss.slam.wave-damage", 5.0) * phaseDamage);
        for (int i = 0; i < rings.length; i++) {
            final double ringRadius = rings[i];
            getServer().getScheduler().scheduleDelayedTask(this, () -> {
                if (boss != source || source.isClosed() || sequence != slamSequence) return;
                source.getLevel().addSound(source, cn.nukkit.level.Sound.BLOCK_BELL_HIT);
                for (Player player : getServer().getOnlinePlayers().values()) {
                    if (!player.isOnline() || player.getLevel() != source.getLevel()) continue;
                    double dx = player.x - centerX, dz = player.z - centerZ;
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    if (Math.abs(distance - ringRadius) <= 1.35 && Math.abs(player.y - centerY) <= 3.0) {
                        damagePlayer(player, waveDamage);
                        player.sendMessage("§c☠ Кровавый разлом задел вас! §4-" + (int) waveDamage + " HP");
                    }
                }
            }, (i + 1) * 9);
        }
    }

    private boolean spawnBoss() {
        String worldName = getConfig().getString("arena.world", "");
        Level level = worldName.isEmpty() ? null : getServer().getLevelByName(worldName);
        if (level == null) {
            getLogger().warning("Arena spawn is not configured. Use /bloodboss setspawn.");
            scheduleNextSpawn();
            return false;
        }
        double x = getConfig().getDouble("arena.x");
        double y = getConfig().getDouble("arena.y");
        double z = getConfig().getDouble("arena.z");
        Position spawn = new Position(x, y, z, level);
        Entity created;
        try {
            created = Entity.createEntity(BloodDevourerEntity.IDENTIFIER, spawn, new Object[0]);
        } catch (RuntimeException ex) {
            getLogger().warning("Custom boss entity could not be created: " + ex.getMessage());
            scheduleNextSpawn();
            return false;
        }
        if (created == null) {
            getLogger().warning("Nukkit returned null while creating Blood Devourer.");
            scheduleNextSpawn();
            return false;
        }
        boss = created;
        int health = Math.max(100, getConfig().getInt("boss.max-health", 5000));
        if (boss instanceof EntityLiving living) {
            living.setMaxHealth(health);
            living.setHealth(health);
        }
        boss.setNameTag(getConfig().getString("boss.display-name", "§4§lКРОВАВЫЙ ПОЖИРАТЕЛЬ")
            + " §c❤ " + health + "/" + health);
        boss.setNameTagVisible(true);
        boss.setNameTagAlwaysVisible(true);
        boss.spawnToAll();
        spawnedAt = System.currentTimeMillis();
        bossPhase = 0;
        lastKiller = null;
        nextClawAt = spawnedAt + 2 * SECOND;
        nextSlamAt = spawnedAt + 8 * SECOND;
        nextDefenseAt = spawnedAt + Math.max(5, getConfig().getInt("boss.defense.cooldown-seconds", 18)) * SECOND;
        defenseUntil = 0L;
        bossBarEntityId = boss.getId();
        showBossBar();
        getServer().broadcastMessage("§4☠ §lКРОВАВЫЙ ПОЖИРАТЕЛЬ §r§cПОЯВИЛСЯ НА АРЕНЕ! §fУ вас есть 15 минут, чтобы его победить! §eОтправляйтесь на арену!");
        scheduleNextSpawn();
        return true;
    }

    private void despawnBoss(String reason) {
        hideBossBar();
        slamSequence++;
        defenseUntil = 0L;
        bossPhase = 0;
        if (boss != null && !boss.isClosed()) boss.close();
        boss = null;
    }

    private void showBossBar() {
        if (boss == null || boss.isClosed()) return;
        int lifetime = Math.max(60, getConfig().getInt("boss.fight-time-seconds", 900));
        long elapsed = Math.max(0L, System.currentTimeMillis() - spawnedAt);
        long remaining = Math.max(0L, (lifetime * SECOND - elapsed + SECOND - 1L) / SECOND);
        BossEventPacket packet = new BossEventPacket();
        packet.bossEid = bossBarEntityId;
        packet.type = BossEventPacket.TYPE_SHOW;
        packet.title = bossBarTitle(remaining);
        packet.healthPercent = Math.max(0.0f, Math.min(1.0f, (float) remaining / lifetime));
        packet.color = 2;
        packet.overlay = 0;
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (player.isOnline()) player.dataPacket(packet);
        }
    }

    private void updateBossBar(int lifetime) {
        if (boss == null || boss.isClosed()) return;
        long elapsed = Math.max(0L, System.currentTimeMillis() - spawnedAt);
        long remaining = Math.max(0L, (lifetime * SECOND - elapsed + SECOND - 1L) / SECOND);
        BossEventPacket packet = new BossEventPacket();
        packet.bossEid = bossBarEntityId;
        packet.type = BossEventPacket.TYPE_UPDATE;
        packet.title = bossBarTitle(remaining);
        packet.healthPercent = Math.max(0.0f, Math.min(1.0f, (float) remaining / lifetime));
        packet.color = 2;
        packet.overlay = 0;
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (player.isOnline()) player.dataPacket(packet);
        }
    }

    private String bossBarTitle(long remainingSeconds) {
        long minutes = remainingSeconds / 60L;
        long seconds = remainingSeconds % 60L;
        return "§4☠ КРОВАВЫЙ ПОЖИРАТЕЛЬ §f— §c" +
            String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    private void hideBossBar() {
        if (bossBarEntityId == 0L) return;
        BossEventPacket packet = new BossEventPacket();
        packet.bossEid = bossBarEntityId;
        packet.type = BossEventPacket.TYPE_HIDE;
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (player.isOnline()) player.dataPacket(packet);
        }
        bossBarEntityId = 0L;
    }

    @EventHandler
    public void onBossDamaged(EntityDamageByEntityEvent event) {
        if (boss == null || event.getEntity() != boss || !(boss instanceof EntityLiving living)) return;
        if (event.getDamager() instanceof Player player) {
            lastKiller = player.getName();
        }
        if (System.currentTimeMillis() < defenseUntil) {
            double reduction = Math.max(0.0, Math.min(0.9,
                getConfig().getDouble("boss.defense.damage-reduction", 0.55)));
            event.setDamage((float) (event.getDamage() * (1.0 - reduction)));
        }
        getServer().getScheduler().scheduleDelayedTask(this, () -> {
            if (boss == null || boss.isClosed() || !(boss instanceof EntityLiving current)) return;
            int hp = Math.max(0, (int) current.getHealth());
            int max = Math.max(1, (int) current.getMaxHealth());
            boss.setNameTag("§4§lКРОВАВЫЙ ПОЖИРАТЕЛЬ §c❤ " + hp + "/" + max + phaseLabel());
        }, 1);
    }

    @EventHandler
    public void onBossDeath(EntityDeathEvent event) {
        if (boss == null || event.getEntity() != boss) return;
        String killer = lastKiller;
        hideBossBar();
        getServer().broadcastMessage("§6Кровавый пожиратель повержен!");
        if (killer != null) {
            List<String> rewards = getConfig().getStringList("boss.rewards.commands");
            for (String reward : rewards) {
                getServer().dispatchCommand(getServer().getConsoleSender(),
                    reward.replace("{player}", killer));
            }
            getServer().broadcastMessage("§aНаграда за победу выдана игроку " + killer + "!");
        }
        boss = null;
        lastKiller = null;
        scheduleNextSpawn();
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
        if (!command.getName().equalsIgnoreCase("bloodboss")) return false;
        if (!hasUnifiedPermission(sender, "nexora.bloodboss.admin")) {
            sender.sendMessage("§cНедостаточно прав.");
            return true;
        }
        String sub = args.length == 0 ? "status" : args[0].toLowerCase();
        switch (sub) {
            case "setspawn" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cЭту команду можно выполнить только в игре.");
                    return true;
                }
                getConfig().set("arena.world", player.getLevel().getName());
                getConfig().set("arena.x", player.x);
                getConfig().set("arena.y", player.y);
                getConfig().set("arena.z", player.z);
                saveConfig();
                sender.sendMessage("§aТочка появления Кровавого пожирателя сохранена.");
            }
            case "spawn" -> {
                if (boss != null && !boss.isClosed()) sender.sendMessage("§cБосс уже находится на арене.");
                else if (spawnBoss()) sender.sendMessage("§aКровавый пожиратель призван.");
                else sender.sendMessage("§cНе удалось призвать босса. Проверьте точку появления и консоль.");
            }
            case "stop" -> {
                if (boss == null || boss.isClosed()) sender.sendMessage("§eАктивного босса нет.");
                else {
                    despawnBoss("admin command");
                    scheduleNextSpawn();
                    sender.sendMessage("§aБосс удалён с арены.");
                }
            }
            case "status" -> {
                sender.sendMessage("§4Кровавый пожиратель: " + (boss != null && !boss.isClosed() ? "§aактивен" : "§eне активен"));
                sender.sendMessage("§7Следующее появление: §f" + new java.util.Date(nextSpawnAt));
            }
            default -> sender.sendMessage("§e/bloodboss setspawn | spawn | stop | status");
        }
        return true;
    }
}
