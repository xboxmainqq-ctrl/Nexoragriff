package ru.nexora.sphere;

import cn.nukkit.Player;
import cn.nukkit.command.Command;
import cn.nukkit.command.CommandSender;
import cn.nukkit.level.Level;
import cn.nukkit.level.particle.DustParticle;
import cn.nukkit.math.Vector3;
import cn.nukkit.plugin.Plugin;
import cn.nukkit.plugin.PluginBase;
import cn.nukkit.scheduler.TaskHandler;
import cn.nukkit.utils.Config;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A rotating 4D sphere made of dust particles that follows the players who switched it on.
 * Command: /sphere [on|off|reload] [player].
 */
public final class NEXORASphere extends PluginBase {
    /** Players who have the effect on. Kept in players.yml, so it survives a restart. */
    private final Set<UUID> enabled = new LinkedHashSet<>();
    private Config store;
    private TaskHandler task;

    private Hypersphere sphere;
    private int[] near = {56, 225, 255};
    private int[] far = {255, 79, 216};
    private double radius;
    private double heightOffset;
    private double speedXw;
    private double speedYw;
    private double speedZw;
    private double spin;
    private double pulse;
    private int intervalTicks;
    private int maxPoints;

    /** Current turn of the picture, in radians. Shared by all players. */
    private double angleXw;
    private double angleYw;
    private double angleZw;
    private double angleSpin;
    private double clock;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        store = new Config(new File(getDataFolder(), "players.yml"), Config.YAML);
        for (String id : store.getStringList("enabled")) {
            try {
                enabled.add(UUID.fromString(id));
            } catch (IllegalArgumentException ignored) {
                // A broken line in players.yml is skipped.
            }
        }
        applyConfig();
        getLogger().info("NEXORA_Sphere включён: 4D-сфера из частиц, /sphere.");
    }

    @Override
    public void onDisable() {
        if (task != null) {
            task.cancel();
        }
    }

    /** Reads config.yml, builds the point set again and restarts the repeating task with the new interval. */
    private void applyConfig() {
        reloadConfig();
        Config cfg = getConfig();
        radius = clamp(cfg.getDouble("radius", 2.2), 0.5, 12.0);
        heightOffset = cfg.getDouble("height-offset", 1.0);
        speedXw = cfg.getDouble("speed-xw", 0.7);
        speedYw = cfg.getDouble("speed-yw", 0.45);
        speedZw = cfg.getDouble("speed-zw", 0.3);
        spin = cfg.getDouble("spin", 0.6);
        pulse = clamp(cfg.getDouble("pulse", 0.08), 0.0, 0.5);
        intervalTicks = Math.max(1, cfg.getInt("interval-ticks", 4));
        maxPoints = Math.max(8, cfg.getInt("max-points", 400));
        near = readColor(cfg.getIntegerList("color-near"), new int[]{56, 225, 255});
        far = readColor(cfg.getIntegerList("color-far"), new int[]{255, 79, 216});

        if ("cloud".equalsIgnoreCase(cfg.getString("style", "tori"))) {
            sphere = Hypersphere.cloud(Math.min(maxPoints, cfg.getInt("cloud-points", 140)), 444L);
        } else {
            int tori = Math.max(1, cfg.getInt("tori", 4));
            int curves = Math.max(1, cfg.getInt("curves", 3));
            int perCurve = Math.max(3, cfg.getInt("points-per-curve", 12));
            // The point count is tori * curves * perCurve; shrink the curves if it goes over the limit.
            while (tori * curves * perCurve > maxPoints && perCurve > 3) {
                perCurve--;
            }
            while (tori * curves * perCurve > maxPoints && curves > 1) {
                curves--;
            }
            sphere = Hypersphere.tori(tori, curves, perCurve);
        }

        if (task != null) {
            task.cancel();
        }
        task = getServer().getScheduler().scheduleRepeatingTask((Plugin) this, this::tick, intervalTicks);
    }

    private void tick() {
        double dt = intervalTicks / 20.0;
        angleXw += speedXw * dt;
        angleYw += speedYw * dt;
        angleZw += speedZw * dt;
        angleSpin += spin * dt;
        clock += dt;
        if (enabled.isEmpty()) {
            return;
        }
        double[] rotation = Hypersphere.rotation(angleXw, angleYw, angleZw);
        double r = radius * (1.0 + pulse * Math.sin(clock * 1.6));
        double[] p = new double[4];
        for (UUID id : enabled) {
            Player player = getServer().getPlayer(id).orElse(null);
            if (player == null || !player.isOnline() || player.getLevel() == null || player.isSpectator()) {
                continue;
            }
            Level level = player.getLevel();
            double cx = player.getX();
            double cy = player.getY() + heightOffset;
            double cz = player.getZ();
            for (int i = 0; i < sphere.size(); i++) {
                sphere.project(i, rotation, angleSpin, r, p);
                int red = mix(near[0], far[0], p[3]);
                int green = mix(near[1], far[1], p[3]);
                int blue = mix(near[2], far[2], p[3]);
                level.addParticle(new DustParticle(new Vector3(cx + p[0], cy + p[1], cz + p[2]), red, green, blue));
            }
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("sphere")) {
            return false;
        }
        String sub = args.length > 0 ? args[0].toLowerCase() : "toggle";
        boolean admin = sender.isOp() || sender.hasPermission("nexora.sphere.admin");

        if (sub.equals("reload")) {
            if (!admin) {
                sender.sendMessage(msg("no-permission"));
                return true;
            }
            applyConfig();
            sender.sendMessage(msg("reloaded"));
            return true;
        }
        if (!sub.equals("on") && !sub.equals("off") && !sub.equals("toggle")) {
            sender.sendMessage(msg("usage"));
            return true;
        }

        Player target;
        if (args.length > 1) {
            if (!admin) {
                sender.sendMessage(msg("no-permission"));
                return true;
            }
            target = findPlayer(args[1]);
            if (target == null) {
                sender.sendMessage(msg("not-found"));
                return true;
            }
        } else if (sender instanceof Player self) {
            target = self;
        } else {
            sender.sendMessage(msg("usage"));
            return true;
        }

        boolean now = switch (sub) {
            case "on" -> true;
            case "off" -> false;
            default -> !enabled.contains(target.getUniqueId());
        };
        if (now) {
            enabled.add(target.getUniqueId());
        } else {
            enabled.remove(target.getUniqueId());
        }
        save();
        target.sendMessage(msg(now ? "on" : "off"));
        if (target != sender) {
            sender.sendMessage("§7" + target.getName() + ": " + msg(now ? "on" : "off"));
        }
        return true;
    }

    private Player findPlayer(String name) {
        String wanted = name.toLowerCase();
        for (Player player : getServer().getOnlinePlayers().values()) {
            if (player.getName().toLowerCase().equals(wanted)) {
                return player;
            }
        }
        return null;
    }

    private void save() {
        List<String> ids = new ArrayList<>();
        for (UUID id : enabled) {
            ids.add(id.toString());
        }
        store.set("enabled", ids);
        store.save();
    }

    private String msg(String key) {
        return getConfig().getString("messages." + key, key);
    }

    private static int[] readColor(List<Integer> values, int[] fallback) {
        if (values == null || values.size() < 3) {
            return fallback;
        }
        return new int[]{
                (int) clamp(values.get(0), 0, 255),
                (int) clamp(values.get(1), 0, 255),
                (int) clamp(values.get(2), 0, 255)
        };
    }

    private static int mix(int a, int b, double t) {
        return (int) Math.round(a + (b - a) * clamp(t, 0.0, 1.0));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
