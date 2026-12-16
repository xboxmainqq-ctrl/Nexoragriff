/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.command.Command
 *  cn.nukkit.command.CommandSender
 *  cn.nukkit.entity.Entity
 *  cn.nukkit.entity.EntityLiving
 *  cn.nukkit.entity.custom.CustomEntity
 *  cn.nukkit.entity.data.EntityData
 *  cn.nukkit.entity.data.IntEntityData
 *  cn.nukkit.event.EventHandler
 *  cn.nukkit.event.Listener
 *  cn.nukkit.event.entity.EntityDamageByEntityEvent
 *  cn.nukkit.event.entity.EntityDamageEvent
 *  cn.nukkit.event.entity.EntityDamageEvent$DamageCause
 *  cn.nukkit.event.player.PlayerInteractEntityEvent
 *  cn.nukkit.event.player.PlayerInteractEvent
 *  cn.nukkit.event.player.PlayerInteractEvent$Action
 *  cn.nukkit.event.player.PlayerJoinEvent
 *  cn.nukkit.event.player.PlayerQuitEvent
 *  cn.nukkit.form.element.Element
 *  cn.nukkit.form.element.ElementButton
 *  cn.nukkit.form.element.ElementButtonImageData
 *  cn.nukkit.form.element.ElementDropdown
 *  cn.nukkit.form.handler.FormResponseHandler
 *  cn.nukkit.form.window.FormWindow
 *  cn.nukkit.form.window.FormWindowCustom
 *  cn.nukkit.form.window.FormWindowModal
 *  cn.nukkit.form.window.FormWindowSimple
 *  cn.nukkit.item.Item
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.Location
 *  cn.nukkit.level.ParticleEffect
 *  cn.nukkit.level.Position
 *  cn.nukkit.level.Sound
 *  cn.nukkit.level.particle.DustParticle
 *  cn.nukkit.level.particle.FlameParticle
 *  cn.nukkit.level.particle.Particle
 *  cn.nukkit.math.Vector3
 *  cn.nukkit.plugin.Plugin
 *  cn.nukkit.plugin.PluginBase
 *  cn.nukkit.utils.Config
 */
package ru.nexora.beasts;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.entity.Entity;
import cn.nukkit.entity.EntityLiving;
import cn.nukkit.entity.custom.CustomEntity;
import cn.nukkit.entity.data.EntityData;
import cn.nukkit.entity.data.IntEntityData;
import cn.nukkit.event.EventHandler;
import cn.nukkit.event.Listener;
import cn.nukkit.event.entity.EntityDamageByEntityEvent;
import cn.nukkit.event.entity.EntityDamageEvent;
import cn.nukkit.event.player.PlayerInteractEntityEvent;
import cn.nukkit.event.player.PlayerInteractEvent;
import cn.nukkit.event.player.PlayerJoinEvent;
import cn.nukkit.event.player.PlayerQuitEvent;
import cn.nukkit.form.element.Element;
import cn.nukkit.form.element.ElementButton;
import cn.nukkit.form.element.ElementButtonImageData;
import cn.nukkit.form.element.ElementDropdown;
import cn.nukkit.form.handler.FormResponseHandler;
import cn.nukkit.form.window.FormWindow;
import cn.nukkit.form.window.FormWindowCustom;
import cn.nukkit.form.window.FormWindowModal;
import cn.nukkit.form.window.FormWindowSimple;
import cn.nukkit.item.Item;
import cn.nukkit.level.Level;
import cn.nukkit.level.Location;
import cn.nukkit.level.ParticleEffect;
import cn.nukkit.level.Position;
import cn.nukkit.level.Sound;
import cn.nukkit.level.particle.DustParticle;
import cn.nukkit.level.particle.FlameParticle;
import cn.nukkit.level.particle.Particle;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.utils.Config;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import ru.nexora.beasts.aura.RarityAuras;
import ru.nexora.beasts.entity.NexoraAxolotlEntity;
import ru.nexora.beasts.entity.NexoraBeeEntity;
import ru.nexora.beasts.entity.NexoraCatEntity;
import ru.nexora.beasts.entity.NexoraDolphinEntity;
import ru.nexora.beasts.entity.NexoraDragonEntity;
import ru.nexora.beasts.entity.NexoraFoxEntity;
import ru.nexora.beasts.entity.NexoraHorseEntity;
import ru.nexora.beasts.entity.NexoraOcelotEntity;
import ru.nexora.beasts.entity.NexoraPandaEntity;
import ru.nexora.beasts.entity.NexoraParrotEntity;
import ru.nexora.beasts.entity.NexoraPolarBearEntity;
import ru.nexora.beasts.entity.NexoraRabbitEntity;
import ru.nexora.beasts.entity.NexoraTurtleEntity;
import ru.nexora.beasts.entity.NexoraWolfEntity;

public final class NEXORABeasts
extends PluginBase
implements Listener {
    private static final String ORB_NAME = "\u00a7b\u041b\u043e\u0432\u0447\u0430\u044f \u0441\u0444\u0435\u0440\u0430 NEXORA";
    private static final String EGG_NAME = "\u00a76\u042f\u0439\u0446\u043e NEXORA";
    private static final String EGG_PREFIX = "\u00a76\u042f\u0439\u0446\u043e NEXORA \u00b7 ";
    private static final Pattern SAFE_ID = Pattern.compile("[a-zA-Z0-9_-]{1,32}");
    private static final String[] RARITIES = new String[]{"common", "uncommon", "rare", "epic", "legendary", "mythic", "ancient", "divine", "forbidden", "absolute"};
    private static final String[] RARITY_NAMES = new String[]{"\u041e\u0431\u044b\u0447\u043d\u043e\u0435", "\u041d\u0435\u043e\u0431\u044b\u0447\u043d\u043e\u0435", "\u0420\u0435\u0434\u043a\u043e\u0435", "\u042d\u043f\u0438\u0447\u0435\u0441\u043a\u043e\u0435", "\u041b\u0435\u0433\u0435\u043d\u0434\u0430\u0440\u043d\u043e\u0435", "\u041c\u0438\u0444\u0438\u0447\u0435\u0441\u043a\u043e\u0435", "\u0414\u0440\u0435\u0432\u043d\u0435\u0435", "\u0411\u043e\u0436\u0435\u0441\u0442\u0432\u0435\u043d\u043d\u043e\u0435", "\u0417\u0430\u043f\u0440\u0435\u0442\u043d\u043e\u0435", "\u0410\u0431\u0441\u043e\u043b\u044e\u0442\u043d\u043e\u0435"};
    private static final String[] RARITY_COLORS = new String[]{"\u00a77", "\u00a7a", "\u00a7b", "\u00a75", "\u00a76", "\u00a7d", "\u00a73", "\u00a7e", "\u00a7c", "\u00a7f"};
    private static final int[] WILD_RARITY_WEIGHTS = new int[]{500, 220, 130, 70, 35, 20, 12, 7, 4, 2};
    private static final String[] RANDOM_SPECIES = new String[]{"Wolf", "Fox", "Rabbit", "Cat", "Bee", "Axolotl", "Horse", "Panda", "PolarBear", "Ocelot", "Turtle", "Dolphin", "Parrot", "Dragon"};
    private static final String[] LOOK_ENTITY = new String[]{"wolf", "turtle", "wolf", "ocelot", "ocelot", "fox", "horse", "wolf", "wolf", "wolf"};
    private static final int[] LOOK_VARIANT = new int[]{1, 1, 2, 1, 2, 1, 1, 3, 4, 5};
    private static final String[] LOOK_TITLES = new String[]{"\u0412\u043e\u043b\u043a", "\u0427\u0435\u0440\u0435\u043f\u0430\u0445\u0430", "\u041b\u0430\u0437\u0443\u0440\u043d\u044b\u0439 \u0432\u043e\u043b\u043a", "\u0422\u0438\u0433\u0440", "\u041b\u0435\u0432", "\u041a\u0438\u0446\u0443\u043d\u044d", "\u0414\u0440\u0435\u0432\u043d\u0438\u0439 \u043e\u043b\u0435\u043d\u044c", "\u0410\u043d\u0433\u0435\u043b", "\u0414\u0440\u0430\u043a\u043e\u043d \u0411\u0435\u0437\u0434\u043d\u044b", "\u0417\u0432\u0451\u0437\u0434\u043d\u044b\u0439 \u0434\u0440\u0430\u043a\u043e\u043d"};
    private static final int GLYPH_BASE = 57856;
    private Config data;
    private final Set<UUID> pendingHatches = new HashSet<UUID>();
    private final Map<UUID, Map<Integer, Entity>> activeCompanions = new HashMap<UUID, Map<Integer, Entity>>();
    private final Map<String, Long> companionAttackCooldowns = new HashMap<String, Long>();
    private final Map<String, Long> ultimateCooldowns = new HashMap<String, Long>();
    private final Map<UUID, EntityLiving> ownerFocusTargets = new HashMap<UUID, EntityLiving>();
    private final Map<UUID, Long> teamUltimateDecisionCooldowns = new HashMap<UUID, Long>();
    private static final long ULTIMATE_COOLDOWN_MS = 45000L;
    private static final int HATCH_DELAY_TICKS = 100;
    private int companionAuraTicks;

    public void onEnable() {
        if (!this.getDataFolder().exists() && !this.getDataFolder().mkdirs()) {
            this.getLogger().error("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0430\u043f\u043a\u0443 NEXORA_Beasts.");
            this.getServer().getPluginManager().disablePlugin((Plugin)this);
            return;
        }
        this.saveDefaultConfig();
        this.data = new Config(new File(this.getDataFolder(), "players.yml"), 2);
        this.registerCustomEntity("\u0432\u043e\u043b\u043a", "nexora:beast_wolf", NexoraWolfEntity::register);
        this.registerCustomEntity("\u0434\u0440\u0430\u043a\u043e\u043d", "nexora:beast_dragon", NexoraDragonEntity::register);
        this.registerCustomEntity("\u043b\u0438\u0441\u0430", "nexora:beast_fox", NexoraFoxEntity::register);
        this.registerCustomEntity("\u043a\u043e\u0442", "nexora:beast_cat", NexoraCatEntity::register);
        this.registerCustomEntity("\u043f\u0447\u0435\u043b\u0430", "nexora:beast_bee", NexoraBeeEntity::register);
        this.registerCustomEntity("\u0430\u043a\u0441\u043e\u043b\u043e\u0442\u043b\u044c", "nexora:beast_axolotl", NexoraAxolotlEntity::register);
        this.registerCustomEntity("\u043b\u043e\u0448\u0430\u0434\u044c", "nexora:beast_horse", NexoraHorseEntity::register);
        this.registerCustomEntity("\u043f\u0430\u043d\u0434\u0430", "nexora:beast_panda", NexoraPandaEntity::register);
        this.registerCustomEntity("\u0431\u0435\u043b\u044b\u0439 \u043c\u0435\u0434\u0432\u0435\u0434\u044c", "nexora:beast_polar_bear", NexoraPolarBearEntity::register);
        this.registerCustomEntity("\u043a\u0440\u043e\u043b\u0438\u043a", "nexora:beast_rabbit", NexoraRabbitEntity::register);
        this.registerCustomEntity("\u043e\u0446\u0435\u043b\u043e\u0442", "nexora:beast_ocelot", NexoraOcelotEntity::register);
        this.registerCustomEntity("\u0447\u0435\u0440\u0435\u043f\u0430\u0445\u0430", "nexora:beast_turtle", NexoraTurtleEntity::register);
        this.registerCustomEntity("\u0434\u0435\u043b\u044c\u0444\u0438\u043d", "nexora:beast_dolphin", NexoraDolphinEntity::register);
        this.registerCustomEntity("\u043f\u043e\u043f\u0443\u0433\u0430\u0439", "nexora:beast_parrot", NexoraParrotEntity::register);
        this.getServer().getPluginManager().registerEvents((Listener)this, (Plugin)this);
        this.getServer().getScheduler().scheduleRepeatingTask((Plugin)this, this::tickCompanions, 5);
        this.getLogger().info("NEXORA_Beasts \u0432\u043a\u043b\u044e\u0447\u0451\u043d. \u041a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044f, GUI \u0438 \u0441\u0438\u0441\u0442\u0435\u043c\u0430 \u043f\u0438\u0442\u043e\u043c\u0446\u0435\u0432 \u0433\u043e\u0442\u043e\u0432\u044b.");
    }

    private void registerCustomEntity(String displayName, String identifier, Runnable registration) {
        try {
            registration.run();
            this.getLogger().info("\u0417\u0430\u0440\u0435\u0433\u0438\u0441\u0442\u0440\u0438\u0440\u043e\u0432\u0430\u043d\u0430 \u043a\u0430\u0441\u0442\u043e\u043c\u043d\u0430\u044f \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044c " + identifier);
        }
        catch (RuntimeException ex) {
            this.getLogger().warning("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0437\u0430\u0440\u0435\u0433\u0438\u0441\u0442\u0440\u0438\u0440\u043e\u0432\u0430\u0442\u044c " + displayName + " NEXORA; \u0431\u0443\u0434\u0435\u0442 \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d \u0432\u0430\u043d\u0438\u043b\u044c\u043d\u044b\u0439 \u0432\u0438\u0434: " + ex.getMessage());
        }
    }

    public void onDisable() {
        for (Map<Integer, Entity> companions : this.activeCompanions.values()) {
            for (Entity entity : companions.values()) {
                if (entity == null || entity.isClosed()) continue;
                entity.close();
            }
        }
        this.activeCompanions.clear();
        if (this.data != null) {
            this.data.save();
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        this.getServer().getScheduler().scheduleDelayedTask((Plugin)this, () -> {
            if (player.isOnline() && this.teamCount(player) > 0) {
                this.summonTeam(player);
            }
        }, 20);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID ownerId = event.getPlayer().getUniqueId();
        this.recallTeam(event.getPlayer(), false);
        this.companionAttackCooldowns.keySet().removeIf(key -> key.startsWith(String.valueOf(ownerId) + ":"));
        this.ultimateCooldowns.keySet().removeIf(key -> key.startsWith(String.valueOf(ownerId) + ":"));
        this.ownerFocusTargets.remove(ownerId);
        this.teamUltimateDecisionCooldowns.remove(ownerId);
    }

    @EventHandler
    public void onOwnerAttack(EntityDamageByEntityEvent event) {
        EntityLiving target;
        Entity entity = event.getDamager();
        if (!(entity instanceof Player)) {
            return;
        }
        Player owner = (Player)entity;
        Entity entity2 = event.getEntity();
        if (!(entity2 instanceof EntityLiving) || this.isActiveCompanion((Entity)(target = (EntityLiving)entity2))) {
            return;
        }
        if (event.isCancelled()) {
            return;
        }
        Map<Integer, Entity> companions = this.activeCompanions.get(owner.getUniqueId());
        if (companions == null || companions.isEmpty()) {
            return;
        }
        if (this.isHostileMob(target)) {
            this.ownerFocusTargets.put(owner.getUniqueId(), target);
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<Integer, Entity> entry : companions.entrySet()) {
            String beastId;
            String cooldownKey;
            long readyAt;
            int slot = entry.getKey();
            Entity pet = entry.getValue();
            if (!(pet instanceof EntityLiving) || pet.isClosed() || pet.getLevel() != target.getLevel() || pet.distanceSquared((Vector3)target) > 100.0 || now < (readyAt = this.companionAttackCooldowns.getOrDefault(cooldownKey = String.valueOf(owner.getUniqueId()) + ":" + slot, 0L).longValue()) || (beastId = this.data.getString(this.playerPath(owner) + ".team." + slot, "")).isEmpty() || !this.hasBeast(owner, beastId)) continue;
            String base = this.beastPath(owner, beastId);
            double damage = Math.max(1.0, Math.min(30.0, (double)this.stat(base, "power", 5) * 0.35));
            this.companionAttackCooldowns.put(cooldownKey, now + 1200L);
            this.gainBeastXp(owner, beastId, 6);
            target.attack((EntityDamageEvent)new EntityDamageByEntityEvent(pet, (Entity)target, EntityDamageEvent.DamageCause.ENTITY_ATTACK, (float)damage));
        }
    }

    @EventHandler
    public void onCompanionProtectionAndDefense(EntityDamageByEntityEvent event) {
        EntityLiving attacker;
        Entity victim = event.getEntity();
        Entity damager = event.getDamager();
        if (this.isActiveCompanion(victim) && damager instanceof Player) {
            event.setCancelled();
            return;
        }
        if (this.isActiveCompanion(damager) && (victim instanceof Player || this.isActiveCompanion(victim))) {
            Player player;
            UUID ownerId = this.getCompanionOwnerId(damager);
            if (ownerId != null && victim instanceof Player && ownerId.equals((player = (Player)victim).getUniqueId())) {
                event.setCancelled();
            } else if (this.isActiveCompanion(victim)) {
                event.setCancelled();
            }
            return;
        }
        if (event.isCancelled()) {
            return;
        }
        if (this.isActiveCompanion(victim) && damager instanceof EntityLiving && (attacker = (EntityLiving)damager) != victim && this.isHostileMob(attacker)) {
            String species = this.getCompanionSpecies(victim);
            int vitality = this.getCompanionStat(victim, "vitality", 20);
            int defense = this.getCompanionStat(victim, "defense", 2);
            double reduction = Math.min(0.25, (double)Math.max(0, vitality) * 0.0025) + Math.min(0.45, (double)Math.max(0, defense) * 0.004);
            reduction += (switch (species) {
                case "turtle" -> 0.35;
                case "polarbear", "polar_bear" -> 0.25;
                case "panda" -> 0.15;
                default -> 0.0;
            });
            reduction = Math.min(0.7, reduction);
            event.setDamage((float)((double)event.getDamage() * (1.0 - reduction)));
            this.dodgeCompanion(victim, attacker);
        }
        if (victim instanceof Player) {
            EntityLiving living;
            Player owner = (Player)victim;
            if (!(damager instanceof EntityLiving) || !this.isActiveCompanion((Entity)(living = (EntityLiving)damager))) {
                this.defendOwner(owner, damager);
            }
        }
    }

    private void dodgeCompanion(Entity companion, EntityLiving attacker) {
        EntityLiving pet;
        if (!(companion instanceof EntityLiving) || (pet = (EntityLiving)companion).isClosed() || attacker.isClosed() || pet.getLevel() != attacker.getLevel()) {
            return;
        }
        for (Map.Entry<UUID, Map<Integer, Entity>> ownerEntry : this.activeCompanions.entrySet()) {
            for (Map.Entry<Integer, Entity> petEntry : ownerEntry.getValue().entrySet()) {
                String species;
                if (petEntry.getValue() != companion) continue;
                String cooldownKey = String.valueOf(ownerEntry.getKey()) + ":dodge:" + String.valueOf(petEntry.getKey());
                long now = System.currentTimeMillis();
                if (now < this.companionAttackCooldowns.getOrDefault(cooldownKey, 0L)) {
                    return;
                }
                String beastId = "";
                Player owner = null;
                for (Player online : this.getServer().getOnlinePlayers().values()) {
                    if (!online.getUniqueId().equals(ownerEntry.getKey())) continue;
                    owner = online;
                    break;
                }
                if (owner != null) {
                    beastId = this.data.getString(this.playerPath(owner) + ".team." + String.valueOf(petEntry.getKey()), "");
                }
                double step = switch (species = owner != null && !beastId.isEmpty() && this.hasBeast(owner, beastId) ? this.data.getString(this.beastPath(owner, beastId) + ".species", "wolf").toLowerCase(Locale.ROOT) : "wolf") {
                    case "rabbit" -> 0.88;
                    case "fox", "ocelot", "parrot" -> 0.72;
                    case "wolf", "bee" -> 0.62;
                    case "turtle", "panda", "polar_bear", "polarbear" -> 0.22;
                    default -> 0.42;
                };
                double dx = pet.x - attacker.x;
                double dz = pet.z - attacker.z;
                double length = Math.sqrt(dx * dx + dz * dz);
                if (length < 0.001) {
                    dx = 1.0;
                    dz = 0.0;
                    length = 1.0;
                }
                pet.move(dx / length * step, 0.08, dz / length * step);
                pet.updateMovement();
                this.companionAttackCooldowns.put(cooldownKey, now + (species.equals("rabbit") || species.equals("fox") ? 650L : 900L));
                return;
            }
        }
    }

    private UUID getCompanionOwnerId(Entity companion) {
        for (Map.Entry<UUID, Map<Integer, Entity>> entry : this.activeCompanions.entrySet()) {
            if (!entry.getValue().containsValue(companion)) continue;
            return entry.getKey();
        }
        return null;
    }

    private void defendOwner(Player owner, Entity attacker) {
        EntityLiving target;
        if (!(attacker instanceof EntityLiving) || (target = (EntityLiving)attacker).isClosed()) {
            return;
        }
        Map<Integer, Entity> companions = this.activeCompanions.get(owner.getUniqueId());
        if (companions == null || companions.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Map.Entry<Integer, Entity> entry : companions.entrySet()) {
            String beastId;
            String cooldownKey;
            int slot = entry.getKey();
            Entity pet = entry.getValue();
            if (!(pet instanceof EntityLiving) || pet.isClosed() || pet == target || pet.getLevel() != target.getLevel() || this.isActiveCompanion((Entity)target) || pet.distanceSquared((Vector3)target) > 144.0 || now < this.companionAttackCooldowns.getOrDefault(cooldownKey = String.valueOf(owner.getUniqueId()) + ":defend:" + slot, 0L) || (beastId = this.data.getString(this.playerPath(owner) + ".team." + slot, "")).isEmpty() || !this.hasBeast(owner, beastId)) continue;
            String base = this.beastPath(owner, beastId);
            double damage = Math.max(1.0, Math.min(30.0, (double)this.stat(base, "power", 5) * 0.35));
            this.companionAttackCooldowns.put(cooldownKey, now + 1200L);
            target.attack((EntityDamageEvent)new EntityDamageByEntityEvent(pet, (Entity)target, EntityDamageEvent.DamageCause.ENTITY_ATTACK, (float)damage));
        }
    }

    private void renderPlayerAura(Player player, Map<Integer, Entity> companions) {
        String auraPath = this.playerPath(player) + ".aura";
        if (!this.getConfig().getBoolean("player-aura", true) || !this.data.getBoolean(auraPath + ".enabled", true) || player.isSneaking()) {
            return;
        }
        int tier = this.data.getInt(auraPath + ".tier", -1);
        if (tier < 0) {
            for (Map.Entry<Integer, Entity> entry : companions.entrySet()) {
                String beastId;
                Entity pet = entry.getValue();
                if (pet == null || pet.isClosed() || (beastId = this.data.getString(this.playerPath(player) + ".team." + String.valueOf(entry.getKey()), "")).isEmpty() || !this.hasBeast(player, beastId)) continue;
                String rarity = this.data.getString(this.beastPath(player, beastId) + ".rarity", "common").toLowerCase(Locale.ROOT);
                tier = Math.max(tier, this.rarityIndex(rarity));
            }
        }
        if (tier < 0) {
            return;
        }
        String style = this.data.getString(auraPath + ".style", "classic");
        if ("sigils".equalsIgnoreCase(style) && RarityAuras.sendCustom(player.getLevel(), player.x, player.y, player.z, tier)) {
            return;
        }
        RarityAuras.render(player.getLevel(), player.x, player.y, player.z, tier, (double)this.companionAuraTicks * 0.35);
    }

    private void tickCompanions() {
        boolean auraTick = ++this.companionAuraTicks % 4 == 0;
        for (Player player : this.getServer().getOnlinePlayers().values()) {
            Map<Integer, Entity> companions = this.activeCompanions.get(player.getUniqueId());
            if (companions == null) {
                companions = Map.of();
            }
            this.renderPlayerAura(player, companions);
            if (companions.isEmpty()) continue;
            for (Map.Entry<Integer, Entity> entry : companions.entrySet()) {
                double hoverHeight;
                String beastId;
                Entity pet = entry.getValue();
                if (pet == null || pet.isClosed()) continue;
                if (auraTick && !(beastId = this.data.getString(this.playerPath(player) + ".team." + String.valueOf(entry.getKey()), "")).isEmpty() && this.hasBeast(player, beastId)) {
                    this.spawnRarityAura(pet, this.data.getString(this.beastPath(player, beastId) + ".rarity", "common"));
                }
                this.calmCompanion(pet, player);
                beastId = this.data.getString(this.playerPath(player) + ".team." + String.valueOf(entry.getKey()), "");
                boolean fighting = false;
                if (!beastId.isEmpty() && this.hasBeast(player, beastId) && pet instanceof EntityLiving) {
                    EntityLiving livingPet = (EntityLiving)pet;
                    fighting = this.runCompanionAI(player, entry.getKey(), livingPet, beastId);
                }
                String companionSpecies = beastId.isEmpty() || !this.hasBeast(player, beastId) ? "wolf" : this.data.getString(this.beastPath(player, beastId) + ".species", "wolf").toLowerCase(Locale.ROOT);
                boolean dragon = companionSpecies.equals("dragon");
                double d = hoverHeight = dragon ? 1.15 : 0.0;
                if (pet.getLevel() != player.getLevel()) {
                    pet.teleport(player.add(this.companionOffsetX(entry.getKey()), hoverHeight, this.companionOffsetZ(entry.getKey())));
                    continue;
                }
                if (fighting) continue;
                Location target = player.add(this.companionOffsetX(entry.getKey()), hoverHeight, this.companionOffsetZ(entry.getKey()));
                double dx = target.x - pet.x;
                double dy = target.y - pet.y;
                double dz = target.z - pet.z;
                double distanceSquared = dx * dx + dy * dy + dz * dz;
                if (distanceSquared > 144.0 || Math.abs(dy) > 6.0) {
                    pet.teleport((Vector3)target);
                    continue;
                }
                if (!(distanceSquared > 4.0)) continue;
                double distance = Math.sqrt(distanceSquared);
                double step = Math.min(dragon ? 0.78 : 0.62, distance - 2.0);
                pet.move(dx / distance * step, dy / distance * step, dz / distance * step);
                pet.updateMovement();
            }
        }
    }

    private boolean runCompanionAI(Player owner, int slot, EntityLiving pet, String beastId) {
        double attackRange;
        if (pet.isClosed() || pet.getLevel() != owner.getLevel()) {
            return false;
        }
        String base = this.beastPath(owner, beastId);
        String species = this.data.getString(base + ".species", "wolf").toLowerCase(Locale.ROOT);
        double searchRadius = species.equals("parrot") ? 14.0 : 10.0;
        EntityLiving target = null;
        double nearestDistance = searchRadius * searchRadius;
        int enemiesNearby = 0;
        for (Entity entity : pet.getLevel().getNearbyEntities(pet.getBoundingBox().grow(searchRadius, 6.0, searchRadius), (Entity)pet)) {
            double distance;
            EntityLiving living;
            if (!(entity instanceof EntityLiving) || (living = (EntityLiving)entity) == pet || living.isClosed() || living instanceof Player || this.isActiveCompanion((Entity)living) || !this.isHostileMob(living) || (distance = pet.distanceSquared((Vector3)living)) > searchRadius * searchRadius) continue;
            ++enemiesNearby;
            if (!(distance < nearestDistance)) continue;
            nearestDistance = distance;
            target = living;
        }
        EntityLiving focused = this.ownerFocusTargets.get(owner.getUniqueId());
        if (focused != null && (focused.isClosed() || focused.getLevel() != pet.getLevel() || !this.isHostileMob(focused))) {
            this.ownerFocusTargets.remove(owner.getUniqueId());
            focused = null;
        }
        if (focused != null && pet.distanceSquared((Vector3)focused) <= 196.0) {
            target = focused;
            nearestDistance = pet.distanceSquared((Vector3)focused);
        }
        if (target == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        String attackKey = String.valueOf(owner.getUniqueId()) + ":ai:" + slot;
        long attackReady = this.companionAttackCooldowns.getOrDefault(attackKey, 0L);
        attackRange = switch (species) {
            case "bee", "dolphin", "parrot" -> 3.2;
            case "dragon" -> 4.8;
            case "turtle", "panda", "polarbear", "polar_bear", "horse" -> 2.6;
            default -> 2.2;
        };
        if (nearestDistance > attackRange * attackRange) {
            double distance = Math.sqrt(nearestDistance);
            double speciesSpeed = switch (species) {
                case "fox", "rabbit", "dolphin" -> 1.35;
                case "horse" -> 1.45;
                case "parrot" -> 1.2;
                case "dragon" -> 1.12;
                case "turtle", "panda", "polarbear", "polar_bear" -> 0.78;
                default -> 1.0;
            };
            double step = Math.min((species.equals("horse") || species.equals("wolf") ? 0.78 : 0.62) * speciesSpeed, Math.max(0.12, distance - attackRange));
            pet.move((target.x - pet.x) / distance * step, (target.y - pet.y) / distance * step, (target.z - pet.z) / distance * step);
            pet.updateMovement();
        } else if (now >= attackReady) {
            double power = this.stat(base, "power", 5);
            double multiplier = switch (species) {
                case "wolf" -> 0.5;
                case "bee" -> 0.46;
                case "horse" -> 0.58;
                case "polar_bear", "polarbear" -> 0.58;
                case "panda" -> 0.6;
                case "ocelot", "cat" -> 0.46;
                case "fox" -> 0.4;
                case "rabbit" -> 0.3;
                case "parrot" -> 0.36;
                case "dragon" -> 0.82;
                case "dolphin" -> 0.4;
                case "axolotl" -> 0.42;
                case "turtle" -> 0.4;
                default -> 0.35;
            };
            float damage = (float)Math.max(1.0, Math.min(24.0, power * multiplier));
            this.gainBeastXp(owner, beastId, 10);
            target.attack((EntityDamageEvent)new EntityDamageByEntityEvent((Entity)pet, (Entity)target, EntityDamageEvent.DamageCause.ENTITY_ATTACK, damage));
            this.triggerSpeciesCombatSkill(owner, slot, pet, target, species, power, now);
            long delay = switch (species) {
                case "cat", "ocelot", "fox", "rabbit" -> 820L;
                case "bee" -> 900L;
                case "panda", "polar_bear", "polarbear", "horse" -> 1350L;
                default -> 1100L;
            };
            this.companionAttackCooldowns.put(attackKey, now + delay);
        }
        int clusteredEnemies = 0;
        for (Entity entity : target.getLevel().getNearbyEntities(target.getBoundingBox().grow(5.0, 4.0, 5.0), (Entity)target)) {
            EntityLiving living;
            if (!(entity instanceof EntityLiving) || (living = (EntityLiving)entity) == target || living.isClosed() || living instanceof Player || this.isActiveCompanion((Entity)living) || !this.isHostileMob(living) || !(target.distanceSquared((Vector3)living) <= 25.0)) continue;
            ++clusteredEnemies;
        }
        String rarity = this.data.getString(base + ".rarity", "common").toLowerCase(Locale.ROOT);
        boolean highRarity = List.of("epic", "legendary", "mythic", "ancient", "divine", "forbidden", "absolute").contains(rarity);
        boolean groupFight = clusteredEnemies >= 2;
        boolean closeDanger = nearestDistance <= 2.25 && highRarity;
        String ultimateKey = String.valueOf(owner.getUniqueId()) + ":" + slot;
        long teamDecisionReady = this.teamUltimateDecisionCooldowns.getOrDefault(owner.getUniqueId(), 0L);
        if ((groupFight || closeDanger) && now >= teamDecisionReady && now >= this.ultimateCooldowns.getOrDefault(ultimateKey, 0L)) {
            this.teamUltimateDecisionCooldowns.put(owner.getUniqueId(), now + 5000L);
            this.useUltimate(owner, slot);
        }
        return true;
    }

    private void triggerSpeciesCombatSkill(Player owner, int slot, EntityLiving pet, EntityLiving target, String species, double power, long now) {
        int[] nArray;
        String key = String.valueOf(owner.getUniqueId()) + ":skill:" + slot;
        if (now < this.companionAttackCooldowns.getOrDefault(key, 0L) || ThreadLocalRandom.current().nextDouble() > 0.22) {
            return;
        }
        double bonusMultiplier = switch (species) {
            case "wolf" -> 0.85;
            case "fox" -> 0.7;
            case "rabbit" -> 0.55;
            case "cat", "ocelot" -> 0.75;
            case "bee" -> 0.8;
            case "axolotl" -> 0.72;
            case "horse" -> 1.0;
            case "panda" -> 0.95;
            case "polarbear", "polar_bear" -> 1.05;
            case "turtle" -> 0.65;
            case "dolphin" -> 0.7;
            case "parrot" -> 0.62;
            default -> 0.6;
        };
        float bonusDamage = (float)Math.max(2.0, Math.min(32.0, power * bonusMultiplier));
        target.attack((EntityDamageEvent)new EntityDamageByEntityEvent((Entity)pet, (Entity)target, EntityDamageEvent.DamageCause.MAGIC, bonusDamage));
        if (species.equals("dragon")) {
            double dz;
            double sx = pet.x;
            double sy = pet.y + (double)pet.getHeight() * 0.58;
            double sz = pet.z;
            double dx = target.x - sx;
            double dy = target.y + (double)target.getHeight() * 0.55 - sy;
            double length = Math.sqrt(dx * dx + dy * dy + (dz = target.z - sz) * dz);
            if (length < 0.001) {
                length = 0.001;
            }
            dx /= length;
            dy /= length;
            double px = -(dz /= length);
            double py = 0.0;
            double pz = dx;
            double plen = Math.sqrt(px * px + pz * pz);
            if (plen < 0.001) {
                px = 1.0;
                pz = 0.0;
                plen = 1.0;
            }
            double qx = dy * (pz /= plen);
            double qy = dz * (px /= plen) - dx * pz;
            double qz = -dy * px;
            double muzzleX = sx + dx * 0.38;
            double muzzleY = sy + dy * 0.38;
            double muzzleZ = sz + dz * 0.38;
            Vector3 muzzleCore = new Vector3(muzzleX, muzzleY, muzzleZ);
            pet.getLevel().addParticle((Particle)new FlameParticle(muzzleCore));
            pet.getLevel().addParticle((Particle)new DustParticle(muzzleCore, 255, 225, 85));
            for (int spark = 0; spark < 8; ++spark) {
                double angle = Math.PI * 2 * (double)spark / 8.0;
                double spread = 0.2 + (double)(spark % 2) * 0.08;
                Vector3 ember = new Vector3(muzzleX + (px * Math.cos(angle) + qx * Math.sin(angle)) * spread, muzzleY + (py * Math.cos(angle) + qy * Math.sin(angle)) * spread, muzzleZ + (pz * Math.cos(angle) + qz * Math.sin(angle)) * spread);
                pet.getLevel().addParticle((Particle)new FlameParticle(ember));
                if (spark % 2 != 0) continue;
                pet.getLevel().addParticle((Particle)new DustParticle(ember, 255, 115, 24));
            }
            double breathLength = Math.min(8.0, Math.max(4.0, length + 1.5));
            for (int segment = 1; segment <= 9; ++segment) {
                double along = breathLength * (double)segment / 9.0;
                double radius = 0.22 + along * 0.13;
                double cx = sx + dx * along;
                double cy = sy + dy * along;
                double cz = sz + dz * along;
                int motes = 4 + segment / 2;
                for (int mote = 0; mote < motes; ++mote) {
                    double angle = Math.PI * 2 * (double)mote / (double)motes + (double)segment * 0.31;
                    double spread = radius * (0.35 + (double)(mote % 3) * 0.22);
                    Vector3 point = new Vector3(cx + (px * Math.cos(angle) + qx * Math.sin(angle)) * spread, cy + (py * Math.cos(angle) + qy * Math.sin(angle)) * spread, cz + (pz * Math.cos(angle) + qz * Math.sin(angle)) * spread);
                    pet.getLevel().addParticle((Particle)new FlameParticle(point));
                    if (mote % 2 != 0) continue;
                    pet.getLevel().addParticle((Particle)new DustParticle(point, 255, 95 + segment * 15, 18));
                }
            }
            for (Entity entity : pet.getLevel().getNearbyEntities(pet.getBoundingBox().grow(breathLength, 5.0, breathLength), (Entity)pet)) {
                double coneRadius;
                double sideZ;
                double sideY;
                double sideX;
                double rz;
                double ry;
                double rx;
                double along;
                EntityLiving splash;
                if (!(entity instanceof EntityLiving) || (splash = (EntityLiving)entity) == pet || splash == target || splash.isClosed() || splash instanceof Player || this.isActiveCompanion((Entity)splash) || !this.isHostileMob(splash) || (along = (rx = splash.x + (double)splash.getWidth() * 0.5 - sx) * dx + (ry = splash.y + (double)splash.getHeight() * 0.5 - sy) * dy + (rz = splash.z + (double)splash.getWidth() * 0.5 - sz) * dz) < 0.8 || along > breathLength || (sideX = rx - dx * along) * sideX + (sideY = ry - dy * along) * sideY + (sideZ = rz - dz * along) * sideZ > (coneRadius = 0.45 + along * 0.17) * coneRadius) continue;
                splash.attack((EntityDamageEvent)new EntityDamageByEntityEvent((Entity)pet, (Entity)splash, EntityDamageEvent.DamageCause.MAGIC, Math.max(1.0f, bonusDamage * 0.55f)));
            }
        }
        this.applySpeciesSkillMotion(pet, target, species);
        switch (species) {
            case "wolf": {
                int[] nArray2 = new int[3];
                nArray2[0] = 115;
                nArray2[1] = 205;
                nArray = nArray2;
                nArray2[2] = 255;
                break;
            }
            case "fox": {
                int[] nArray3 = new int[3];
                nArray3[0] = 255;
                nArray3[1] = 125;
                nArray = nArray3;
                nArray3[2] = 45;
                break;
            }
            case "rabbit": {
                int[] nArray4 = new int[3];
                nArray4[0] = 245;
                nArray4[1] = 175;
                nArray = nArray4;
                nArray4[2] = 220;
                break;
            }
            case "cat": 
            case "ocelot": {
                int[] nArray5 = new int[3];
                nArray5[0] = 205;
                nArray5[1] = 145;
                nArray = nArray5;
                nArray5[2] = 255;
                break;
            }
            case "bee": {
                int[] nArray6 = new int[3];
                nArray6[0] = 255;
                nArray6[1] = 220;
                nArray = nArray6;
                nArray6[2] = 55;
                break;
            }
            case "axolotl": 
            case "dolphin": {
                int[] nArray7 = new int[3];
                nArray7[0] = 80;
                nArray7[1] = 200;
                nArray = nArray7;
                nArray7[2] = 220;
                break;
            }
            case "horse": {
                int[] nArray8 = new int[3];
                nArray8[0] = 255;
                nArray8[1] = 190;
                nArray = nArray8;
                nArray8[2] = 80;
                break;
            }
            case "panda": {
                int[] nArray9 = new int[3];
                nArray9[0] = 225;
                nArray9[1] = 235;
                nArray = nArray9;
                nArray9[2] = 245;
                break;
            }
            case "polarbear": 
            case "polar_bear": {
                int[] nArray10 = new int[3];
                nArray10[0] = 175;
                nArray10[1] = 225;
                nArray = nArray10;
                nArray10[2] = 255;
                break;
            }
            case "turtle": {
                int[] nArray11 = new int[3];
                nArray11[0] = 105;
                nArray11[1] = 205;
                nArray = nArray11;
                nArray11[2] = 125;
                break;
            }
            case "parrot": {
                int[] nArray12 = new int[3];
                nArray12[0] = 235;
                nArray12[1] = 95;
                nArray = nArray12;
                nArray12[2] = 155;
                break;
            }
            case "dragon": {
                int[] nArray13 = new int[3];
                nArray13[0] = 255;
                nArray13[1] = 105;
                nArray = nArray13;
                nArray13[2] = 35;
                break;
            }
            default: {
                int[] nArray14 = new int[3];
                nArray14[0] = 190;
                nArray14[1] = 150;
                nArray = nArray14;
                nArray14[2] = 255;
            }
        }
        int[] rgb = nArray;
        Vector3 effectPoint = new Vector3(target.x, target.y + 1.0, target.z);
        for (int i = 0; i < 6; ++i) {
            double angle = Math.PI * 2 * (double)i / 6.0;
            Vector3 point = new Vector3(effectPoint.x + Math.cos(angle) * 0.45, effectPoint.y + (double)(i % 2) * 0.18, effectPoint.z + Math.sin(angle) * 0.45);
            target.getLevel().addParticle((Particle)new DustParticle(point, rgb[0], rgb[1], rgb[2]));
        }
        this.companionAttackCooldowns.put(key, now + (species.equals("dragon") ? 9000L : 7000L));
    }

    private void applySpeciesSkillMotion(EntityLiving pet, EntityLiving target, String species) {
        double dx = target.x - pet.x;
        double dz = target.z - pet.z;
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 0.001) {
            dx = 1.0;
            dz = 0.0;
            length = 1.0;
        }
        double nx = dx / length;
        double nz = dz / length;
        double vx = 0.0;
        double vz = 0.0;
        double vy = 0.12;
        switch (species) {
            case "wolf": {
                vx = nx * 0.42;
                vz = nz * 0.42;
                vy = 0.16;
                break;
            }
            case "fox": {
                vx = -nz * 0.34;
                vz = nx * 0.34;
                vy = 0.12;
                break;
            }
            case "rabbit": {
                vx = nx * 0.12;
                vz = nz * 0.12;
                vy = 0.48;
                break;
            }
            case "cat": 
            case "ocelot": {
                vx = nx * 0.24;
                vz = nz * 0.24;
                vy = 0.1;
                break;
            }
            case "bee": {
                vx = nx * 0.08;
                vz = nz * 0.08;
                vy = 0.34;
                break;
            }
            case "axolotl": {
                vx = nx * 0.32;
                vz = nz * 0.32;
                vy = 0.2;
                break;
            }
            case "horse": {
                vx = nx * 0.72;
                vz = nz * 0.72;
                vy = 0.24;
                break;
            }
            case "panda": {
                vx = nx * 0.52;
                vz = nz * 0.52;
                vy = 0.14;
                break;
            }
            case "polarbear": 
            case "polar_bear": {
                vx = nx * 0.82;
                vz = nz * 0.82;
                vy = 0.28;
                break;
            }
            case "turtle": {
                vx = nx * 0.38;
                vz = nz * 0.38;
                vy = 0.3;
                break;
            }
            case "dolphin": {
                vx = nx * 0.58;
                vz = nz * 0.58;
                vy = 0.18;
                break;
            }
            case "dragon": {
                vx = nx * 0.26;
                vz = nz * 0.26;
                vy = 0.18;
                break;
            }
            case "parrot": {
                vx = nx * 0.18;
                vz = nz * 0.18;
                vy = 0.26;
                break;
            }
            default: {
                return;
            }
        }
        target.setMotion(new Vector3(vx, vy, vz));
    }

    private String getCompanionDataPath(Entity companion) {
        for (Map.Entry<UUID, Map<Integer, Entity>> ownerEntry : this.activeCompanions.entrySet()) {
            for (Map.Entry<Integer, Entity> petEntry : ownerEntry.getValue().entrySet()) {
                if (petEntry.getValue() != companion) continue;
                String ownerPath = "players." + String.valueOf(ownerEntry.getKey());
                String id = this.data.getString(ownerPath + ".team." + String.valueOf(petEntry.getKey()), "");
                if (id.isEmpty()) {
                    return "";
                }
                String base = ownerPath + ".collection." + id;
                return this.data.exists(base + ".species") ? base : "";
            }
        }
        return "";
    }

    private String getCompanionSpecies(Entity companion) {
        String base = this.getCompanionDataPath(companion);
        return base.isEmpty() ? "" : this.data.getString(base + ".species", "").toLowerCase(Locale.ROOT);
    }

    private int getCompanionStat(Entity companion, String key, int fallback) {
        String base = this.getCompanionDataPath(companion);
        return base.isEmpty() ? fallback : this.stat(base, key, fallback);
    }

    private String speciesSkillName(String species) {
        return switch (species.toLowerCase(Locale.ROOT)) {
            case "wolf" -> "\u0420\u0430\u0437\u0440\u044b\u0432 \u0441\u0442\u0430\u0438";
            case "fox" -> "\u041e\u0433\u043d\u0435\u043d\u043d\u044b\u0439 \u0444\u0438\u043d\u0442";
            case "rabbit" -> "\u041b\u0443\u043d\u043d\u044b\u0439 \u0443\u0434\u0430\u0440";
            case "cat", "ocelot" -> "\u0422\u0435\u043d\u0435\u0432\u043e\u0439 \u043a\u043e\u0433\u043e\u0442\u044c";
            case "bee" -> "\u041f\u0440\u043e\u043d\u0437\u0430\u044e\u0449\u0435\u0435 \u0436\u0430\u043b\u043e";
            case "axolotl" -> "\u041f\u0440\u0438\u043b\u0438\u0432\u043d\u044b\u0439 \u0438\u043c\u043f\u0443\u043b\u044c\u0441";
            case "horse" -> "\u0413\u0440\u043e\u043c\u043e\u0432\u043e\u0439 \u043d\u0430\u0442\u0438\u0441\u043a";
            case "panda" -> "\u041d\u0435\u0444\u0440\u0438\u0442\u043e\u0432\u044b\u0439 \u043a\u0443\u043b\u0430\u043a";
            case "polarbear", "polar_bear" -> "\u041b\u0435\u0434\u044f\u043d\u0430\u044f \u0441\u043e\u043a\u0440\u0443\u0448\u0438\u0442\u0435\u043b\u044c\u043d\u0430\u044f \u0430\u0442\u0430\u043a\u0430";
            case "turtle" -> "\u0412\u0437\u0440\u044b\u0432 \u043f\u0430\u043d\u0446\u0438\u0440\u044f";
            case "dolphin" -> "\u041c\u043e\u0440\u0441\u043a\u043e\u0439 \u0440\u044b\u0432\u043e\u043a";
            case "parrot" -> "\u0428\u043a\u0432\u0430\u043b \u043f\u0435\u0440\u044c\u0435\u0432";
            case "dragon" -> "\u041f\u043b\u0430\u043c\u0435\u043d\u043d\u043e\u0435 \u0434\u044b\u0445\u0430\u043d\u0438\u0435";
            default -> "\u041e\u0441\u043e\u0431\u044b\u0439 \u0443\u0434\u0430\u0440";
        };
    }

    private String speciesSkillDescription(String species) {
        return switch (species.toLowerCase(Locale.ROOT)) {
            case "wolf" -> "\u00a77\u0421\u0438\u043b\u044c\u043d\u044b\u0439 \u0443\u0434\u0430\u0440 \u0441\u0442\u0430\u0438 \u043e\u0442\u0442\u0430\u043b\u043a\u0438\u0432\u0430\u0435\u0442 \u0446\u0435\u043b\u044c. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "fox" -> "\u00a77\u0411\u043e\u043a\u043e\u0432\u043e\u0439 \u0444\u0438\u043d\u0442 \u0441\u0431\u0438\u0432\u0430\u0435\u0442 \u0446\u0435\u043b\u044c \u0441 \u043f\u043e\u0437\u0438\u0446\u0438\u0438. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "rabbit" -> "\u00a77\u041b\u0443\u043d\u043d\u044b\u0439 \u043f\u0440\u044b\u0436\u043e\u043a \u043f\u043e\u0434\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u0435\u0442 \u0432\u0440\u0430\u0433\u0430 \u0432\u0432\u0435\u0440\u0445. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "cat", "ocelot" -> "\u00a77\u0422\u0435\u043d\u0435\u0432\u043e\u0439 \u043a\u043e\u0433\u043e\u0442\u044c \u0441\u043b\u0435\u0433\u043a\u0430 \u043e\u0442\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u0435\u0442 \u0432\u0440\u0430\u0433\u0430. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "bee" -> "\u00a77\u0416\u0430\u043b\u043e \u043f\u0440\u0438\u043f\u043e\u0434\u043d\u0438\u043c\u0430\u0435\u0442 \u0446\u0435\u043b\u044c \u043a\u043e\u0440\u043e\u0442\u043a\u0438\u043c \u0438\u043c\u043f\u0443\u043b\u044c\u0441\u043e\u043c. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "axolotl" -> "\u00a77\u041f\u0440\u0438\u043b\u0438\u0432\u043d\u044b\u0439 \u0438\u043c\u043f\u0443\u043b\u044c\u0441 \u043e\u0442\u0442\u0430\u043b\u043a\u0438\u0432\u0430\u0435\u0442 \u043f\u0440\u043e\u0442\u0438\u0432\u043d\u0438\u043a\u0430. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "horse" -> "\u00a77\u0413\u0440\u043e\u043c\u043e\u0432\u043e\u0439 \u043d\u0430\u0442\u0438\u0441\u043a \u043c\u043e\u0449\u043d\u043e \u043e\u0442\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u0435\u0442 \u0446\u0435\u043b\u044c. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "panda" -> "\u00a77\u041d\u0435\u0444\u0440\u0438\u0442\u043e\u0432\u044b\u0439 \u043a\u0443\u043b\u0430\u043a \u0441\u0431\u0438\u0432\u0430\u0435\u0442 \u0432\u0440\u0430\u0433\u0430 \u0441 \u043d\u043e\u0433. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "polarbear", "polar_bear" -> "\u00a77\u041b\u0435\u0434\u044f\u043d\u043e\u0439 \u0443\u0434\u0430\u0440 \u043d\u0430\u043d\u043e\u0441\u0438\u0442 \u0441\u0430\u043c\u044b\u0439 \u0441\u0438\u043b\u044c\u043d\u044b\u0439 \u0442\u043e\u043b\u0447\u043e\u043a. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "turtle" -> "\u00a77\u0412\u0437\u0440\u044b\u0432 \u043f\u0430\u043d\u0446\u0438\u0440\u044f \u043f\u043e\u0434\u0431\u0440\u0430\u0441\u044b\u0432\u0430\u0435\u0442 \u0438 \u043e\u0442\u0442\u0430\u043b\u043a\u0438\u0432\u0430\u0435\u0442 \u0432\u0440\u0430\u0433\u0430. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "dolphin" -> "\u00a77\u041c\u043e\u0440\u0441\u043a\u043e\u0439 \u0440\u044b\u0432\u043e\u043a \u0440\u0435\u0437\u043a\u043e \u043e\u0442\u0442\u0430\u043b\u043a\u0438\u0432\u0430\u0435\u0442 \u0446\u0435\u043b\u044c. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "parrot" -> "\u00a77\u0428\u043a\u0432\u0430\u043b \u043f\u0435\u0440\u044c\u0435\u0432 \u043f\u0440\u0438\u043f\u043e\u0434\u043d\u0438\u043c\u0430\u0435\u0442 \u043f\u0440\u043e\u0442\u0438\u0432\u043d\u0438\u043a\u0430. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
            case "dragon" -> "\u00a77\u0412\u044b\u0434\u044b\u0445\u0430\u0435\u0442 \u043e\u0433\u043d\u0435\u043d\u043d\u044b\u0439 \u043f\u043e\u0442\u043e\u043a \u043f\u043e \u0446\u0435\u043b\u0438 \u0438 \u0432\u0440\u0430\u0433\u0430\u043c \u0440\u044f\u0434\u043e\u043c. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 9 \u0441\u0435\u043a.";
            default -> "\u00a77\u041e\u0441\u043e\u0431\u044b\u0439 \u0443\u0434\u0430\u0440 \u043e\u0442\u0442\u0430\u043b\u043a\u0438\u0432\u0430\u0435\u0442 \u0446\u0435\u043b\u044c. \u0428\u0430\u043d\u0441 22%, \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 7 \u0441\u0435\u043a.";
        };
    }

    private String speciesPassiveName(String species) {
        return switch (species.toLowerCase(Locale.ROOT)) {
            case "wolf" -> "\u00a76\u041e\u0445\u043e\u0442\u043d\u0438\u043a \u0441\u0442\u0430\u0438";
            case "fox" -> "\u00a7a\u041b\u043e\u0432\u043a\u0438\u0439 \u0441\u043b\u0435\u0434\u043e\u043f\u044b\u0442";
            case "rabbit" -> "\u00a7a\u041f\u0440\u044b\u0436\u043e\u043a \u0443\u0432\u043e\u0440\u043e\u0442\u0430";
            case "cat", "ocelot" -> "\u00a7e\u0411\u044b\u0441\u0442\u0440\u044b\u0435 \u043a\u043e\u0433\u0442\u0438";
            case "bee" -> "\u00a76\u042f\u0434\u043e\u0432\u0438\u0442\u043e\u0435 \u0436\u0430\u043b\u043e";
            case "axolotl" -> "\u00a7b\u0412\u043e\u0434\u043d\u044b\u0439 \u0431\u043e\u0435\u0446";
            case "horse" -> "\u00a76\u0420\u0430\u0437\u0433\u043e\u043d";
            case "panda" -> "\u00a7f\u0422\u044f\u0436\u0451\u043b\u0430\u044f \u043b\u0430\u043f\u0430";
            case "polarbear", "polar_bear" -> "\u00a7b\u041c\u0435\u0434\u0432\u0435\u0436\u044c\u044f \u043c\u043e\u0449\u044c";
            case "turtle" -> "\u00a72\u041a\u0440\u0435\u043f\u043a\u0438\u0439 \u043f\u0430\u043d\u0446\u0438\u0440\u044c";
            case "dolphin" -> "\u00a7b\u041c\u043e\u0440\u0441\u043a\u043e\u0439 \u0440\u044b\u0432\u043e\u043a";
            case "parrot" -> "\u00a7d\u0414\u043e\u0437\u043e\u0440";
            case "dragon" -> "\u00a76\u0421\u0435\u0440\u0434\u0446\u0435 \u043f\u043b\u0430\u043c\u0435\u043d\u0438";
            default -> "\u00a77\u0418\u043d\u0441\u0442\u0438\u043d\u043a\u0442 \u0437\u0432\u0435\u0440\u044f";
        };
    }

    private String speciesPassiveDescription(String species) {
        return switch (species.toLowerCase(Locale.ROOT)) {
            case "wolf" -> "\u00a77\u0423\u0432\u0435\u043b\u0438\u0447\u0435\u043d\u043d\u044b\u0439 \u0443\u0440\u043e\u043d \u0432 \u0431\u043e\u044e \u0440\u044f\u0434\u043e\u043c \u0441 \u0445\u043e\u0437\u044f\u0438\u043d\u043e\u043c.";
            case "fox" -> "\u00a77\u0411\u044b\u0441\u0442\u0440\u0435\u0435 \u0441\u0431\u043b\u0438\u0436\u0430\u0435\u0442\u0441\u044f \u0441 \u0446\u0435\u043b\u044c\u044e \u0438 \u0447\u0430\u0449\u0435 \u0443\u043a\u043b\u043e\u043d\u044f\u0435\u0442\u0441\u044f.";
            case "rabbit" -> "\u00a77\u0421\u0430\u043c\u044b\u0439 \u0440\u0435\u0437\u043a\u0438\u0439 \u0443\u0432\u043e\u0440\u043e\u0442 \u0438 \u0431\u044b\u0441\u0442\u0440\u043e\u0435 \u0432\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u043b\u0435\u043d\u0438\u0435 \u043c\u0430\u043d\u0451\u0432\u0440\u0430.";
            case "cat", "ocelot" -> "\u00a77\u0411\u044b\u0441\u0442\u0440\u044b\u0435 \u0430\u0442\u0430\u043a\u0438 \u0438 \u043f\u043e\u0432\u044b\u0448\u0435\u043d\u043d\u044b\u0439 \u0443\u0440\u043e\u043d \u043a\u043e\u0433\u0442\u044f\u043c\u0438.";
            case "bee" -> "\u00a77\u0423\u0441\u0438\u043b\u0435\u043d\u043d\u0430\u044f \u0430\u0442\u0430\u043a\u0430 \u0436\u0430\u043b\u043e\u043c.";
            case "axolotl" -> "\u00a77\u0421\u0431\u0430\u043b\u0430\u043d\u0441\u0438\u0440\u043e\u0432\u0430\u043d\u043d\u044b\u0439 \u0431\u043e\u0435\u0446 \u0441 \u0443\u0441\u0438\u043b\u0435\u043d\u043d\u043e\u0439 \u0430\u0442\u0430\u043a\u043e\u0439.";
            case "horse" -> "\u00a77\u0411\u044b\u0441\u0442\u0440\u044b\u0439 \u0440\u0430\u0437\u0433\u043e\u043d \u0438 \u043c\u043e\u0449\u043d\u044b\u0439 \u0443\u0434\u0430\u0440 \u0441 \u043d\u0430\u0441\u043a\u043e\u043a\u0430.";
            case "panda" -> "\u00a77\u041c\u043e\u0449\u043d\u044b\u0439 \u0443\u0434\u0430\u0440, \u043d\u043e \u043c\u0435\u0434\u043b\u0435\u043d\u043d\u0435\u0435 \u0430\u0442\u0430\u043a\u0443\u0435\u0442; \u043f\u043e\u043b\u0443\u0447\u0430\u0435\u0442 \u043c\u0435\u043d\u044c\u0448\u0435 \u0443\u0440\u043e\u043d\u0430.";
            case "polarbear", "polar_bear" -> "\u00a77\u0422\u044f\u0436\u0451\u043b\u044b\u0439 \u0443\u0434\u0430\u0440 \u0438 \u0441\u043d\u0438\u0436\u0435\u043d\u043d\u044b\u0439 \u0432\u0445\u043e\u0434\u044f\u0449\u0438\u0439 \u0443\u0440\u043e\u043d.";
            case "turtle" -> "\u00a77\u041f\u0430\u043d\u0446\u0438\u0440\u044c \u0441\u043d\u0438\u0436\u0430\u0435\u0442 \u0432\u0445\u043e\u0434\u044f\u0449\u0438\u0439 \u0443\u0440\u043e\u043d \u043d\u0430 35%.";
            case "dolphin" -> "\u00a77\u0411\u044b\u0441\u0442\u0440\u043e \u043f\u0435\u0440\u0435\u043c\u0435\u0449\u0430\u0435\u0442\u0441\u044f \u043a \u043f\u0440\u043e\u0442\u0438\u0432\u043d\u0438\u043a\u0443.";
            case "parrot" -> "\u00a77\u0417\u0430\u043c\u0435\u0447\u0430\u0435\u0442 \u0432\u0440\u0430\u0433\u043e\u0432 \u043d\u0430 \u0431\u043e\u043b\u044c\u0448\u0435\u043c \u0440\u0430\u0441\u0441\u0442\u043e\u044f\u043d\u0438\u0438.";
            case "dragon" -> "\u00a77\u0423\u0441\u0438\u043b\u0435\u043d\u043d\u043e\u0435 \u0434\u044b\u0445\u0430\u043d\u0438\u0435 \u0438 \u043f\u043e\u0432\u044b\u0448\u0435\u043d\u043d\u0430\u044f \u0434\u0430\u043b\u044c\u043d\u043e\u0441\u0442\u044c \u0430\u0442\u0430\u043a\u0438.";
            default -> "\u00a77\u041e\u0441\u043e\u0431\u044b\u0439 \u043f\u0440\u0438\u0440\u043e\u0434\u043d\u044b\u0439 \u0438\u043d\u0441\u0442\u0438\u043d\u043a\u0442.";
        };
    }

    private boolean isHostileMob(EntityLiving entity) {
        String[] hostileTypes;
        String cleanName;
        if (entity == null || entity.isClosed() || entity instanceof Player) {
            return false;
        }
        String nameTag = entity.getNameTag();
        if (nameTag != null && ((cleanName = this.stripColors(nameTag)).contains("\u041f\u041e\u0412\u0415\u041b\u0418\u0422\u0415\u041b\u042c \u041f\u041e\u0414\u0417\u0415\u041c\u0415\u041b\u042c\u042f") || cleanName.contains("\u0414\u0420\u0415\u0412\u041d\u0418\u0419 \u0421\u0422\u0420\u0410\u0416") || cleanName.contains("\u0425\u0420\u0410\u041d\u0418\u0422\u0415\u041b\u042c \u0420\u0423\u0418\u041d"))) {
            return true;
        }
        String className = entity.getClass().getName().toLowerCase(Locale.ROOT);
        String simpleName = entity.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        if (className.contains(".monster.") || className.contains(".hostile.")) {
            return true;
        }
        for (String type : hostileTypes = new String[]{"zombie", "husk", "drowned", "skeleton", "stray", "wither_skeleton", "creeper", "spider", "cave_spider", "enderman", "witch", "slime", "magma_cube", "blaze", "ghast", "guardian", "elder_guardian", "phantom", "silverfish", "endermite", "pillager", "vindicator", "evoker", "ravager", "vex", "warden", "wither", "ender_dragon", "zoglin", "hoglin", "piglin_brute"}) {
            if (!simpleName.contains(type)) continue;
            return true;
        }
        return false;
    }

    private void spawnRarityAura(Entity pet, String rarity) {
        int[] nArray;
        switch (rarity.toLowerCase(Locale.ROOT)) {
            case "uncommon": {
                int[] nArray2 = new int[3];
                nArray2[0] = 75;
                nArray2[1] = 220;
                nArray = nArray2;
                nArray2[2] = 105;
                break;
            }
            case "rare": {
                int[] nArray3 = new int[3];
                nArray3[0] = 65;
                nArray3[1] = 210;
                nArray = nArray3;
                nArray3[2] = 245;
                break;
            }
            case "epic": {
                int[] nArray4 = new int[3];
                nArray4[0] = 175;
                nArray4[1] = 85;
                nArray = nArray4;
                nArray4[2] = 235;
                break;
            }
            case "legendary": {
                int[] nArray5 = new int[3];
                nArray5[0] = 255;
                nArray5[1] = 190;
                nArray = nArray5;
                nArray5[2] = 55;
                break;
            }
            case "mythic": {
                int[] nArray6 = new int[3];
                nArray6[0] = 245;
                nArray6[1] = 80;
                nArray = nArray6;
                nArray6[2] = 190;
                break;
            }
            case "ancient": {
                int[] nArray7 = new int[3];
                nArray7[0] = 45;
                nArray7[1] = 190;
                nArray = nArray7;
                nArray7[2] = 175;
                break;
            }
            case "divine": {
                int[] nArray8 = new int[3];
                nArray8[0] = 255;
                nArray8[1] = 235;
                nArray = nArray8;
                nArray8[2] = 145;
                break;
            }
            case "forbidden": {
                int[] nArray9 = new int[3];
                nArray9[0] = 235;
                nArray9[1] = 55;
                nArray = nArray9;
                nArray9[2] = 65;
                break;
            }
            case "absolute": {
                int[] nArray10 = new int[3];
                nArray10[0] = 225;
                nArray10[1] = 245;
                nArray = nArray10;
                nArray10[2] = 255;
                break;
            }
            default: {
                int[] nArray11 = new int[3];
                nArray11[0] = 155;
                nArray11[1] = 155;
                nArray = nArray11;
                nArray11[2] = 165;
            }
        }
        int[] rgb = nArray;
        double y = pet.y + Math.max(0.35, (double)pet.getHeight() * 0.55);
        for (int i = 0; i < 4; ++i) {
            double angle = Math.PI * 2 * (double)i / 4.0;
            Vector3 point = new Vector3(pet.x + Math.cos(angle) * 0.42, y + (i % 2 == 0 ? 0.12 : -0.08), pet.z + Math.sin(angle) * 0.42);
            pet.getLevel().addParticle((Particle)new DustParticle(point, rgb[0], rgb[1], rgb[2]));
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
        String sub;
        if (command.getName().equalsIgnoreCase("beastaura") || command.getName().equalsIgnoreCase("beast-aura")) {
            if (this.requirePlayer(sender)) {
                this.openAuraMenu((Player)sender);
            }
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            if (sender instanceof Player) {
                Player player = (Player)sender;
                this.openMainMenu(player);
            } else {
                this.sendHelp(sender);
            }
            return true;
        }
        switch (sub = args[0].toLowerCase(Locale.ROOT)) {
            case "menu": 
            case "gui": {
                if (!this.requirePlayer(sender)) break;
                this.openMainMenu((Player)sender);
                break;
            }
            case "collection": 
            case "list": {
                if (!this.requirePlayer(sender)) break;
                this.openCollectionMenu((Player)sender);
                break;
            }
            case "aura": 
            case "auras": {
                if (!this.requirePlayer(sender)) break;
                this.openAuraMenu((Player)sender);
                break;
            }
            case "summon": 
            case "call": {
                if (!this.requirePlayer(sender)) break;
                this.summonTeam((Player)sender);
                break;
            }
            case "recall": 
            case "hide": {
                if (!this.requirePlayer(sender)) break;
                this.recallTeam((Player)sender, true);
                break;
            }
            case "ultimate": 
            case "ult": {
                if (!this.requirePlayer(sender)) {
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts ultimate <\u0441\u043b\u043e\u0442 1-3>");
                    break;
                }
                try {
                    this.useUltimate((Player)sender, Integer.parseInt(args[1]));
                }
                catch (NumberFormatException ex) {
                    sender.sendMessage("\u00a7c\u0423\u043a\u0430\u0436\u0438 \u0441\u043b\u043e\u0442 \u043e\u0442 1 \u0434\u043e 3.");
                }
                break;
            }
            case "team": {
                if (!this.requirePlayer(sender)) break;
                if (args.length == 1) {
                    this.openTeamMenu((Player)sender);
                    break;
                }
                if (args.length == 3) {
                    this.setTeamSlot((Player)sender, args[1], args[2]);
                    break;
                }
                sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts team <\u0441\u043b\u043e\u0442 1-3> <ID \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430>");
                break;
            }
            case "train": 
            case "upgrade": 
            case "develop": {
                if (!this.requirePlayer(sender)) {
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts upgrade <ID>");
                    break;
                }
                this.openBeastUpgradeMenu((Player)sender, args[1]);
                break;
            }
            case "info": {
                if (!this.requirePlayer(sender)) {
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts info <ID>");
                    break;
                }
                this.showBeastInfo((Player)sender, args[1]);
                break;
            }
            case "release": {
                if (!this.requirePlayer(sender)) {
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts release <ID>");
                    break;
                }
                this.releaseBeast((Player)sender, args[1]);
                break;
            }
            case "giveorb": {
                if (!this.requireAdmin(sender)) {
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts giveorb <\u0438\u0433\u0440\u043e\u043a> [\u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e]");
                    break;
                }
                this.giveOrb(sender, args);
                break;
            }
            case "eggs": {
                this.showEggCatalog(sender);
                break;
            }
            case "giveeggs": {
                if (!this.requireAdmin(sender)) {
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts giveeggs <\u0438\u0433\u0440\u043e\u043a>");
                    break;
                }
                this.giveEggShowcase(sender, args[1]);
                break;
            }
            case "giveegg": {
                if (!this.requireAdmin(sender)) {
                    return true;
                }
                if (args.length < 4) {
                    sender.sendMessage("\u00a7c\u0418\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043d\u0438\u0435: /beasts giveegg <\u0438\u0433\u0440\u043e\u043a> <\u0432\u0438\u0434|random> <\u0440\u0435\u0434\u043a\u043e\u0441\u0442\u044c>");
                    break;
                }
                this.giveEgg(sender, args);
                break;
            }
            default: {
                this.sendHelp(sender);
            }
        }
        return true;
    }

    @EventHandler
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        Entity target = event.getEntity();
        if (!(target instanceof EntityLiving) || target instanceof Player) {
            return;
        }
        Item hand = player.getInventory().getItemInHand();
        if (hand == null || !ORB_NAME.equals(hand.getCustomName())) {
            return;
        }
        event.setCancelled();
        String species = this.normalizeSpecies(target.getName());
        String rarity = this.rollWildRarity();
        String id = this.addBeast(player, species, rarity, "wild");
        this.consumeOne(player, hand);
        target.close();
        player.sendMessage("\u00a7a\u0422\u044b \u043f\u0440\u0438\u0440\u0443\u0447\u0438\u043b \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e!");
        player.sendMessage("\u00a7f" + this.prettySpecies(species) + " \u00a77[" + this.rarityColor(rarity) + this.rarityName(rarity) + "\u00a77]");
        player.sendMessage("\u00a77ID \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430: \u00a7f" + id + " \u00a78| \u00a77\u041a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044f: \u00a7f" + this.collectionSize(player));
    }

    @EventHandler
    public void onEggUse(PlayerInteractEvent event) {
        if (event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_AIR && event.getAction() != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        Item hand = player.getInventory().getItemInHand();
        if (hand == null || hand.getCustomName() == null || !EGG_NAME.equals(hand.getCustomName()) && !hand.getCustomName().startsWith(EGG_PREFIX)) {
            return;
        }
        String species = "random";
        String rarity = "common";
        String[] lore = hand.getLore();
        if (lore != null) {
            for (String line : lore) {
                String clean = this.stripColors(line).trim();
                if (clean.startsWith("NEXORA_SPECIES:")) {
                    species = clean.substring("NEXORA_SPECIES:".length()).trim();
                }
                if (!clean.startsWith("NEXORA_RARITY:")) continue;
                rarity = clean.substring("NEXORA_RARITY:".length()).trim().toLowerCase(Locale.ROOT);
            }
        }
        if (!this.isRarity(rarity)) {
            rarity = "common";
        }
        if (species.equalsIgnoreCase("random")) {
            species = this.rollEggSpecies(rarity, player);
        }
        event.setCancelled();
        UUID playerId = player.getUniqueId();
        if (this.pendingHatches.contains(playerId)) {
            player.sendMessage("\u00a7e\u0423 \u0442\u0435\u0431\u044f \u0443\u0436\u0435 \u0432\u044b\u043b\u0443\u043f\u043b\u044f\u0435\u0442\u0441\u044f \u044f\u0439\u0446\u043e. \u041f\u043e\u0434\u043e\u0436\u0434\u0438 \u043d\u0435\u043c\u043d\u043e\u0433\u043e.");
            return;
        }
        this.pendingHatches.add(playerId);
        String hatchSpecies = species;
        String hatchRarity = rarity;
        this.consumeOne(player, hand);
        player.sendMessage("\u00a76\u00a7l\u0412\u044b\u043b\u0443\u043f\u043b\u0435\u043d\u0438\u0435 \u043d\u0430\u0447\u0430\u043b\u043e\u0441\u044c!");
        player.sendMessage("\u00a77\u042f\u0439\u0446\u043e \u0437\u0430\u0440\u044f\u0436\u0430\u0435\u0442\u0441\u044f \u043c\u0430\u0433\u0438\u0435\u0439... \u00a7e\u041f\u043e\u0434\u043e\u0436\u0434\u0438 5 \u0441\u0435\u043a\u0443\u043d\u0434.");
        this.getServer().getScheduler().scheduleDelayedTask((Plugin)this, () -> {
            this.pendingHatches.remove(playerId);
            String id = this.addBeast(player, this.normalizeSpecies(hatchSpecies), hatchRarity, "egg");
            if (player.isOnline()) {
                player.sendMessage("\u00a7a\u00a7l\u042f\u0419\u0426\u041e \u0412\u042b\u041b\u0423\u041f\u0418\u041b\u041e\u0421\u042c!");
                player.sendMessage("\u00a7f" + this.prettySpecies(hatchSpecies) + " \u00a77[" + this.rarityColor(hatchRarity) + this.rarityName(hatchRarity) + "\u00a77]");
                player.sendMessage("\u00a77\u041d\u043e\u0432\u043e\u0435 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u0434\u043e\u0431\u0430\u0432\u043b\u0435\u043d\u043e \u0432 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044e. ID: \u00a7f" + id);
                player.sendMessage("\u00a77\u0425\u0430\u0440\u0430\u043a\u0442\u0435\u0440\u0438\u0441\u0442\u0438\u043a\u0438 \u043c\u043e\u0436\u043d\u043e \u043f\u043e\u0441\u043c\u043e\u0442\u0440\u0435\u0442\u044c: \u00a7f/beasts info " + id);
            }
        }, 100);
    }

    private ElementButton iconButton(String text, String texturePath) {
        return new ElementButton(text, new ElementButtonImageData("path", texturePath));
    }

    private void openAuraMenu(Player player) {
        String path = this.playerPath(player) + ".aura";
        boolean enabled = this.data.getBoolean(path + ".enabled", true);
        int selectedTier = this.data.getInt(path + ".tier", -1);
        String style = this.data.getString(path + ".style", "classic");
        String selectedName = selectedTier < 0 ? "\u0410\u0432\u0442\u043e \u00b7 \u043f\u043e \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0438 \u043f\u0438\u0442\u043e\u043c\u0446\u0430" : RARITY_NAMES[Math.max(0, Math.min(9, selectedTier))];
        String styleName = "sigils".equalsIgnoreCase(style) ? "\u00a7d\u041c\u0430\u0433\u0438\u0447\u0435\u0441\u043a\u0438\u0435 \u043a\u0440\u0443\u0433\u0438" : "\u00a7b\u041a\u043b\u0430\u0441\u0441\u0438\u0447\u0435\u0441\u043a\u0438\u0435";
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u2727 \u0410\u0423\u0420\u042b NEXORA", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044e \u0430\u0443\u0440 \u0434\u043b\u044f \u0441\u0432\u043e\u0435\u0433\u043e \u043f\u0435\u0440\u0441\u043e\u043d\u0430\u0436\u0430.\n\n\u00a7f\u0421\u0442\u0430\u0442\u0443\u0441: " + (enabled ? "\u00a7a\u0412\u041a\u041b\u042e\u0427\u0415\u041d\u0410" : "\u00a7c\u0412\u042b\u041a\u041b\u042e\u0427\u0415\u041d\u0410") + "\n\u00a7f\u041a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044f: " + styleName + "\n\u00a7f\u042d\u0444\u0444\u0435\u043a\u0442: \u00a7d" + selectedName + "\n\n\u00a78\u0412\u044b\u0431\u043e\u0440 \u0441\u043e\u0445\u0440\u0430\u043d\u044f\u0435\u0442\u0441\u044f \u043f\u043e\u0441\u043b\u0435 \u0432\u044b\u0445\u043e\u0434\u0430 \u0441 \u0441\u0435\u0440\u0432\u0435\u0440\u0430.");
        form.addButton(new ElementButton((enabled ? "\u00a7c\u2715 \u0412\u042b\u041a\u041b\u042e\u0427\u0418\u0422\u042c \u0410\u0423\u0420\u0423" : "\u00a7a\u2726 \u0412\u041a\u041b\u042e\u0427\u0418\u0422\u042c \u0410\u0423\u0420\u0423") + "\n\u00a78\u041f\u0435\u0440\u0435\u043a\u043b\u044e\u0447\u0438\u0442\u044c \u043e\u0442\u043e\u0431\u0440\u0430\u0436\u0435\u043d\u0438\u0435"));
        form.addButton(new ElementButton("\u00a7l\u00a7d\u2727 \u041c\u0410\u0413\u0418\u0427\u0415\u0421\u041a\u0418\u0415 \u041a\u0420\u0423\u0413\u0418\n\u00a78\u0420\u0443\u043d\u0438\u0447\u0435\u0441\u043a\u0438\u0435 \u043a\u0440\u0443\u0433\u0438 \u0438 \u0441\u0438\u044f\u044e\u0449\u0438\u0435 \u0447\u0430\u0441\u0442\u0438\u0446\u044b \u00b7 10 \u0432\u0438\u0434\u043e\u0432"));
        form.addButton(new ElementButton("\u00a7l\u00a7b\u2726 \u041a\u041b\u0410\u0421\u0421\u0418\u0427\u0415\u0421\u041a\u0418\u0415 \u0410\u0423\u0420\u042b\n\u00a78\u0421\u0443\u0449\u0435\u0441\u0442\u0432\u0443\u044e\u0449\u0438\u0435 \u044d\u0444\u0444\u0435\u043a\u0442\u044b \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0435\u0439 \u00b7 10 \u0432\u0438\u0434\u043e\u0432"));
        form.addButton(new ElementButton("\u00a77\u2190 \u0417\u0410\u041a\u0420\u042b\u0422\u042c"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int choice = form.getResponse().getClickedButtonId();
            if (choice == 0) {
                this.data.set(path + ".enabled", (Object)(!enabled ? 1 : 0));
                this.data.save();
                this.openAuraMenu(player);
            } else if (choice == 1) {
                this.openAuraChoices(player, true);
            } else if (choice == 2) {
                this.openAuraChoices(player, false);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openAuraChoices(Player player, boolean sigils) {
        String path = this.playerPath(player) + ".aura";
        int selectedTier = this.data.getInt(path + ".tier", -1);
        String style = sigils ? "sigils" : "classic";
        FormWindowSimple form = new FormWindowSimple(sigils ? "\u00a7l\u00a7d\u2727 \u041c\u0410\u0413\u0418\u0427\u0415\u0421\u041a\u0418\u0415 \u041a\u0420\u0423\u0413\u0418" : "\u00a7l\u00a7b\u2726 \u041a\u041b\u0410\u0421\u0421\u0418\u0427\u0415\u0421\u041a\u0418\u0415 \u0410\u0423\u0420\u042b", sigils ? "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u0440\u0443\u043d\u0438\u0447\u0435\u0441\u043a\u0438\u0439 \u043a\u0440\u0443\u0433.\n\u00a78\u041f\u043e\u0434 \u043d\u043e\u0433\u0430\u043c\u0438 \u043f\u043e\u044f\u0432\u0438\u0442\u0441\u044f \u043c\u0430\u0433\u0438\u0447\u0435\u0441\u043a\u0430\u044f \u043f\u0435\u0447\u0430\u0442\u044c, \u043d\u0430\u0434 \u043d\u0435\u0439 \u2014 \u0447\u0430\u0441\u0442\u0438\u0446\u044b." : "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u043a\u043b\u0430\u0441\u0441\u0438\u0447\u0435\u0441\u043a\u0438\u0439 \u044d\u0444\u0444\u0435\u043a\u0442 \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0438.\n\u00a78\u042d\u0442\u043e \u043f\u0440\u0435\u0436\u043d\u0438\u0435 \u0430\u0443\u0440\u044b NEXORA \u0431\u0435\u0437 \u0437\u0430\u043c\u0435\u043d\u044b \u0434\u0438\u0437\u0430\u0439\u043d\u0430.");
        if (!sigils) {
            form.addButton(new ElementButton("\u00a7b\u2727 \u0410\u0412\u0422\u041e\u041c\u0410\u0422\u0418\u0427\u0415\u0421\u041a\u0410\u042f \u0410\u0423\u0420\u0410\n\u00a78\u0421\u0430\u043c\u0430\u044f \u0440\u0435\u0434\u043a\u0430\u044f \u0438\u0437 \u0430\u043a\u0442\u0438\u0432\u043d\u044b\u0445 \u043f\u0438\u0442\u043e\u043c\u0446\u0435\u0432"));
        }
        for (int i = 0; i < RARITIES.length; ++i) {
            String active = selectedTier == i && style.equalsIgnoreCase(this.data.getString(path + ".style", "classic")) ? " \u00a7a\u2713 \u0412\u042b\u0411\u0420\u0410\u041d\u0410" : "";
            form.addButton(new ElementButton(RARITY_COLORS[i] + "\u2726 " + RARITY_NAMES[i] + active + "\n\u00a78" + RARITIES[i].toUpperCase(Locale.ROOT) + " \u00b7 " + (i + 1) + "/10"));
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            int autoIndex;
            if (form.wasClosed()) {
                return;
            }
            int choice = form.getResponse().getClickedButtonId();
            int n = autoIndex = sigils ? -1 : 0;
            if (!sigils && choice == autoIndex) {
                this.data.set(path + ".style", (Object)"classic");
                this.data.set(path + ".tier", -1);
                this.data.set(path + ".enabled", (Object)true);
                this.data.save();
                player.sendMessage("\u00a7b\u2727 \u0410\u0432\u0442\u043e\u043c\u0430\u0442\u0438\u0447\u0435\u0441\u043a\u0430\u044f \u043a\u043b\u0430\u0441\u0441\u0438\u0447\u0435\u0441\u043a\u0430\u044f \u0430\u0443\u0440\u0430 \u0432\u043a\u043b\u044e\u0447\u0435\u043d\u0430.");
                this.openAuraMenu(player);
                return;
            }
            int tier = choice - (sigils ? 0 : 1);
            if (tier >= 0 && tier < RARITIES.length) {
                this.data.set(path + ".style", (Object)style);
                this.data.set(path + ".tier", (Object)tier);
                this.data.set(path + ".enabled", (Object)true);
                this.data.save();
                player.sendMessage(RARITY_COLORS[tier] + "\u2726 " + (sigils ? "\u041c\u0430\u0433\u0438\u0447\u0435\u0441\u043a\u0438\u0439 \u043a\u0440\u0443\u0433 \u00ab" : "\u041a\u043b\u0430\u0441\u0441\u0438\u0447\u0435\u0441\u043a\u0430\u044f \u0430\u0443\u0440\u0430 \u00ab") + RARITY_NAMES[tier] + "\u00bb \u0430\u043a\u0442\u0438\u0432\u0438\u0440\u043e\u0432\u0430\u043d!");
                this.openAuraMenu(player);
            } else {
                this.openAuraMenu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openMainMenu(Player player) {
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70NEXORA: BEASTS", "\u00a77\u0422\u0432\u043e\u044f \u0441\u0432\u044f\u0437\u044c \u0441 \u0434\u0438\u043a\u0438\u043c\u0438 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430\u043c\u0438.\n\n\u00a7f\u041a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044f: \u00a7b" + this.collectionSize(player) + " \u00a78| \u00a7f\u041a\u043e\u043c\u0430\u043d\u0434\u0430: \u00a7b" + this.teamCount(player) + "/3\n\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u0440\u0430\u0437\u0434\u0435\u043b \u043d\u0438\u0436\u0435.");
        form.addButton(this.iconButton("\u00a7l\u00a7b\u2726  \u041c\u041e\u042f \u041a\u041e\u041b\u041b\u0415\u041a\u0426\u0418\u042f\n\u00a78\u0412\u0441\u0435 \u043f\u043e\u0439\u043c\u0430\u043d\u043d\u044b\u0435 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430", "textures/ui/collection"));
        form.addButton(this.iconButton("\u00a7l\u00a76\u2694  \u041c\u041e\u042f \u041a\u041e\u041c\u0410\u041d\u0414\u0410\n\u00a78\u0422\u0440\u0438 \u0430\u043a\u0442\u0438\u0432\u043d\u044b\u0445 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430", "textures/ui/team"));
        form.addButton(this.iconButton("\u00a7l\u00a7d\u2727  \u041a\u0410\u0422\u0410\u041b\u041e\u0413 \u042f\u0418\u0426\n\u00a78\u0414\u0435\u0441\u044f\u0442\u044c \u0443\u0440\u043e\u0432\u043d\u0435\u0439 \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0438", "textures/ui/eggs"));
        form.addButton(new ElementButton("\u00a7l\u00a77\u2715  \u0417\u0410\u041a\u0420\u042b\u0422\u042c"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            switch (form.getResponse().getClickedButtonId()) {
                case 0: {
                    this.openCollectionMenu(player);
                    break;
                }
                case 1: {
                    this.openTeamMenu(player);
                    break;
                }
                case 2: {
                    this.openEggCatalogMenu(player);
                    break;
                }
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openCollectionMenu(Player player) {
        Map<String, Object> entries = this.collection(player);
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u041c\u041e\u042f \u041a\u041e\u041b\u041b\u0415\u041a\u0426\u0418\u042f", "\u00a77\u0421\u043e\u0431\u0440\u0430\u043d\u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432: \u00a7b" + entries.size() + "\n\u00a78\u041d\u0430\u0436\u043c\u0438 \u043d\u0430 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e, \u0447\u0442\u043e\u0431\u044b \u043e\u0442\u043a\u0440\u044b\u0442\u044c \u0435\u0433\u043e \u043a\u0430\u0440\u0442\u043e\u0447\u043a\u0443.");
        ArrayList<String> ids = new ArrayList<String>(entries.keySet());
        for (String id : ids) {
            String base = this.beastPath(player, id);
            String species = this.data.getString(base + ".species", "unknown");
            String rarity = this.data.getString(base + ".rarity", "common");
            int level = this.data.getInt(base + ".level", 1);
            form.addButton(new ElementButton(this.rarityColor(rarity) + "\u2726 " + this.prettySpecies(species) + "\n\u00a78" + this.rarityName(rarity) + " \u00b7 \u0423\u0440. " + level + " \u00b7 " + id));
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (selected < ids.size()) {
                this.openBeastCard(player, (String)ids.get(selected));
            } else {
                this.openMainMenu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openBeastCard(Player player, String id) {
        if (!this.hasBeast(player, id)) {
            this.openCollectionMenu(player);
            return;
        }
        String base = this.beastPath(player, id);
        String species = this.data.getString(base + ".species", "unknown");
        String rarity = this.data.getString(base + ".rarity", "common");
        int level = this.data.getInt(base + ".level", 1);
        String details = "\u00a77" + this.prettySpecies(species) + "  " + this.rarityColor(rarity) + "\u25c6 " + this.rarityName(rarity) + "\n\u00a76\u042d\u0432\u043e\u043b\u044e\u0446\u0438\u044f: \u00a7f" + this.evolutionRank(level) + "\n\u00a7d\u041f\u0430\u0441\u0441\u0438\u0432\u043d\u044b\u0439 \u043d\u0430\u0432\u044b\u043a: \u00a7f" + this.speciesPassiveName(species) + "\n\u00a78" + this.speciesPassiveDescription(species) + "\n\u00a7d\u0410\u043a\u0442\u0438\u0432\u043d\u044b\u0439 \u043f\u0440\u0438\u0451\u043c: \u00a7f" + this.speciesSkillName(species) + "\n\u00a78" + this.speciesSkillDescription(species) + "\n\n\u00a7f\u0423\u0440\u043e\u0432\u0435\u043d\u044c: \u00a7a" + level + "\n\u00a7f\u0411\u043e\u0435\u0432\u043e\u0439 \u043e\u043f\u044b\u0442: \u00a7a" + this.data.getInt(base + ".xp", 0) + "\u00a77 / " + this.xpToNext(level) + "\n\u00a7f\u041e\u0447\u043a\u0438 \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f: \u00a7e" + this.data.getInt(base + ".upgradePoints", 0) + "\n\u00a7d\u0423\u0440\u043e\u0432\u0435\u043d\u044c \u0443\u043b\u044c\u0442\u044b: \u00a7f" + this.data.getInt(base + ".ultimateLevel", 0) + "/5\n\n\u00a7c\u2764 \u00a7f\u0416\u0438\u0432\u0443\u0447\u0435\u0441\u0442\u044c: \u00a7c" + this.stat(base, "vitality", 20) + "\n\u00a76\u2694 \u00a7f\u0421\u0438\u043b\u0430: \u00a76" + this.stat(base, "power", 5) + "\n\u00a7b\u2b1f \u00a7f\u0417\u0430\u0449\u0438\u0442\u0430: \u00a7b" + this.stat(base, "defense", 2) + "\n\n\u00a78\u041e\u043f\u044b\u0442 \u043f\u0438\u0442\u043e\u043c\u0435\u0446 \u043f\u043e\u043b\u0443\u0447\u0430\u0435\u0442, \u0443\u0447\u0430\u0441\u0442\u0432\u0443\u044f \u0432 \u0431\u043e\u044f\u0445. \u041e\u0447\u043a\u0438 \u0443\u0440\u043e\u0432\u043d\u044f \u0442\u0440\u0430\u0442\u044c \u043d\u0430 \u0445\u0430\u0440\u0430\u043a\u0442\u0435\u0440\u0438\u0441\u0442\u0438\u043a\u0438.\n\u00a78ID: " + id;
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u041a\u0410\u0420\u0422\u041e\u0427\u041a\u0410 \u0421\u0423\u0429\u0415\u0421\u0422\u0412\u0410", details);
        form.addButton(this.iconButton("\u00a7l\u00a7a\u2726 \u0420\u0410\u0417\u0412\u0418\u0422\u0418\u0415\n\u00a78\u0420\u0430\u0441\u043f\u0440\u0435\u0434\u0435\u043b\u0438\u0442\u044c \u043e\u0447\u043a\u0438 \u0445\u0430\u0440\u0430\u043a\u0442\u0435\u0440\u0438\u0441\u0442\u0438\u043a", "textures/ui/training"));
        form.addButton(new ElementButton("\u00a7l\u00a7d\u2739 \u0423\u041b\u0423\u0427\u0428\u0418\u0422\u042c \u0423\u041b\u042c\u0422\u0423\n\u00a78\u041f\u043e\u0432\u044b\u0441\u0438\u0442\u044c \u0441\u0438\u043b\u0443 \u041f\u0440\u043e\u0431\u0443\u0436\u0434\u0435\u043d\u0438\u044f"));
        form.addButton(new ElementButton("\u00a7l\u00a76\u2694 \u0412 \u041a\u041e\u041c\u0410\u041d\u0414\u0423\n\u00a78\u041d\u0430\u0437\u043d\u0430\u0447\u0438\u0442\u044c \u0432 \u043e\u0434\u0438\u043d \u0438\u0437 3 \u0441\u043b\u043e\u0442\u043e\u0432"));
        form.addButton(this.iconButton("\u00a7l\u00a7c\u2715 \u041e\u0422\u041f\u0423\u0421\u0422\u0418\u0422\u042c\n\u00a78\u0423\u0434\u0430\u043b\u0438\u0442\u044c \u0438\u0437 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u0438", "textures/ui/release"));
        form.addButton(new ElementButton("\u00a77\u2190 \u041a \u041a\u041e\u041b\u041b\u0415\u041a\u0426\u0418\u0418"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            switch (form.getResponse().getClickedButtonId()) {
                case 0: {
                    this.openBeastUpgradeMenu(player, id);
                    break;
                }
                case 1: {
                    this.openUltimateUpgradeMenu(player, id);
                    break;
                }
                case 2: {
                    this.openAssignSlotMenu(player, id);
                    break;
                }
                case 3: {
                    this.confirmRelease(player, id);
                    break;
                }
                default: {
                    this.openCollectionMenu(player);
                }
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openAssignSlotMenu(Player player, String id) {
        FormWindowCustom form = new FormWindowCustom("\u00a7l\u00a70\u041d\u0410\u0417\u041d\u0410\u0427\u0418\u0422\u042c \u0412 \u041a\u041e\u041c\u0410\u041d\u0414\u0423");
        form.addElement((Element)new ElementDropdown("\u0412\u044b\u0431\u0435\u0440\u0438 \u0441\u043b\u043e\u0442 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0439 \u043a\u043e\u043c\u0430\u043d\u0434\u044b", List.of("\u0421\u043b\u043e\u0442 1", "\u0421\u043b\u043e\u0442 2", "\u0421\u043b\u043e\u0442 3")));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int slot = form.getResponse().getDropdownResponse(0).getElementID() + 1;
            this.setTeamSlot(player, String.valueOf(slot), id);
            this.openTeamMenu(player);
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openTeamMenu(Player player) {
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u0410\u041a\u0422\u0418\u0412\u041d\u0410\u042f \u041a\u041e\u041c\u0410\u041d\u0414\u0410", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u0441\u043b\u043e\u0442, \u0447\u0442\u043e\u0431\u044b \u043d\u0430\u0437\u043d\u0430\u0447\u0438\u0442\u044c \u0432 \u043d\u0435\u0433\u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u0438\u0437 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u0438.\n\u00a78\u041c\u0430\u043a\u0441\u0438\u043c\u0443\u043c \u0442\u0440\u0438 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430.");
        for (int slot = 1; slot <= 3; ++slot) {
            String id = this.data.getString(this.playerPath(player) + ".team." + slot, "");
            if (id.isEmpty() || !this.hasBeast(player, id)) {
                form.addButton(new ElementButton("\u00a7e\uff0b \u0421\u041b\u041e\u0422 " + slot + " \u00b7 \u041f\u0423\u0421\u0422\u041e\n\u00a78\u041d\u0430\u0436\u043c\u0438, \u0447\u0442\u043e\u0431\u044b \u0432\u044b\u0431\u0440\u0430\u0442\u044c \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e"));
                continue;
            }
            String base = this.beastPath(player, id);
            String species = this.data.getString(base + ".species", "unknown");
            String rarity = this.data.getString(base + ".rarity", "common");
            form.addButton(new ElementButton(this.rarityColor(rarity) + "\u2726 \u0421\u041b\u041e\u0422 " + slot + " \u00b7 " + this.prettySpecies(species) + "\n\u00a78" + this.rarityName(rarity) + " \u00b7 \u0423\u0440. " + this.data.getInt(base + ".level", 1)));
        }
        form.addButton(new ElementButton("\u00a7a\u2726 \u041f\u0420\u0418\u0417\u0412\u0410\u0422\u042c \u041a\u041e\u041c\u0410\u041d\u0414\u0423"));
        form.addButton(new ElementButton("\u00a7c\u2715 \u041e\u0422\u041e\u0417\u0412\u0410\u0422\u042c \u041f\u0418\u0422\u041e\u041c\u0426\u0415\u0412"));
        form.addButton(new ElementButton("\u00a7d\u2739 \u0423\u041b\u042c\u0422\u0410 \u041f\u0418\u0422\u041e\u041c\u0426\u0410\n\u00a78\u041c\u043e\u0449\u043d\u0430\u044f \u0430\u0442\u0430\u043a\u0430 \u043f\u043e \u043e\u0431\u043b\u0430\u0441\u0442\u0438 \u00b7 \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0430 45 \u0441\u0435\u043a"));
        form.addButton(new ElementButton("\u00a77\u2190 \u0413\u041b\u0410\u0412\u041d\u041e\u0415 \u041c\u0415\u041d\u042e"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (selected < 3) {
                this.openSelectBeastForSlot(player, selected + 1);
            } else if (selected == 3) {
                this.summonTeam(player);
            } else if (selected == 4) {
                this.recallTeam(player, true);
                this.openTeamMenu(player);
            } else if (selected == 5) {
                this.openUltimateSlotMenu(player);
            } else {
                this.openMainMenu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openUltimateSlotMenu(Player player) {
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a75\u041f\u0420\u041e\u0411\u0423\u0416\u0414\u0415\u041d\u0418\u0415", "\u00a77\u0412\u044b\u0431\u0435\u0440\u0438 \u043f\u0438\u0442\u043e\u043c\u0446\u0430, \u043a\u043e\u0442\u043e\u0440\u044b\u0439 \u0432\u044b\u043f\u0443\u0441\u0442\u0438\u0442 \u0441\u0432\u043e\u044e \u0443\u043b\u044c\u0442\u0438\u043c\u0430\u0442\u0438\u0432\u043d\u0443\u044e \u0441\u0438\u043b\u0443.\n\u00a78\u041d\u0443\u0436\u0435\u043d \u043f\u0440\u0438\u0437\u0432\u0430\u043d\u043d\u044b\u0439 \u043f\u0438\u0442\u043e\u043c\u0435\u0446 \u0432 \u0430\u043a\u0442\u0438\u0432\u043d\u043e\u0439 \u043a\u043e\u043c\u0430\u043d\u0434\u0435.");
        ArrayList<Integer> slots = new ArrayList<Integer>();
        for (int slot = 1; slot <= 3; ++slot) {
            Entity pet;
            String id = this.data.getString(this.playerPath(player) + ".team." + slot, "");
            Map<Integer, Entity> active = this.activeCompanions.get(player.getUniqueId());
            Entity entity = pet = active == null ? null : active.get(slot);
            if (id.isEmpty() || !this.hasBeast(player, id) || pet == null || pet.isClosed()) continue;
            String base = this.beastPath(player, id);
            String species = this.data.getString(base + ".species", "unknown").toLowerCase(Locale.ROOT);
            form.addButton(new ElementButton("\u00a7d\u2739 \u0421\u041b\u041e\u0422 " + slot + " \u00b7 " + this.prettySpecies(species) + "\n\u00a78\u00ab" + this.ultimateName(species) + "\u00bb \u00b7 \u0421\u0438\u043b\u0430: " + Math.min(70, this.stat(base, "power", 5) * 2)));
            slots.add(slot);
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (selected < slots.size()) {
                this.useUltimate(player, (Integer)slots.get(selected));
            } else {
                this.openTeamMenu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void useUltimate(Player player, int slot) {
        long readyAt;
        Entity pet;
        if (slot < 1 || slot > 3) {
            player.sendMessage("\u00a7c\u0421\u043b\u043e\u0442 \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u043e\u0442 1 \u0434\u043e 3.");
            return;
        }
        String id = this.data.getString(this.playerPath(player) + ".team." + slot, "");
        Map<Integer, Entity> active = this.activeCompanions.get(player.getUniqueId());
        Entity entity = pet = active == null ? null : active.get(slot);
        if (id.isEmpty() || !this.hasBeast(player, id) || !(pet instanceof EntityLiving) || pet.isClosed()) {
            player.sendMessage("\u00a7c\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u043d\u0430\u0437\u043d\u0430\u0447\u044c \u0438 \u043f\u0440\u0438\u0437\u043e\u0432\u0438 \u043f\u0438\u0442\u043e\u043c\u0446\u0430 \u0432 \u044d\u0442\u043e\u0442 \u0441\u043b\u043e\u0442.");
            return;
        }
        String cooldownKey = String.valueOf(player.getUniqueId()) + ":" + slot;
        long now = System.currentTimeMillis();
        if (now < (readyAt = this.ultimateCooldowns.getOrDefault(cooldownKey, 0L).longValue())) {
            long seconds = (readyAt - now + 999L) / 1000L;
            player.sendMessage("\u00a7d\u2739 \u0423\u043b\u044c\u0442\u0430 \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0436\u0430\u0435\u0442\u0441\u044f: \u00a7f" + seconds + " \u0441\u0435\u043a.");
            return;
        }
        String base = this.beastPath(player, id);
        String species = this.data.getString(base + ".species", "wolf").toLowerCase(Locale.ROOT);
        int power = this.stat(base, "power", 5);
        int ultimateLevel = Math.max(0, Math.min(5, this.data.getInt(base + ".ultimateLevel", 0)));
        double damage = Math.max(8.0, Math.min(100.0, (double)power * 2.0)) * (1.0 + (double)ultimateLevel * 0.15);
        double ultimateRadius = 5.0 + (double)ultimateLevel * 0.5;
        double centerX = pet.x;
        double centerY = pet.y + 1.0;
        double centerZ = pet.z;
        EntityLiving nearest = null;
        double nearestDistance = 144.0;
        for (Entity entity2 : pet.getLevel().getNearbyEntities(pet.getBoundingBox().grow(12.0, 12.0, 12.0), pet)) {
            double distance;
            if (!(entity2 instanceof EntityLiving)) continue;
            EntityLiving living = (EntityLiving)entity2;
            if (entity2 instanceof Player || entity2 == pet || entity2.isClosed() || this.isActiveCompanion(entity2) || !this.isHostileMob(living) || !((distance = pet.distanceSquared((Vector3)entity2)) < nearestDistance)) continue;
            nearestDistance = distance;
            nearest = living;
        }
        if (nearest != null) {
            centerX = nearest.x;
            centerY = nearest.y + 1.0;
            centerZ = nearest.z;
        }
        Vector3 center = new Vector3(centerX, centerY, centerZ);
        Level level = pet.getLevel();
        level.addSound(center, Sound.BLOCK_BELL_HIT, 0.8f, 0.65f);
        level.addParticleEffect(center, ParticleEffect.ENDROD);
        level.addParticleEffect(center, ParticleEffect.HUGE_EXPLOSION_LEVEL);
        this.spawnUltimateVisual(level, centerX, centerY, centerZ, species);
        int hitCount = 0;
        for (Entity entity3 : level.getNearbyEntities(pet.getBoundingBox().grow(17.0, 17.0, 17.0), pet)) {
            double dz;
            double dy;
            double dx;
            if (!(entity3 instanceof EntityLiving)) continue;
            EntityLiving target = (EntityLiving)entity3;
            if (entity3 instanceof Player || entity3 == pet || entity3.isClosed() || this.isActiveCompanion(entity3) || !this.isHostileMob(target) || (dx = entity3.x - centerX) * dx + (dy = entity3.y - centerY) * dy + (dz = entity3.z - centerZ) * dz > ultimateRadius * ultimateRadius || !target.attack((EntityDamageEvent)new EntityDamageByEntityEvent(pet, (Entity)target, EntityDamageEvent.DamageCause.MAGIC, (float)damage))) continue;
            ++hitCount;
        }
        long l = Math.max(35000L, 45000L - (long)ultimateLevel * 2000L);
        this.ultimateCooldowns.put(cooldownKey, now + l);
        player.sendMessage("\u00a7d\u00a7l\u2739 \u041f\u0420\u041e\u0411\u0423\u0416\u0414\u0415\u041d\u0418\u0415! \u00a7r\u00a7f" + this.prettySpecies(species) + " \u00a7d\u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u043b \u00ab" + this.ultimateName(species) + "\u00bb! \u00a77\u0423\u0440. " + ultimateLevel + " \u00a78\u00b7 \u00a77\u0423\u0440\u043e\u043d: \u00a7c" + (int)damage + " \u00a78\u00b7 \u00a77\u0420\u0430\u0434\u0438\u0443\u0441: \u00a7f" + String.format(Locale.US, "%.1f", ultimateRadius) + " \u00a78\u00b7 \u00a77\u0426\u0435\u043b\u0435\u0439: \u00a7f" + hitCount);
    }

    private void spawnUltimateVisual(Level level, double x, double y, double z, String species) {
        int[] nArray;
        switch (species) {
            case "wolf": {
                int[] nArray2 = new int[3];
                nArray2[0] = 115;
                nArray2[1] = 205;
                nArray = nArray2;
                nArray2[2] = 255;
                break;
            }
            case "fox": {
                int[] nArray3 = new int[3];
                nArray3[0] = 255;
                nArray3[1] = 125;
                nArray = nArray3;
                nArray3[2] = 45;
                break;
            }
            case "cat": {
                int[] nArray4 = new int[3];
                nArray4[0] = 205;
                nArray4[1] = 145;
                nArray = nArray4;
                nArray4[2] = 255;
                break;
            }
            case "bee": {
                int[] nArray5 = new int[3];
                nArray5[0] = 255;
                nArray5[1] = 220;
                nArray = nArray5;
                nArray5[2] = 55;
                break;
            }
            case "axolotl": {
                int[] nArray6 = new int[3];
                nArray6[0] = 95;
                nArray6[1] = 225;
                nArray = nArray6;
                nArray6[2] = 205;
                break;
            }
            case "horse": {
                int[] nArray7 = new int[3];
                nArray7[0] = 255;
                nArray7[1] = 190;
                nArray = nArray7;
                nArray7[2] = 80;
                break;
            }
            case "panda": {
                int[] nArray8 = new int[3];
                nArray8[0] = 225;
                nArray8[1] = 235;
                nArray = nArray8;
                nArray8[2] = 245;
                break;
            }
            case "polarbear": 
            case "polar_bear": {
                int[] nArray9 = new int[3];
                nArray9[0] = 175;
                nArray9[1] = 225;
                nArray = nArray9;
                nArray9[2] = 255;
                break;
            }
            case "rabbit": {
                int[] nArray10 = new int[3];
                nArray10[0] = 245;
                nArray10[1] = 175;
                nArray = nArray10;
                nArray10[2] = 220;
                break;
            }
            case "ocelot": {
                int[] nArray11 = new int[3];
                nArray11[0] = 245;
                nArray11[1] = 205;
                nArray = nArray11;
                nArray11[2] = 105;
                break;
            }
            case "turtle": {
                int[] nArray12 = new int[3];
                nArray12[0] = 105;
                nArray12[1] = 205;
                nArray = nArray12;
                nArray12[2] = 125;
                break;
            }
            case "dolphin": {
                int[] nArray13 = new int[3];
                nArray13[0] = 80;
                nArray13[1] = 180;
                nArray = nArray13;
                nArray13[2] = 255;
                break;
            }
            case "parrot": {
                int[] nArray14 = new int[3];
                nArray14[0] = 235;
                nArray14[1] = 95;
                nArray = nArray14;
                nArray14[2] = 155;
                break;
            }
            default: {
                int[] nArray15 = new int[3];
                nArray15[0] = 190;
                nArray15[1] = 150;
                nArray = nArray15;
                nArray15[2] = 255;
            }
        }
        int[] rgb = nArray;
        ArrayList<Vector3> points = new ArrayList<Vector3>();
        switch (species) {
            case "wolf": {
                double r;
                double a;
                for (int claw = -1; claw <= 1; ++claw) {
                    for (int i = 0; i < 10; ++i) {
                        a = -0.52 + (double)i * 0.105;
                        r = 1.0 + (double)i * 0.16;
                        points.add(new Vector3(x + Math.sin(a) * r + (double)claw * 0.58, y + 0.12, z + Math.cos(a) * r));
                    }
                }
                break;
            }
            case "fox": {
                double r;
                int i;
                for (i = 0; i < 42; ++i) {
                    double a = (double)i * 0.31;
                    r = 0.35 + (double)i * 0.055;
                    points.add(new Vector3(x + Math.cos(a) * r, y + 0.08 + (double)i * 0.055, z + Math.sin(a) * r));
                }
                break;
            }
            case "cat": {
                int arm;
                double r;
                double a;
                for (arm = 0; arm < 5; ++arm) {
                    for (int i = 0; i < 6; ++i) {
                        a = Math.PI * 2 * (double)arm / 5.0;
                        r = (i % 2 == 0 ? 2.9 : 1.35) * ((double)i / 5.0 + 0.55);
                        points.add(new Vector3(x + Math.cos(a) * r, y + 0.25 + (double)(i % 2) * 0.25, z + Math.sin(a) * r));
                    }
                }
                break;
            }
            case "bee": {
                int ring;
                double r;
                double a;
                for (ring = 0; ring < 2; ++ring) {
                    for (int i = 0; i < 20; ++i) {
                        a = Math.PI * 2 * (double)i / 20.0;
                        r = ring == 0 ? 1.65 : 2.65;
                        points.add(new Vector3(x + Math.cos(a) * r, y + 0.25 + (double)ring * 0.8, z + Math.sin(a) * r));
                    }
                }
                break;
            }
            case "axolotl": {
                double r;
                double a;
                for (int column = 0; column < 8; ++column) {
                    for (int i = 0; i < 4; ++i) {
                        a = Math.PI * 2 * (double)column / 8.0;
                        r = 1.5 + (double)(i % 2) * 0.35;
                        points.add(new Vector3(x + Math.cos(a) * r, y + (double)i * 0.55, z + Math.sin(a) * r));
                    }
                }
                break;
            }
            case "horse": {
                int ring;
                double r;
                double a;
                for (ring = 0; ring < 3; ++ring) {
                    for (int i = 0; i < 18; ++i) {
                        a = Math.PI * 2 * (double)i / 18.0;
                        r = 1.0 + (double)ring * 0.95;
                        points.add(new Vector3(x + Math.cos(a) * r, y + 0.08 + (double)ring * 0.16, z + Math.sin(a) * r));
                    }
                }
                break;
            }
            case "panda": {
                double r;
                double a;
                for (int side = 0; side < 2; ++side) {
                    for (int i = 0; i < 18; ++i) {
                        a = (double)i * 0.38 + (double)side * Math.PI;
                        r = 0.35 + (double)i * 0.105;
                        points.add(new Vector3(x + Math.cos(a) * r, y + 0.2 + (double)side * 0.35, z + Math.sin(a) * r));
                    }
                }
                break;
            }
            case "polarbear": 
            case "polar_bear": {
                int arm;
                double r;
                double a;
                for (arm = 0; arm < 6; ++arm) {
                    for (int i = 1; i <= 5; ++i) {
                        a = Math.PI * 2 * (double)arm / 6.0;
                        r = (double)i * 0.52;
                        points.add(new Vector3(x + Math.cos(a) * r, y + 0.15, z + Math.sin(a) * r));
                        if (i < 3) continue;
                        double branch = r - 0.65;
                        points.add(new Vector3(x + Math.cos(a + 0.42) * branch, y + 0.15, z + Math.sin(a + 0.42) * branch));
                        points.add(new Vector3(x + Math.cos(a - 0.42) * branch, y + 0.15, z + Math.sin(a - 0.42) * branch));
                    }
                }
                break;
            }
            case "rabbit": {
                double r;
                int i;
                for (i = 0; i < 36; ++i) {
                    double a = (double)i * 0.48;
                    r = 0.55 + (double)(i % 9) * 0.19;
                    points.add(new Vector3(x + Math.cos(a) * r, y + (double)i * 0.065, z + Math.sin(a) * r));
                }
                break;
            }
            case "ocelot": {
                int i;
                for (i = 0; i <= 28; ++i) {
                    double a = -2.261946710584651 + (double)i * 0.16156762218461793;
                    points.add(new Vector3(x + Math.cos(a) * 2.8, y + 0.15 + Math.sin(a) * 0.45, z + Math.sin(a) * 2.8));
                }
                break;
            }
            case "turtle": {
                for (int edge = 0; edge < 6; ++edge) {
                    double a1 = Math.PI * 2 * (double)edge / 6.0;
                    double a2 = Math.PI * 2 * (double)(edge + 1) / 6.0;
                    for (int i = 0; i <= 5; ++i) {
                        double t = (double)i / 5.0;
                        points.add(new Vector3(x + (Math.cos(a1) * (1.0 - t) + Math.cos(a2) * t) * 2.4, y + 0.18, z + (Math.sin(a1) * (1.0 - t) + Math.sin(a2) * t) * 2.4));
                    }
                }
                break;
            }
            case "dolphin": {
                for (int wave = 0; wave < 2; ++wave) {
                    for (int i = 0; i < 24; ++i) {
                        double t = (double)i / 23.0;
                        points.add(new Vector3(x - 2.8 + t * 5.6, y + 0.25 + Math.sin(t * Math.PI * 3.0 + (double)wave * Math.PI) * 0.48, z + (wave == 0 ? -0.65 : 0.65)));
                    }
                }
                break;
            }
            case "parrot": {
                double r;
                double a;
                for (int feather = 0; feather < 9; ++feather) {
                    for (int i = 1; i <= 5; ++i) {
                        a = -2.670353755551324 + (double)feather * 0.667588438887831;
                        r = (double)i * 0.52;
                        points.add(new Vector3(x + Math.cos(a) * r, y + 0.12 + (double)i * 0.12, z + Math.sin(a) * r));
                    }
                }
                break;
            }
            default: {
                int i;
                for (i = 0; i < 32; ++i) {
                    double a = Math.PI * 2 * (double)i / 32.0;
                    points.add(new Vector3(x + Math.cos(a) * 2.5, y + 0.2, z + Math.sin(a) * 2.5));
                }
            }
        }
        for (Vector3 point : points) {
            level.addParticle((Particle)new DustParticle(point, rgb[0], rgb[1], rgb[2]));
        }
    }

    private String ultimateName(String species) {
        return switch (species) {
            case "wolf" -> "\u041a\u043b\u044b\u043a \u0431\u0443\u0440\u0438";
            case "fox" -> "\u041b\u0438\u0441\u044c\u0435 \u043f\u043b\u0430\u043c\u044f";
            case "cat" -> "\u0417\u0432\u0451\u0437\u0434\u043d\u044b\u0439 \u043f\u0440\u044b\u0436\u043e\u043a";
            case "bee" -> "\u0420\u043e\u0439 \u0441\u0432\u0435\u0442\u0430";
            case "axolotl" -> "\u041f\u0440\u0438\u043b\u0438\u0432 \u0436\u0438\u0437\u043d\u0438";
            case "horse" -> "\u0413\u0440\u043e\u043c\u043e\u0432\u043e\u0439 \u0433\u0430\u043b\u043e\u043f";
            case "panda" -> "\u041d\u0435\u0444\u0440\u0438\u0442\u043e\u0432\u044b\u0439 \u0443\u0434\u0430\u0440";
            case "polarbear", "polar_bear" -> "\u041b\u0435\u0434\u044f\u043d\u043e\u0439 \u0448\u0442\u043e\u0440\u043c";
            case "rabbit" -> "\u041b\u0443\u043d\u043d\u044b\u0439 \u0441\u043a\u0430\u0447\u043e\u043a";
            case "ocelot" -> "\u0422\u0435\u043d\u0435\u0432\u043e\u0439 \u0440\u044b\u0432\u043e\u043a";
            case "turtle" -> "\u041f\u0430\u043d\u0446\u0438\u0440\u043d\u044b\u0439 \u0438\u043c\u043f\u0443\u043b\u044c\u0441";
            case "dolphin" -> "\u0412\u043e\u043b\u043d\u0430 \u0433\u043b\u0443\u0431\u0438\u043d";
            case "parrot" -> "\u041f\u0435\u0440\u043d\u0430\u0442\u044b\u0439 \u0448\u043a\u0432\u0430\u043b";
            default -> "\u041f\u0440\u043e\u0431\u0443\u0436\u0434\u0435\u043d\u0438\u0435";
        };
    }

    private boolean isActiveCompanion(Entity entity) {
        for (Map<Integer, Entity> team : this.activeCompanions.values()) {
            if (!team.containsValue(entity)) continue;
            return true;
        }
        return false;
    }

    private void openSelectBeastForSlot(Player player, int slot) {
        Map<String, Object> entries = this.collection(player);
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u0412\u042b\u0411\u041e\u0420 \u0421\u0423\u0429\u0415\u0421\u0422\u0412\u0410", "\u00a77\u041d\u0430\u0437\u043d\u0430\u0447\u0435\u043d\u0438\u0435 \u0432 \u0441\u043b\u043e\u0442 " + slot + ".\n\u00a78\u0412\u044b\u0431\u0435\u0440\u0438 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u0438\u0437 \u0441\u0432\u043e\u0435\u0439 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u0438.");
        ArrayList<String> ids = new ArrayList<String>(entries.keySet());
        for (String id : ids) {
            String base = this.beastPath(player, id);
            String rarity = this.data.getString(base + ".rarity", "common");
            form.addButton(new ElementButton(this.rarityColor(rarity) + this.prettySpecies(this.data.getString(base + ".species", "unknown")) + "\n\u00a78" + this.rarityName(rarity) + " \u00b7 " + id));
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (selected < ids.size()) {
                this.setTeamSlot(player, String.valueOf(slot), (String)ids.get(selected));
            }
            this.openTeamMenu(player);
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void confirmRelease(Player player, String id) {
        FormWindowModal form = new FormWindowModal("\u00a7l\u00a70\u041e\u0422\u041f\u0423\u0421\u0422\u0418\u0422\u042c \u0421\u0423\u0429\u0415\u0421\u0422\u0412\u041e", "\u00a7c\u0422\u044b \u0443\u0432\u0435\u0440\u0435\u043d, \u0447\u0442\u043e \u0445\u043e\u0447\u0435\u0448\u044c \u043d\u0430\u0432\u0441\u0435\u0433\u0434\u0430 \u0443\u0434\u0430\u043b\u0438\u0442\u044c \u044d\u0442\u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u0438\u0437 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u0438?\n\u00a78\u042d\u0442\u043e \u0434\u0435\u0439\u0441\u0442\u0432\u0438\u0435 \u043d\u0435\u043b\u044c\u0437\u044f \u043e\u0442\u043c\u0435\u043d\u0438\u0442\u044c.", "\u00a7c\u041e\u0422\u041f\u0423\u0421\u0422\u0418\u0422\u042c", "\u00a77\u041e\u0422\u041c\u0415\u041d\u0410");
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            if (form.getResponse().getClickedButtonId() == 0) {
                this.releaseBeast(player, id);
            }
            this.openCollectionMenu(player);
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openEggCatalogMenu(Player player) {
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u0410\u0420\u0425\u0418\u0412 \u042f\u0418\u0426 NEXORA", "\u00a77\u0414\u0435\u0441\u044f\u0442\u044c \u0441\u0442\u0443\u043f\u0435\u043d\u0435\u0439 \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0438. \u0426\u0432\u0435\u0442 \u044f\u0439\u0446\u0430 \u0438 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430 \u0437\u0430\u0432\u0438\u0441\u0438\u0442 \u043e\u0442 \u0435\u0433\u043e \u0440\u0430\u043d\u0433\u0430.\n\u00a78\u042f\u0439\u0446\u0430 \u043c\u043e\u0436\u043d\u043e \u043f\u043e\u043b\u0443\u0447\u0438\u0442\u044c \u0443 \u0430\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0446\u0438\u0438 \u0438\u043b\u0438 \u043d\u0430\u0439\u0442\u0438 \u0432 \u0438\u0433\u0440\u043e\u0432\u044b\u0445 \u0441\u043e\u0431\u044b\u0442\u0438\u044f\u0445.");
        for (int i = 0; i < RARITIES.length; ++i) {
            form.addButton(new ElementButton(RARITY_COLORS[i] + "\u25c6 " + RARITY_NAMES[i] + "\n\u00a78" + RARITIES[i].toUpperCase(Locale.ROOT)));
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u0413\u041b\u0410\u0412\u041d\u041e\u0415 \u041c\u0415\u041d\u042e"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (selected < RARITIES.length) {
                player.sendMessage(RARITY_COLORS[selected] + "\u25c6 " + RARITY_NAMES[selected] + " \u00a78\u2014 \u00a77\u0440\u0435\u0434\u043a\u043e\u0441\u0442\u044c \u044f\u0439\u0446\u0430 NEXORA.");
                this.openEggCatalogMenu(player);
            } else {
                this.openMainMenu(player);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private double companionOffsetX(int slot) {
        return slot == 1 ? 2.4 : (slot == 2 ? -2.4 : 0.0);
    }

    private double companionOffsetZ(int slot) {
        return slot == 3 ? 2.4 : 0.0;
    }

    private String entityIdentifier(String species) {
        String normalized = species.toLowerCase(Locale.ROOT);
        if (normalized.equals("polarbear")) {
            normalized = "polar_bear";
        }
        return "minecraft:" + normalized;
    }

    private void summonTeam(Player player) {
        int summoned = 0;
        Map companions = this.activeCompanions.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap());
        for (int slot = 1; slot <= 3; ++slot) {
            String string;
            Entity pet;
            int lookIdx;
            String species;
            String base;
            block51: {
                String id = this.data.getString(this.playerPath(player) + ".team." + slot, "");
                if (id.isEmpty() || !this.hasBeast(player, id)) continue;
                Entity existing = (Entity)companions.get(slot);
                if (existing != null && !existing.isClosed()) {
                    ++summoned;
                    continue;
                }
                base = this.beastPath(player, id);
                species = this.data.getString(base + ".species", "wolf").toLowerCase(Locale.ROOT);
                int n = lookIdx = this.getConfig().getBoolean("rarity-looks", true) ? this.rarityIndex(this.data.getString(base + ".rarity", "common").toLowerCase(Locale.ROOT)) : -1;
                if (species.equals("dragon")) {
                    lookIdx = -1;
                }
                String modelSpecies = lookIdx >= 0 ? LOOK_ENTITY[lookIdx] : species;
                try {
                    String customId = switch (modelSpecies) {
                        case "wolf" -> "nexora:beast_wolf";
                        case "dragon" -> "nexora:beast_dragon";
                        case "fox" -> "nexora:beast_fox";
                        case "cat" -> "nexora:beast_cat";
                        case "bee" -> "nexora:beast_bee";
                        case "axolotl" -> "nexora:beast_axolotl";
                        case "horse" -> "nexora:beast_horse";
                        case "panda" -> "nexora:beast_panda";
                        case "polarbear", "polar_bear" -> "nexora:beast_polar_bear";
                        case "rabbit" -> "nexora:beast_rabbit";
                        case "ocelot" -> "nexora:beast_ocelot";
                        case "turtle" -> "nexora:beast_turtle";
                        case "dolphin" -> "nexora:beast_dolphin";
                        case "parrot" -> "nexora:beast_parrot";
                        default -> null;
                    };
                    String vanillaId = this.entityIdentifier(modelSpecies);
                    if (customId != null) {
                        try {
                            pet = Entity.createEntity((String)customId, (Position)player, (Object[])new Object[0]);
                        }
                        catch (RuntimeException customEx) {
                            this.getLogger().warning("\u041a\u0430\u0441\u0442\u043e\u043c\u043d\u0430\u044f \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044c " + species + " \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430, \u0432\u043a\u043b\u044e\u0447\u0451\u043d \u0432\u0430\u043d\u0438\u043b\u044c\u043d\u044b\u0439 fallback: " + customEx.getMessage());
                            pet = Entity.createEntity((String)vanillaId, (Position)player, (Object[])new Object[0]);
                        }
                        if (pet == null) {
                            pet = Entity.createEntity((String)vanillaId, (Position)player, (Object[])new Object[0]);
                        }
                        break block51;
                    }
                    pet = Entity.createEntity((String)vanillaId, (Position)player, (Object[])new Object[0]);
                }
                catch (RuntimeException ex) {
                    this.getLogger().warning("\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0441\u043e\u0437\u0434\u0430\u0442\u044c \u043f\u0438\u0442\u043e\u043c\u0446\u0430 " + species + ": " + ex.getMessage());
                    pet = null;
                }
            }
            if (pet == null) {
                player.sendMessage("\u00a7c\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u043f\u0440\u0438\u0437\u0432\u0430\u0442\u044c \u0432\u0438\u0434: " + species + ". \u041e\u043d \u043f\u043e\u043a\u0430 \u043d\u0435 \u043f\u043e\u0434\u0434\u0435\u0440\u0436\u0438\u0432\u0430\u0435\u0442\u0441\u044f \u0441\u0435\u0440\u0432\u0435\u0440\u043e\u043c.");
                continue;
            }
            String rarity = this.data.getString(base + ".rarity", "common");
            if (lookIdx >= 0 && pet instanceof CustomEntity) {
                pet.setDataProperty((EntityData)new IntEntityData(2, LOOK_VARIANT[lookIdx]));
            }
            pet.setNameTag(this.rarityPrefix(rarity) + " \u00a7f" + (lookIdx >= 0 ? LOOK_TITLES[lookIdx] : this.prettySpecies(species)) + " \u00a78[\u00a7f" + this.data.getInt(base + ".level", 1) + "\u00a78]");
            pet.setNameTagVisible(true);
            pet.setNameTagAlwaysVisible(true);
            boolean positioned = pet.teleport(player.add(this.companionOffsetX(slot), 0.0, this.companionOffsetZ(slot)));
            if (!positioned) {
                pet.close();
                player.sendMessage("\u00a7c\u041d\u0435 \u0443\u0434\u0430\u043b\u043e\u0441\u044c \u0440\u0430\u0437\u043c\u0435\u0441\u0442\u0438\u0442\u044c \u043f\u0438\u0442\u043e\u043c\u0446\u0430 \u0440\u044f\u0434\u043e\u043c \u0441 \u0442\u043e\u0431\u043e\u0439: " + species);
                continue;
            }
            pet.spawnToAll();
            if (player.isOnline()) {
                pet.spawnTo(player);
            }
            if (pet.isClosed()) {
                player.sendMessage("\u00a7c\u0421\u0435\u0440\u0432\u0435\u0440 \u0437\u0430\u043a\u0440\u044b\u043b \u0441\u0443\u0449\u043d\u043e\u0441\u0442\u044c \u043f\u0438\u0442\u043e\u043c\u0446\u0430 \u0441\u0440\u0430\u0437\u0443 \u043f\u043e\u0441\u043b\u0435 \u0441\u043e\u0437\u0434\u0430\u043d\u0438\u044f: " + species);
                continue;
            }
            boolean ownerReceivedSpawn = pet.getViewers().containsValue(player);
            if (pet instanceof CustomEntity) {
                CustomEntity customPet = (CustomEntity)pet;
                string = customPet.getEntityDefinition().getIdentifier();
            } else {
                string = "vanilla";
            }
            String customDefinition = string;
            this.getLogger().info("\u041f\u0438\u0442\u043e\u043c\u0435\u0446 \u0441\u043e\u0437\u0434\u0430\u043d: " + species + " (" + pet.getClass().getSimpleName() + "), entityId=" + pet.getId() + ", networkId=" + pet.getNetworkId() + ", identifier=" + customDefinition + ", ownerSpawnPacket=" + ownerReceivedSpawn + ", viewers=" + pet.getViewers().size() + ", owner=" + player.getName());
            companions.put(slot, pet);
            ++summoned;
        }
        if (summoned == 0) {
            player.sendMessage("\u00a7e\u0421\u043d\u0430\u0447\u0430\u043b\u0430 \u0434\u043e\u0431\u0430\u0432\u044c \u0441\u0443\u0449\u0435\u0441\u0442\u0432 \u0432 \u0430\u043a\u0442\u0438\u0432\u043d\u0443\u044e \u043a\u043e\u043c\u0430\u043d\u0434\u0443.");
        } else {
            player.sendMessage("\u00a7a\u2726 \u041f\u0440\u0438\u0437\u0432\u0430\u043d\u043e \u043f\u0438\u0442\u043e\u043c\u0446\u0435\u0432: \u00a7f" + summoned + "\u00a7a/3. \u041e\u043d\u0438 \u0431\u0443\u0434\u0443\u0442 \u0441\u043b\u0435\u0434\u043e\u0432\u0430\u0442\u044c \u0437\u0430 \u0442\u043e\u0431\u043e\u0439.");
        }
    }

    private void calmCompanion(Entity pet, Player owner) {
        if (pet == null || pet.isClosed()) {
            return;
        }
        try {
            pet.getClass().getMethod("setAngry", Boolean.TYPE).invoke((Object)pet, false);
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            // empty catch block
        }
        try {
            Object current = pet.getClass().getMethod("getTarget", new Class[0]).invoke((Object)pet, new Object[0]);
            if (current == owner) {
                try {
                    pet.getClass().getMethod("setTarget", Entity.class, Boolean.TYPE).invoke((Object)pet, null, false);
                }
                catch (NoSuchMethodException e) {
                    pet.getClass().getMethod("setTarget", Entity.class).invoke((Object)pet, new Object[]{null});
                }
            }
        }
        catch (ReflectiveOperationException | RuntimeException exception) {
            // empty catch block
        }
    }

    private void recallTeam(Player player, boolean notify) {
        Map<Integer, Entity> companions = this.activeCompanions.remove(player.getUniqueId());
        int removed = 0;
        if (companions != null) {
            for (Entity pet : companions.values()) {
                if (pet == null || pet.isClosed()) continue;
                pet.close();
                ++removed;
            }
        }
        if (notify) {
            player.sendMessage("\u00a7e\u041f\u0438\u0442\u043e\u043c\u0446\u044b \u043e\u0442\u043e\u0437\u0432\u0430\u043d\u044b \u0432 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044e. \u00a77(" + removed + ")");
        }
    }

    private void showCollection(Player player) {
        Map<String, Object> entries = this.collection(player);
        player.sendMessage("\u00a76\u00a7l\u041a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044f NEXORA \u00a77(" + entries.size() + ")");
        if (entries.isEmpty()) {
            player.sendMessage("\u00a77\u041a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044f \u043f\u0443\u0441\u0442\u0430. \u041f\u043e\u043b\u0443\u0447\u0438 \u044f\u0439\u0446\u043e \u0438\u043b\u0438 \u043f\u0440\u0438\u0440\u0443\u0447\u0438 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u043b\u043e\u0432\u0447\u0435\u0439 \u0441\u0444\u0435\u0440\u043e\u0439.");
            return;
        }
        int shown = 0;
        for (String id : entries.keySet()) {
            String base = this.beastPath(player, id);
            String species = this.data.getString(base + ".species", "unknown");
            String rarity = this.data.getString(base + ".rarity", "common");
            int level = this.data.getInt(base + ".level", 1);
            player.sendMessage("\u00a7f" + id + " \u00a78| " + this.rarityColor(rarity) + this.prettySpecies(species) + " \u00a77[" + this.rarityName(rarity) + "] \u00a78\u0423\u0440. " + level);
            if (++shown < 30) continue;
            if (entries.size() <= shown) break;
            player.sendMessage("\u00a77\u041f\u043e\u043a\u0430\u0437\u0430\u043d\u044b \u043f\u0435\u0440\u0432\u044b\u0435 30. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439 /beasts info <ID>.");
            break;
        }
        player.sendMessage("\u00a77\u0410\u043a\u0442\u0438\u0432\u043d\u0430\u044f \u043a\u043e\u043c\u0430\u043d\u0434\u0430: \u00a7f" + this.teamCount(player) + "/3");
    }

    private void showTeam(Player player) {
        player.sendMessage("\u00a76\u00a7l\u0410\u043a\u0442\u0438\u0432\u043d\u0430\u044f \u043a\u043e\u043c\u0430\u043d\u0434\u0430 \u00a77(\u043c\u0430\u043a\u0441\u0438\u043c\u0443\u043c 3)");
        for (int slot = 1; slot <= 3; ++slot) {
            String id = this.data.getString(this.playerPath(player) + ".team." + slot, "");
            if (id.isEmpty() || !this.hasBeast(player, id)) {
                player.sendMessage("\u00a7e" + slot + ". \u00a77\u041f\u0443\u0441\u0442\u043e");
                continue;
            }
            String base = this.beastPath(player, id);
            String species = this.data.getString(base + ".species", "unknown");
            String rarity = this.data.getString(base + ".rarity", "common");
            player.sendMessage("\u00a7e" + slot + ". \u00a7f" + this.prettySpecies(species) + " \u00a77[" + this.rarityColor(rarity) + this.rarityName(rarity) + "\u00a77] \u00a78ID: " + id);
        }
        player.sendMessage("\u00a77\u041d\u0430\u0437\u043d\u0430\u0447\u0438\u0442\u044c: \u00a7f/beasts team <\u0441\u043b\u043e\u0442 1-3> <ID>");
    }

    private void setTeamSlot(Player player, String slotText, String id) {
        Entity previous;
        int slot;
        try {
            slot = Integer.parseInt(slotText);
        }
        catch (NumberFormatException ex) {
            player.sendMessage("\u00a7c\u0421\u043b\u043e\u0442 \u0434\u043e\u043b\u0436\u0435\u043d \u0431\u044b\u0442\u044c \u0447\u0438\u0441\u043b\u043e\u043c \u043e\u0442 1 \u0434\u043e 3.");
            return;
        }
        if (slot < 1 || slot > 3) {
            player.sendMessage("\u00a7c\u041c\u043e\u0436\u043d\u043e \u0438\u0441\u043f\u043e\u043b\u044c\u0437\u043e\u0432\u0430\u0442\u044c \u0442\u043e\u043b\u044c\u043a\u043e \u0441\u043b\u043e\u0442\u044b 1, 2 \u0438 3.");
            return;
        }
        if (!this.hasBeast(player, id)) {
            player.sendMessage("\u00a7c\u0422\u0430\u043a\u043e\u0433\u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0430 \u043d\u0435\u0442 \u0432 \u0442\u0432\u043e\u0435\u0439 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u0438.");
            return;
        }
        for (int i = 1; i <= 3; ++i) {
            if (i == slot || !id.equals(this.data.getString(this.playerPath(player) + ".team." + i, ""))) continue;
            player.sendMessage("\u00a7c\u042d\u0442\u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u0443\u0436\u0435 \u0441\u0442\u043e\u0438\u0442 \u0432 \u0441\u043b\u043e\u0442\u0435 " + i + ".");
            return;
        }
        Map<Integer, Entity> active = this.activeCompanions.get(player.getUniqueId());
        if (active != null && (previous = active.remove(slot)) != null && !previous.isClosed()) {
            previous.close();
        }
        this.data.set(this.playerPath(player) + ".team." + slot, (Object)id);
        this.data.save();
        player.sendMessage("\u00a7a\u0421\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u043d\u0430\u0437\u043d\u0430\u0447\u0435\u043d\u043e \u0432 \u0441\u043b\u043e\u0442 \u043a\u043e\u043c\u0430\u043d\u0434\u044b " + slot + ".");
        if (active != null) {
            this.getServer().getScheduler().scheduleDelayedTask((Plugin)this, () -> {
                if (player.isOnline()) {
                    this.summonTeam(player);
                }
            }, 1);
        }
    }

    private void showBeastInfo(Player player, String id) {
        if (!this.hasBeast(player, id)) {
            player.sendMessage("\u00a7c\u0421\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u043e.");
            return;
        }
        String base = this.beastPath(player, id);
        String species = this.data.getString(base + ".species", "unknown");
        String rarity = this.data.getString(base + ".rarity", "common");
        player.sendMessage("\u00a76\u00a7l\u0418\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f \u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0435");
        player.sendMessage("\u00a7f\u0412\u0438\u0434: \u00a7b" + this.prettySpecies(species));
        player.sendMessage("\u00a7f\u0420\u0435\u0434\u043a\u043e\u0441\u0442\u044c: " + this.rarityColor(rarity) + this.rarityName(rarity));
        int level = this.data.getInt(base + ".level", 1);
        player.sendMessage("\u00a7f\u0423\u0440\u043e\u0432\u0435\u043d\u044c: \u00a7a" + level);
        player.sendMessage("\u00a7f\u041e\u043f\u044b\u0442: \u00a7a" + this.data.getInt(base + ".xp", 0) + "\u00a77 / " + this.xpToNext(level));
        player.sendMessage("\u00a7f\u0417\u0434\u043e\u0440\u043e\u0432\u044c\u0435: \u00a7c" + this.stat(base, "vitality", 20) + " \u00a78| \u00a7f\u0410\u0442\u0430\u043a\u0430: \u00a7c" + this.stat(base, "power", 5));
        player.sendMessage("\u00a7f\u0417\u0430\u0449\u0438\u0442\u0430: \u00a7b" + this.stat(base, "defense", 2) + " \u00a78| \u00a7f\u041f\u043e\u0442\u0435\u043d\u0446\u0438\u0430\u043b: \u00a7d" + this.data.getInt(base + ".potential", 0));
        player.sendMessage("\u00a7f\u041f\u043e\u043b\u0443\u0447\u0435\u043d\u043e: \u00a77" + this.data.getString(base + ".source", "unknown"));
        player.sendMessage("\u00a7fID: \u00a77" + id);
    }

    private void releaseBeast(Player player, String id) {
        if (!this.hasBeast(player, id)) {
            player.sendMessage("\u00a7c\u0421\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u043e.");
            return;
        }
        Map<Integer, Entity> companions = this.activeCompanions.get(player.getUniqueId());
        if (companions != null) {
            for (int slot = 1; slot <= 3; ++slot) {
                Entity active;
                if (!id.equals(this.data.getString(this.playerPath(player) + ".team." + slot, "")) || (active = companions.remove(slot)) == null || active.isClosed()) continue;
                active.close();
            }
            if (companions.isEmpty()) {
                this.activeCompanions.remove(player.getUniqueId());
            }
        }
        String base = this.beastPath(player, id);
        this.data.remove(base);
        for (int slot = 1; slot <= 3; ++slot) {
            if (!id.equals(this.data.getString(this.playerPath(player) + ".team." + slot, ""))) continue;
            this.data.remove(this.playerPath(player) + ".team." + slot);
        }
        this.data.save();
        player.sendMessage("\u00a7e\u0421\u0443\u0449\u0435\u0441\u0442\u0432\u043e \u0443\u0434\u0430\u043b\u0435\u043d\u043e \u0438\u0437 \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u0438.");
    }

    private void giveOrb(CommandSender sender, String[] args) {
        Player target = this.getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("\u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        int amount = 1;
        if (args.length >= 3) {
            try {
                amount = Math.max(1, Math.min(64, Integer.parseInt(args[2])));
            }
            catch (NumberFormatException ex) {
                sender.sendMessage("\u00a7c\u041a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e \u0434\u043e\u043b\u0436\u043d\u043e \u0431\u044b\u0442\u044c \u0447\u0438\u0441\u043b\u043e\u043c.");
                return;
            }
        }
        Item orb = Item.get((int)368, (Integer)0, (int)amount);
        orb.setCustomName(ORB_NAME);
        orb.setLore(new String[]{"\u00a77\u041d\u0430\u0436\u043c\u0438 \u043f\u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0443, \u0447\u0442\u043e\u0431\u044b \u043f\u043e\u043f\u044b\u0442\u0430\u0442\u044c\u0441\u044f \u043f\u0440\u0438\u0440\u0443\u0447\u0438\u0442\u044c \u0435\u0433\u043e.", "\u00a78NEXORA: BEASTS"});
        giveOrDrop(target, orb, "admin capture spheres");
        sender.sendMessage("\u00a7a\u0412\u044b\u0434\u0430\u043d\u043e \u043b\u043e\u0432\u0447\u0438\u0445 \u0441\u0444\u0435\u0440: " + amount + " \u0438\u0433\u0440\u043e\u043a\u0443 " + target.getName() + ".");
    }

    private void giveEgg(CommandSender sender, String[] args) {
        Player target = this.getServer().getPlayer(args[1]);
        if (target == null) {
            sender.sendMessage("\u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        String species = args[2];
        String rarity = args[3].toLowerCase(Locale.ROOT);
        if (!species.equalsIgnoreCase("random") && !SAFE_ID.matcher(species).matches()) {
            sender.sendMessage("\u00a7c\u0412\u0438\u0434 \u0434\u043e\u043b\u0436\u0435\u043d \u0441\u043e\u0434\u0435\u0440\u0436\u0430\u0442\u044c \u0442\u043e\u043b\u044c\u043a\u043e \u043b\u0430\u0442\u0438\u043d\u0438\u0446\u0443, \u0446\u0438\u0444\u0440\u044b, _ \u0438\u043b\u0438 -.");
            return;
        }
        if (!this.isRarity(rarity)) {
            sender.sendMessage("\u00a7c\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u0430\u044f \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u044c. \u0418\u0441\u043f\u043e\u043b\u044c\u0437\u0443\u0439: " + String.join((CharSequence)", ", RARITIES));
            return;
        }
        giveOrDrop(target, this.createEgg(species, rarity), "admin egg");
        sender.sendMessage("\u00a7a\u0412\u044b\u0434\u0430\u043d\u043e " + this.rarityColor(rarity) + this.rarityName(rarity) + "\u00a7a \u044f\u0439\u0446\u043e \u0438\u0433\u0440\u043e\u043a\u0443 " + target.getName() + ".");
    }

    private void giveOrDrop(Player target, Item item, String source) {
        if (target == null || item == null || item.isNull()) return;
        Item[] leftovers = target.getInventory().addItem(item);
        if (leftovers == null) return;
        for (Item leftover : leftovers) {
            if (leftover == null || leftover.isNull()) continue;
            target.getLevel().dropItem(target, leftover, null, true, 40);
            getLogger().warning("Не поместился предмет (" + source + ") игроку " + target.getName()
                    + "; остаток выброшен рядом с ним.");
        }
    }

    private Item createEgg(String species, String rarity) {
        Item egg = Item.get((int)344, (Integer)0, (int)1);
        egg.setCustomName(EGG_PREFIX + this.rarityColor(rarity) + this.rarityName(rarity));
        egg.setLore(new String[]{"\u00a77\u0412\u0438\u0434: \u00a7f" + species, "\u00a77\u0420\u0435\u0434\u043a\u043e\u0441\u0442\u044c: " + this.rarityColor(rarity) + this.rarityName(rarity), "\u00a7e\u041d\u0430\u0436\u043c\u0438 \u041f\u041a\u041c, \u0447\u0442\u043e\u0431\u044b \u0432\u044b\u043b\u0443\u043f\u0438\u0442\u044c \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e", "\u00a70NEXORA_SPECIES:" + species, "\u00a70NEXORA_RARITY:" + rarity, "\u00a78NEXORA: BEASTS"});
        return egg;
    }

    private void giveEggShowcase(CommandSender sender, String playerName) {
        Player target = this.getServer().getPlayer(playerName);
        if (target == null) {
            sender.sendMessage("\u00a7c\u0418\u0433\u0440\u043e\u043a \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d \u0438\u043b\u0438 \u043d\u0435 \u0432 \u0441\u0435\u0442\u0438.");
            return;
        }
        for (String rarity : RARITIES) {
            giveOrDrop(target, this.createEgg("random", rarity), "admin egg showcase");
        }
        sender.sendMessage("\u00a7a\u0412\u044b\u0434\u0430\u043d \u043d\u0430\u0431\u043e\u0440 \u0438\u0437 10 \u044f\u0438\u0446 NEXORA \u0438\u0433\u0440\u043e\u043a\u0443 " + target.getName() + ".");
        target.sendMessage("\u00a76\u0422\u0435\u0431\u0435 \u0432\u044b\u0434\u0430\u043d \u043d\u0430\u0431\u043e\u0440 \u0434\u043b\u044f \u043f\u0440\u043e\u0441\u043c\u043e\u0442\u0440\u0430 \u0432\u0441\u0435\u0445 10 \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0435\u0439 \u044f\u0438\u0446 NEXORA!");
    }

    private void showEggCatalog(CommandSender sender) {
        sender.sendMessage("\u00a76\u00a7l\u042f\u0439\u0446\u0430 NEXORA \u2014 \u043a\u0430\u0442\u0430\u043b\u043e\u0433 \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0435\u0439");
        for (int i = 0; i < RARITIES.length; ++i) {
            sender.sendMessage("\u00a78\u2022 " + RARITY_COLORS[i] + RARITY_NAMES[i] + " \u00a77(" + RARITIES[i] + ")");
        }
        sender.sendMessage("\u00a77\u0410\u0434\u043c\u0438\u043d\u0438\u0441\u0442\u0440\u0430\u0442\u043e\u0440 \u043c\u043e\u0436\u0435\u0442 \u0432\u044b\u0434\u0430\u0442\u044c \u043d\u0430\u0431\u043e\u0440: \u00a7f/beasts giveeggs <\u0438\u0433\u0440\u043e\u043a>");
    }

    private String rollEggSpecies(String rarity, Player player) {
        String[] stringArray;
        switch (rarity) {
            case "common": {
                String[] stringArray2 = new String[3];
                stringArray2[0] = "Wolf";
                stringArray2[1] = "Rabbit";
                stringArray = stringArray2;
                stringArray2[2] = "Cat";
                break;
            }
            case "uncommon": {
                String[] stringArray3 = new String[3];
                stringArray3[0] = "Fox";
                stringArray3[1] = "Parrot";
                stringArray = stringArray3;
                stringArray3[2] = "Ocelot";
                break;
            }
            case "rare": {
                String[] stringArray4 = new String[3];
                stringArray4[0] = "Bee";
                stringArray4[1] = "Turtle";
                stringArray = stringArray4;
                stringArray4[2] = "Dolphin";
                break;
            }
            case "epic": {
                String[] stringArray5 = new String[3];
                stringArray5[0] = "Axolotl";
                stringArray5[1] = "Panda";
                stringArray = stringArray5;
                stringArray5[2] = "Horse";
                break;
            }
            case "legendary": {
                String[] stringArray6 = new String[4];
                stringArray6[0] = "Wolf";
                stringArray6[1] = "Fox";
                stringArray6[2] = "Axolotl";
                stringArray = stringArray6;
                stringArray6[3] = "Panda";
                break;
            }
            case "mythic": {
                String[] stringArray7 = new String[4];
                stringArray7[0] = "Bee";
                stringArray7[1] = "Dolphin";
                stringArray7[2] = "Horse";
                stringArray = stringArray7;
                stringArray7[3] = "PolarBear";
                break;
            }
            case "ancient": {
                String[] stringArray8 = new String[4];
                stringArray8[0] = "PolarBear";
                stringArray8[1] = "Panda";
                stringArray8[2] = "Axolotl";
                stringArray = stringArray8;
                stringArray8[3] = "Turtle";
                break;
            }
            case "divine": {
                String[] stringArray9 = new String[4];
                stringArray9[0] = "Horse";
                stringArray9[1] = "Dolphin";
                stringArray9[2] = "Parrot";
                stringArray = stringArray9;
                stringArray9[3] = "PolarBear";
                break;
            }
            case "forbidden": {
                String[] stringArray10 = new String[4];
                stringArray10[0] = "Fox";
                stringArray10[1] = "Bee";
                stringArray10[2] = "Ocelot";
                stringArray = stringArray10;
                stringArray10[3] = "PolarBear";
                break;
            }
            case "absolute": {
                String[] stringArray11 = new String[4];
                stringArray11[0] = "Wolf";
                stringArray11[1] = "Axolotl";
                stringArray11[2] = "Panda";
                stringArray = stringArray11;
                stringArray11[3] = "PolarBear";
                break;
            }
            default: {
                stringArray = RANDOM_SPECIES;
            }
        }
        String[] pool = stringArray;
        String previous = this.data.getString(this.playerPath(player) + ".lastEggSpecies", "");
        ArrayList<String> choices = new ArrayList<String>();
        for (String candidate : pool) {
            if (candidate.equalsIgnoreCase(previous)) continue;
            choices.add(candidate);
        }
        if (choices.isEmpty()) {
            choices.addAll(List.of(pool));
        }
        String chosen = (String)choices.get(ThreadLocalRandom.current().nextInt(choices.size()));
        this.data.set(this.playerPath(player) + ".lastEggSpecies", (Object)chosen);
        this.data.save();
        return chosen;
    }

    private String addBeast(Player player, String species, String rarity, String source) {
        String id;
        while (this.hasBeast(player, id = UUID.randomUUID().toString().substring(0, 8))) {
        }
        String base = this.beastPath(player, id);
        this.data.set(base + ".species", (Object)species);
        this.data.set(base + ".rarity", (Object)rarity);
        this.data.set(base + ".level", (Object)1);
        this.data.set(base + ".xp", (Object)0);
        this.data.set(base + ".upgradePoints", (Object)0);
        this.data.set(base + ".ultimateLevel", (Object)0);
        this.data.set(base + ".bonus.vitality", (Object)0);
        this.data.set(base + ".bonus.power", (Object)0);
        this.data.set(base + ".bonus.defense", (Object)0);
        this.data.set(base + ".source", (Object)source);
        this.data.set(base + ".potential", (Object)ThreadLocalRandom.current().nextInt(0, 6));
        this.data.set(base + ".created", (Object)System.currentTimeMillis());
        this.data.save();
        return id;
    }

    private void openBeastUpgradeMenu(Player player, String id) {
        if (!this.hasBeast(player, id)) {
            this.openCollectionMenu(player);
            return;
        }
        String base = this.beastPath(player, id);
        int points = this.data.getInt(base + ".upgradePoints", 0);
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a70\u0420\u0410\u0417\u0412\u0418\u0422\u0418\u0415 \u041f\u0418\u0422\u041e\u041c\u0426\u0410", "\u00a77\u0421\u0432\u043e\u0431\u043e\u0434\u043d\u044b\u0435 \u043e\u0447\u043a\u0438: \u00a7e" + points + "\n\n\u00a7c\u2764 \u00a7f\u0416\u0438\u0432\u0443\u0447\u0435\u0441\u0442\u044c: \u00a7c" + this.stat(base, "vitality", 20) + "\n\u00a76\u2694 \u00a7f\u0421\u0438\u043b\u0430: \u00a76" + this.stat(base, "power", 5) + "\n\u00a7b\u2b1f \u00a7f\u0417\u0430\u0449\u0438\u0442\u0430: \u00a7b" + this.stat(base, "defense", 2) + "\n\n\u00a78\u0416\u0438\u0432\u0443\u0447\u0435\u0441\u0442\u044c \u0438 \u0437\u0430\u0449\u0438\u0442\u0430 \u0443\u043c\u0435\u043d\u044c\u0448\u0430\u044e\u0442 \u0432\u0445\u043e\u0434\u044f\u0449\u0438\u0439 \u0443\u0440\u043e\u043d. \u0421\u0438\u043b\u0430 \u043f\u043e\u0432\u044b\u0448\u0430\u0435\u0442 \u0443\u0440\u043e\u043d \u043f\u0438\u0442\u043e\u043c\u0446\u0430.");
        form.addButton(new ElementButton("\u00a7l\u00a7c\u2764 \u0416\u0418\u0412\u0423\u0427\u0415\u0421\u0422\u042c\n\u00a78+4 \u043a \u0436\u0438\u0432\u0443\u0447\u0435\u0441\u0442\u0438 \u0437\u0430 \u043e\u0447\u043a\u043e"));
        form.addButton(new ElementButton("\u00a7l\u00a76\u2694 \u0421\u0418\u041b\u0410\n\u00a78+2 \u043a \u0443\u0440\u043e\u043d\u0443 \u0437\u0430 \u043e\u0447\u043a\u043e"));
        form.addButton(new ElementButton("\u00a7l\u00a7b\u2b1f \u0417\u0410\u0429\u0418\u0422\u0410\n\u00a78+2 \u043a \u0437\u0430\u0449\u0438\u0442\u0435 \u0437\u0430 \u043e\u0447\u043a\u043e"));
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            switch (form.getResponse().getClickedButtonId()) {
                case 0: {
                    this.upgradeBeastStat(player, id, "vitality");
                    break;
                }
                case 1: {
                    this.upgradeBeastStat(player, id, "power");
                    break;
                }
                case 2: {
                    this.upgradeBeastStat(player, id, "defense");
                    break;
                }
                default: {
                    this.openBeastCard(player, id);
                    return;
                }
            }
            this.openBeastUpgradeMenu(player, id);
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void openUltimateUpgradeMenu(Player player, String id) {
        if (!this.hasBeast(player, id)) {
            this.openCollectionMenu(player);
            return;
        }
        String base = this.beastPath(player, id);
        int level = Math.max(0, Math.min(5, this.data.getInt(base + ".ultimateLevel", 0)));
        int points = this.data.getInt(base + ".upgradePoints", 0);
        String species = this.data.getString(base + ".species", "wolf").toLowerCase(Locale.ROOT);
        FormWindowSimple form = new FormWindowSimple("\u00a7l\u00a75\u0423\u041b\u0423\u0427\u0428\u0415\u041d\u0418\u0415 \u041f\u0420\u041e\u0411\u0423\u0416\u0414\u0415\u041d\u0418\u042f", "\u00a77\u0423\u043b\u044c\u0442\u0430: \u00a7d" + this.ultimateName(species) + "\n\u00a77\u0422\u0435\u043a\u0443\u0449\u0438\u0439 \u0443\u0440\u043e\u0432\u0435\u043d\u044c: \u00a7f" + level + "/5\n\u00a77\u041e\u0447\u043a\u0438 \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f: \u00a7e" + points + "\n\n\u00a7a\u041a\u0430\u0436\u0434\u044b\u0439 \u0443\u0440\u043e\u0432\u0435\u043d\u044c: +15% \u0443\u0440\u043e\u043d\u0430, +0.5 \u0431\u043b\u043e\u043a\u0430 \u0440\u0430\u0434\u0438\u0443\u0441\u0430 \u0438 -2 \u0441\u0435\u043a. \u043f\u0435\u0440\u0435\u0437\u0430\u0440\u044f\u0434\u043a\u0438.\n\u00a78\u0421\u0442\u043e\u0438\u043c\u043e\u0441\u0442\u044c \u0441\u043b\u0435\u0434\u0443\u044e\u0449\u0435\u0433\u043e \u0443\u0440\u043e\u0432\u043d\u044f: 2 \u043e\u0447\u043a\u0430 \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f." + (level >= 5 ? "\n\n\u00a76\u041c\u0430\u043a\u0441\u0438\u043c\u0430\u043b\u044c\u043d\u044b\u0439 \u0443\u0440\u043e\u0432\u0435\u043d\u044c \u0434\u043e\u0441\u0442\u0438\u0433\u043d\u0443\u0442." : ""));
        if (level < 5) {
            form.addButton(new ElementButton("\u00a7d\u2739 \u0423\u041b\u0423\u0427\u0428\u0418\u0422\u042c \u0414\u041e \u0423\u0420. " + (level + 1) + "\n\u00a78\u041f\u043e\u0442\u0440\u0430\u0442\u0438\u0442\u044c 2 \u043e\u0447\u043a\u0430"));
        }
        form.addButton(new ElementButton("\u00a77\u2190 \u041d\u0410\u0417\u0410\u0414"));
        form.addHandler(FormResponseHandler.withoutPlayer(ignored -> {
            if (form.wasClosed()) {
                return;
            }
            int selected = form.getResponse().getClickedButtonId();
            if (selected == 0 && level < 5) {
                int currentPoints = this.data.getInt(base + ".upgradePoints", 0);
                int currentLevel = this.data.getInt(base + ".ultimateLevel", 0);
                if (currentPoints >= 2 && currentLevel < 5) {
                    this.data.set(base + ".upgradePoints", (Object)(currentPoints - 2));
                    this.data.set(base + ".ultimateLevel", (Object)(currentLevel + 1));
                    this.data.save();
                    player.sendMessage("\u00a7d\u2739 \u041f\u0440\u043e\u0431\u0443\u0436\u0434\u0435\u043d\u0438\u0435 \u0443\u0441\u0438\u043b\u0435\u043d\u043e \u0434\u043e \u0443\u0440\u043e\u0432\u043d\u044f " + (currentLevel + 1) + "!");
                } else {
                    player.sendMessage("\u00a7c\u041d\u0443\u0436\u043d\u043e 2 \u043e\u0447\u043a\u0430 \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f.");
                }
                this.openUltimateUpgradeMenu(player, id);
            } else {
                this.openBeastCard(player, id);
            }
        }));
        player.showFormWindow((FormWindow)form);
    }

    private void upgradeBeastStat(Player player, String id, String stat) {
        if (!this.hasBeast(player, id)) {
            return;
        }
        String base = this.beastPath(player, id);
        int points = this.data.getInt(base + ".upgradePoints", 0);
        if (points <= 0) {
            player.sendMessage("\u00a7c\u041d\u0435\u0442 \u0441\u0432\u043e\u0431\u043e\u0434\u043d\u044b\u0445 \u043e\u0447\u043a\u043e\u0432 \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f. \u041f\u043e\u043b\u0443\u0447\u0430\u0439 \u0431\u043e\u0435\u0432\u043e\u0439 \u043e\u043f\u044b\u0442, \u0447\u0442\u043e\u0431\u044b \u043f\u043e\u0432\u044b\u0448\u0430\u0442\u044c \u0443\u0440\u043e\u0432\u0435\u043d\u044c.");
            return;
        }
        if (!List.of("vitality", "power", "defense").contains(stat)) {
            return;
        }
        this.data.set(base + ".upgradePoints", (Object)(points - 1));
        this.data.set(base + ".bonus." + stat, (Object)(this.data.getInt(base + ".bonus." + stat, 0) + (stat.equals("vitality") ? 4 : 2)));
        this.data.save();
        player.sendMessage("\u00a7a\u0425\u0430\u0440\u0430\u043a\u0442\u0435\u0440\u0438\u0441\u0442\u0438\u043a\u0430 \u043f\u0438\u0442\u043e\u043c\u0446\u0430 \u0443\u043b\u0443\u0447\u0448\u0435\u043d\u0430!");
    }

    private void gainBeastXp(Player owner, String id, int amount) {
        int[] milestones;
        if (amount <= 0 || !this.hasBeast(owner, id)) {
            return;
        }
        String base = this.beastPath(owner, id);
        int oldLevel = Math.max(1, this.data.getInt(base + ".level", 1));
        if (oldLevel >= 100) {
            return;
        }
        int level = oldLevel;
        int xp = this.data.getInt(base + ".xp", 0) + amount;
        int gainedLevels = 0;
        while (level < 100 && xp >= this.xpToNext(level)) {
            xp -= this.xpToNext(level);
            ++level;
            ++gainedLevels;
        }
        if (level >= 100) {
            xp = 0;
        }
        int milestoneRewards = 0;
        for (int milestone : milestones = new int[]{10, 25, 50, 75, 100}) {
            if (oldLevel >= milestone || level < milestone) continue;
            milestoneRewards += 2;
        }
        this.data.set(base + ".level", (Object)level);
        this.data.set(base + ".xp", (Object)xp);
        if (gainedLevels > 0 || milestoneRewards > 0) {
            int reward = gainedLevels + milestoneRewards;
            this.data.set(base + ".upgradePoints", (Object)(this.data.getInt(base + ".upgradePoints", 0) + reward));
            owner.sendMessage("\u00a76\u00a7l\u041f\u0418\u0422\u041e\u041c\u0415\u0426 \u0421\u0422\u0410\u041b \u0421\u0418\u041b\u042c\u041d\u0415\u0415! \u00a7e" + this.prettySpecies(this.data.getString(base + ".species", "unknown")) + " \u00a77\u043f\u043e\u043b\u0443\u0447\u0438\u043b \u0443\u0440\u043e\u0432\u0435\u043d\u044c " + level + " \u0438 \u00a7e+" + reward + " \u00a77\u043e\u0447\u043a. \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f.");
        }
        if (milestoneRewards > 0) {
            owner.sendMessage("\u00a7d\u2726 \u042d\u0412\u041e\u041b\u042e\u0426\u0418\u042f! \u00a7f" + this.prettySpecies(this.data.getString(base + ".species", "unknown")) + " \u00a77\u0434\u043e\u0441\u0442\u0438\u0433 \u0441\u0442\u0430\u0434\u0438\u0438 \u00ab" + this.evolutionRank(level) + "\u00bb \u0438 \u043f\u043e\u043b\u0443\u0447\u0438\u043b \u00a7e+" + milestoneRewards + " \u00a77\u0434\u043e\u043f. \u043e\u0447\u043a\u0430 \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f!");
        }
        this.data.save();
    }

    private String evolutionRank(int level) {
        if (level >= 100) {
            return "\u0410\u0431\u0441\u043e\u043b\u044e\u0442\u043d\u044b\u0439 \u0437\u0432\u0435\u0440\u044c";
        }
        if (level >= 75) {
            return "\u041f\u0440\u043e\u0431\u0443\u0436\u0434\u0451\u043d\u043d\u044b\u0439";
        }
        if (level >= 50) {
            return "\u0412\u043e\u0437\u043d\u0435\u0441\u0451\u043d\u043d\u044b\u0439";
        }
        if (level >= 25) {
            return "\u0417\u0430\u043a\u0430\u043b\u0451\u043d\u043d\u044b\u0439";
        }
        if (level >= 10) {
            return "\u042e\u043d\u044b\u0439 \u0431\u043e\u0435\u0446";
        }
        return "\u0414\u0435\u0442\u0451\u043d\u044b\u0448";
    }

    private int xpToNext(int level) {
        return 50 + Math.max(1, level) * 50;
    }

    private int rarityIndex(String rarity) {
        for (int i = 0; i < RARITIES.length; ++i) {
            if (!RARITIES[i].equals(rarity)) continue;
            return i;
        }
        return 0;
    }

    private int stat(String base, String key, int fallback) {
        int level = Math.max(1, this.data.getInt(base + ".level", 1));
        int tier = this.rarityIndex(this.data.getString(base + ".rarity", "common"));
        int potential = this.data.getInt(base + ".potential", 0);
        int baseStat = switch (key) {
            case "vitality" -> 20 + tier * 8 + (level - 1) * 4 + potential * 2;
            case "power" -> 5 + tier * 3 + (level - 1) * 2 + potential;
            case "defense" -> 2 + tier * 2 + (level - 1) + potential / 2;
            default -> fallback;
        };
        return baseStat + this.data.getInt(base + ".bonus." + key, 0);
    }

    private String stripColors(String value) {
        return value.replaceAll("(?i)\u00a7[0-9A-FK-OR]", "");
    }

    private String rollWildRarity() {
        int roll = ThreadLocalRandom.current().nextInt(1000);
        int sum = 0;
        for (int i = 0; i < WILD_RARITY_WEIGHTS.length; ++i) {
            if (roll >= (sum += WILD_RARITY_WEIGHTS[i])) continue;
            return RARITIES[i];
        }
        return "common";
    }

    private void consumeOne(Player player, Item item) {
        int count = item.getCount();
        if (count <= 1) {
            player.getInventory().setItemInHand(Item.get((int)0, (Integer)0, (int)0));
        } else {
            item.setCount(count - 1);
            player.getInventory().setItemInHand(item);
        }
    }

    private Map<String, Object> collection(Player player) {
        return this.data.getSection(this.playerPath(player) + ".collection");
    }

    private boolean hasBeast(Player player, String id) {
        return this.data.exists(this.beastPath(player, id) + ".species");
    }

    private int collectionSize(Player player) {
        return this.collection(player).size();
    }

    private int teamCount(Player player) {
        int count = 0;
        for (int slot = 1; slot <= 3; ++slot) {
            String id = this.data.getString(this.playerPath(player) + ".team." + slot, "");
            if (id.isEmpty() || !this.hasBeast(player, id)) continue;
            ++count;
        }
        return count;
    }

    private String playerPath(Player player) {
        return "players." + player.getUniqueId().toString();
    }

    private String beastPath(Player player, String id) {
        return this.playerPath(player) + ".collection." + id;
    }

    private boolean requirePlayer(CommandSender sender) {
        if (sender instanceof Player) {
            return true;
        }
        sender.sendMessage("\u00a7c\u042d\u0442\u0430 \u043a\u043e\u043c\u0430\u043d\u0434\u0430 \u0434\u043e\u0441\u0442\u0443\u043f\u043d\u0430 \u0442\u043e\u043b\u044c\u043a\u043e \u0438\u0433\u0440\u043e\u043a\u0443.");
        return false;
    }

    private boolean requireAdmin(CommandSender sender) {
        if (hasUnifiedPermission(sender, "nexora.beasts.admin")) {
            return true;
        }
        sender.sendMessage("\u00a7c\u041d\u0435\u0434\u043e\u0441\u0442\u0430\u0442\u043e\u0447\u043d\u043e \u043f\u0440\u0430\u0432.");
        return false;
    }

    private boolean isRarity(String rarity) {
        for (String value : RARITIES) {
            if (!value.equals(rarity)) continue;
            return true;
        }
        return false;
    }

    private String rarityName(String rarity) {
        for (int i = 0; i < RARITIES.length; ++i) {
            if (!RARITIES[i].equals(rarity)) continue;
            return RARITY_NAMES[i];
        }
        return RARITY_NAMES[0];
    }

    private String rarityColor(String rarity) {
        for (int i = 0; i < RARITIES.length; ++i) {
            if (!RARITIES[i].equals(rarity)) continue;
            return RARITY_COLORS[i];
        }
        return "\u00a77";
    }

    private String rarityPrefix(String rarity) {
        String[] stringArray;
        int rarityIndex = 0;
        for (int i = 0; i < RARITIES.length; ++i) {
            if (!RARITIES[i].equalsIgnoreCase(rarity)) continue;
            rarityIndex = i;
            break;
        }
        String label = RARITY_NAMES[rarityIndex].toUpperCase(Locale.ROOT);
        if (this.getConfig().getBoolean("gradient-glyphs", false)) {
            int offset = 0;
            for (int i = 0; i < rarityIndex; ++i) {
                offset += RARITY_NAMES[i].length();
            }
            StringBuilder glyphs = new StringBuilder("\u00a7f");
            for (int j = 0; j < label.length(); ++j) {
                glyphs.append((char)(57856 + offset + j));
            }
            return glyphs.append("\u00a7r").toString();
        }
        switch (rarityIndex) {
            case 1: {
                String[] stringArray2 = new String[2];
                stringArray2[0] = "\u00a7a";
                stringArray = stringArray2;
                stringArray2[1] = "\u00a72";
                break;
            }
            case 2: {
                String[] stringArray3 = new String[2];
                stringArray3[0] = "\u00a7b";
                stringArray = stringArray3;
                stringArray3[1] = "\u00a73";
                break;
            }
            case 3: {
                String[] stringArray4 = new String[2];
                stringArray4[0] = "\u00a7d";
                stringArray = stringArray4;
                stringArray4[1] = "\u00a75";
                break;
            }
            case 4: {
                String[] stringArray5 = new String[3];
                stringArray5[0] = "\u00a7e";
                stringArray5[1] = "\u00a76";
                stringArray = stringArray5;
                stringArray5[2] = "\u00a7c";
                break;
            }
            case 5: {
                String[] stringArray6 = new String[2];
                stringArray6[0] = "\u00a7d";
                stringArray = stringArray6;
                stringArray6[1] = "\u00a7c";
                break;
            }
            case 6: {
                String[] stringArray7 = new String[2];
                stringArray7[0] = "\u00a7b";
                stringArray = stringArray7;
                stringArray7[1] = "\u00a73";
                break;
            }
            case 7: {
                String[] stringArray8 = new String[2];
                stringArray8[0] = "\u00a7f";
                stringArray = stringArray8;
                stringArray8[1] = "\u00a7e";
                break;
            }
            case 8: {
                String[] stringArray9 = new String[2];
                stringArray9[0] = "\u00a7c";
                stringArray = stringArray9;
                stringArray9[1] = "\u00a74";
                break;
            }
            case 9: {
                String[] stringArray10 = new String[2];
                stringArray10[0] = "\u00a7f";
                stringArray = stringArray10;
                stringArray10[1] = "\u00a7d";
                break;
            }
            default: {
                String[] stringArray11 = new String[1];
                stringArray = stringArray11;
                stringArray11[0] = "\u00a77";
            }
        }
        String[] gradient = stringArray;
        StringBuilder result = new StringBuilder("\u00a7l\u2726 ");
        int index = 0;
        int length = Math.max(1, label.codePointCount(0, label.length()));
        for (int codePoint : label.codePoints().toArray()) {
            int color = Math.min(gradient.length - 1, index * gradient.length / length);
            result.append(gradient[color]).appendCodePoint(codePoint);
            ++index;
        }
        return result.append("\u00a7r").toString();
    }

    private String normalizeSpecies(String species) {
        String value = species.trim().replace(' ', '_').toLowerCase(Locale.ROOT);
        return value.isEmpty() ? "unknown" : value;
    }

    private String prettySpecies(String species) {
        if (species.equalsIgnoreCase("polarbear")) {
            return "Polar Bear";
        }
        if (species.equalsIgnoreCase("dragon")) {
            return "\u0414\u0440\u0430\u043a\u043e\u043d";
        }
        String value = species.replace('_', ' ');
        if (value.isEmpty()) {
            return "\u041d\u0435\u0438\u0437\u0432\u0435\u0441\u0442\u043d\u043e\u0435 \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e";
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("\u00a76\u00a7lNEXORA: BEASTS");
        sender.sendMessage("\u00a7e/beasts eggs \u00a77\u2014 \u043a\u0430\u0442\u0430\u043b\u043e\u0433 10 \u0440\u0435\u0434\u043a\u043e\u0441\u0442\u0435\u0439 \u044f\u0438\u0446");
        sender.sendMessage("\u00a7e/beasts collection \u00a77\u2014 \u043e\u0442\u043a\u0440\u044b\u0442\u044c \u043a\u043e\u043b\u043b\u0435\u043a\u0446\u0438\u044e");
        sender.sendMessage("\u00a7d/beastaura \u00a77\u2014 \u043e\u0442\u0434\u0435\u043b\u044c\u043d\u043e\u0435 \u043c\u0435\u043d\u044e \u0430\u0443\u0440 (\u0432\u043a\u043b/\u0432\u044b\u043a\u043b \u0438 \u0432\u044b\u0431\u043e\u0440 \u044d\u0444\u0444\u0435\u043a\u0442\u0430)");
        sender.sendMessage("\u00a7e/beasts team \u00a77\u2014 \u043f\u043e\u043a\u0430\u0437\u0430\u0442\u044c \u0430\u043a\u0442\u0438\u0432\u043d\u0443\u044e \u043a\u043e\u043c\u0430\u043d\u0434\u0443");
        sender.sendMessage("\u00a7e/beasts team <1-3> <ID> \u00a77\u2014 \u043d\u0430\u0437\u043d\u0430\u0447\u0438\u0442\u044c \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e");
        sender.sendMessage("\u00a7e/beasts summon \u00a77\u2014 \u043f\u0440\u0438\u0437\u0432\u0430\u0442\u044c \u0430\u043a\u0442\u0438\u0432\u043d\u0443\u044e \u043a\u043e\u043c\u0430\u043d\u0434\u0443");
        sender.sendMessage("\u00a7e/beasts recall \u00a77\u2014 \u043e\u0442\u043e\u0437\u0432\u0430\u0442\u044c \u043f\u0438\u0442\u043e\u043c\u0446\u0435\u0432");
        sender.sendMessage("\u00a7d/beasts ultimate <1-3> \u00a77\u2014 \u0443\u043b\u044c\u0442\u0430 \u043f\u0440\u0438\u0437\u0432\u0430\u043d\u043d\u043e\u0433\u043e \u043f\u0438\u0442\u043e\u043c\u0446\u0430 (45 \u0441\u0435\u043a.)");
        sender.sendMessage("\u00a7e/beasts info <ID> \u00a77\u2014 \u0438\u043d\u0444\u043e\u0440\u043c\u0430\u0446\u0438\u044f \u043e \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u0435");
        sender.sendMessage("\u00a7e/beasts upgrade <ID> \u00a77\u2014 \u0440\u0430\u0441\u043f\u0440\u0435\u0434\u0435\u043b\u0438\u0442\u044c \u043e\u0447\u043a\u0438 \u0440\u0430\u0437\u0432\u0438\u0442\u0438\u044f \u043f\u0438\u0442\u043e\u043c\u0446\u0430");
        sender.sendMessage("\u00a7e/beasts release <ID> \u00a77\u2014 \u043e\u0442\u043f\u0443\u0441\u0442\u0438\u0442\u044c \u0441\u0443\u0449\u0435\u0441\u0442\u0432\u043e");
        if (hasUnifiedPermission(sender, "nexora.beasts.admin")) {
            sender.sendMessage("\u00a7c/beasts giveorb <\u0438\u0433\u0440\u043e\u043a> [\u043a\u043e\u043b\u0438\u0447\u0435\u0441\u0442\u0432\u043e] \u00a77\u2014 \u0432\u044b\u0434\u0430\u0442\u044c \u0441\u0444\u0435\u0440\u044b");
            sender.sendMessage("\u00a7c/beasts giveegg <\u0438\u0433\u0440\u043e\u043a> <\u0432\u0438\u0434|random> <\u0440\u0435\u0434\u043a\u043e\u0441\u0442\u044c> \u00a77\u2014 \u0432\u044b\u0434\u0430\u0442\u044c \u044f\u0439\u0446\u043e");
            sender.sendMessage("\u00a7c/beasts giveeggs <\u0438\u0433\u0440\u043e\u043a> \u00a77\u2014 \u0432\u044b\u0434\u0430\u0442\u044c \u043d\u0430\u0431\u043e\u0440 \u0438\u0437 10 \u044f\u0438\u0446");
        }
    }
}

