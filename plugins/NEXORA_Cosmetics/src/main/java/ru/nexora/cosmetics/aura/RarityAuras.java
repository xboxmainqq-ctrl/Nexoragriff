/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.Player
 *  cn.nukkit.level.Level
 *  cn.nukkit.level.ParticleEffect
 *  cn.nukkit.level.particle.DustParticle
 *  cn.nukkit.level.particle.FlameParticle
 *  cn.nukkit.level.particle.Particle
 *  cn.nukkit.math.Vector3
 *  cn.nukkit.network.protocol.DataPacket
 */
package ru.nexora.cosmetics.aura;

import cn.nukkit.Player;
import cn.nukkit.level.Level;
import cn.nukkit.level.ParticleEffect;
import cn.nukkit.level.particle.DustParticle;
import cn.nukkit.level.particle.FlameParticle;
import cn.nukkit.level.particle.Particle;
import cn.nukkit.math.Vector3;
import cn.nukkit.network.protocol.DataPacket;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.Optional;

public final class RarityAuras {
    private static final double TAU = Math.PI * 2;
    private static final int[][] COLORS = new int[][]{{170, 172, 180}, {80, 225, 110}, {70, 175, 255}, {185, 95, 255}, {255, 195, 55}, {255, 120, 205}, {65, 220, 205}, {255, 240, 175}, {235, 55, 65}, {200, 185, 255}};
    private static final String[] IDS = new String[]{"common", "uncommon", "rare", "epic", "legendary", "mythic", "ancient", "divine", "forbidden", "absolute"};
    private static final int LAYERS = 4;
    private static final double VIEW_DISTANCE_SQ = 2304.0;
    private static volatile boolean customBroken;
    private static Class<?> packetClass;
    private static Field fIdentifier;
    private static Field fPosition;
    private static Field fDimension;
    private static Field fMolang;
    private static Constructor<?> vecCtor;
    private static boolean vecFloat;

    private RarityAuras() {
    }

    public static boolean customAvailable() {
        return !customBroken;
    }

    public static boolean sendCustom(Level level, double x, double y, double z, int tier) {
        if (customBroken || level == null) {
            return false;
        }
        tier = Math.max(0, Math.min(9, tier));
        try {
            RarityAuras.init();
            Object position = vecFloat ? vecCtor.newInstance(Float.valueOf((float)x), Float.valueOf((float)y), Float.valueOf((float)z)) : vecCtor.newInstance(x, y, z);
            int dimension = RarityAuras.dimensionOf(level);
            for (int layer = 1; layer <= 4; ++layer) {
                Object pk = packetClass.getDeclaredConstructor(new Class[0]).newInstance(new Object[0]);
                fIdentifier.set(pk, "nexora:aura_" + IDS[tier] + "_" + layer);
                fPosition.set(pk, position);
                if (fDimension != null) {
                    fDimension.setInt(pk, dimension);
                }
                if (fMolang != null && fMolang.get(pk) == null) {
                    fMolang.set(pk, Optional.empty());
                }
                for (Player viewer : level.getPlayers().values()) {
                    double dx = viewer.x - x;
                    double dz = viewer.z - z;
                    if (!(dx * dx + dz * dz <= 2304.0)) continue;
                    viewer.dataPacket((DataPacket)pk);
                }
            }
            return true;
        }
        catch (LinkageError | ReflectiveOperationException | RuntimeException e) {
            customBroken = true;
            return false;
        }
    }

    private static synchronized void init() throws ReflectiveOperationException {
        boolean isFloat;
        Constructor<?> ctor;
        if (packetClass != null) {
            return;
        }
        Class<?> cls = Class.forName("cn.nukkit.network.protocol.SpawnParticleEffectPacket");
        Field id = cls.getField("identifier");
        Field pos = cls.getField("position");
        try {
            ctor = pos.getType().getConstructor(Float.TYPE, Float.TYPE, Float.TYPE);
            isFloat = true;
        }
        catch (NoSuchMethodException e) {
            ctor = pos.getType().getConstructor(Double.TYPE, Double.TYPE, Double.TYPE);
            isFloat = false;
        }
        fIdentifier = id;
        fPosition = pos;
        vecCtor = ctor;
        vecFloat = isFloat;
        try {
            fDimension = cls.getField("dimensionId");
        }
        catch (NoSuchFieldException e) {
            fDimension = null;
        }
        try {
            fMolang = cls.getField("molangVariablesJson");
        }
        catch (NoSuchFieldException e) {
            fMolang = null;
        }
        packetClass = cls;
    }

    private static int dimensionOf(Level level) {
        try {
            return (Integer)level.getClass().getMethod("getDimension", new Class[0]).invoke((Object)level, new Object[0]);
        }
        catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    public static void render(Level level, double x, double y, double z, int tier, double phase) {
        if (level == null) {
            return;
        }
        tier = Math.max(0, Math.min(9, tier));
        switch (tier) {
            case 0: {
                RarityAuras.common(level, x, y, z, phase);
                break;
            }
            case 1: {
                RarityAuras.uncommon(level, x, y, z, phase);
                break;
            }
            case 2: {
                RarityAuras.rare(level, x, y, z, phase);
                break;
            }
            case 3: {
                RarityAuras.epic(level, x, y, z, phase);
                break;
            }
            case 4: {
                RarityAuras.legendary(level, x, y, z, phase);
                break;
            }
            case 5: {
                RarityAuras.mythic(level, x, y, z, phase);
                break;
            }
            case 6: {
                RarityAuras.ancient(level, x, y, z, phase);
                break;
            }
            case 7: {
                RarityAuras.divine(level, x, y, z, phase);
                break;
            }
            case 8: {
                RarityAuras.forbidden(level, x, y, z, phase);
                break;
            }
            default: {
                RarityAuras.absolute(level, x, y, z, phase);
            }
        }
    }

    private static void dust(Level level, double x, double y, double z, int[] c) {
        level.addParticle((Particle)new DustParticle(new Vector3(x, y, z), c[0], c[1], c[2]));
    }

    private static void ring(Level level, double cx, double cy, double cz, double r, int n, double phase, int[] c) {
        for (int i = 0; i < n; ++i) {
            double a = phase + Math.PI * 2 * (double)i / (double)n;
            RarityAuras.dust(level, cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r, c);
        }
    }

    private static void sparkle(Level level, double x, double y, double z) {
        level.addParticleEffect(new Vector3(x, y, z), ParticleEffect.ENDROD);
    }

    private static void common(Level l, double x, double y, double z, double p) {
        RarityAuras.ring(l, x, y + 0.2, z, 0.75, 3, p * 0.8, COLORS[0]);
    }

    private static void uncommon(Level l, double x, double y, double z, double p) {
        RarityAuras.ring(l, x, y + 0.1, z, 0.95, 8, p * 0.6, COLORS[1]);
    }

    private static void rare(Level l, double x, double y, double z, double p) {
        for (int orb = 0; orb < 2; ++orb) {
            for (int t = 0; t < 3; ++t) {
                double a = p * 1.4 + (double)orb * Math.PI - (double)t * 0.28;
                RarityAuras.dust(l, x + Math.cos(a) * 0.9, y + 1.0 + Math.sin(p + (double)orb) * 0.12, z + Math.sin(a) * 0.9, COLORS[2]);
            }
        }
    }

    private static void epic(Level l, double x, double y, double z, double p) {
        for (int strand = 0; strand < 2; ++strand) {
            for (int i = 0; i < 6; ++i) {
                double a = p + (double)strand * Math.PI + (double)i * 0.55;
                RarityAuras.dust(l, x + Math.cos(a) * 0.7, y + 0.15 + (double)i * 0.36, z + Math.sin(a) * 0.7, COLORS[3]);
            }
        }
    }

    private static void legendary(Level l, double x, double y, double z, double p) {
        RarityAuras.ring(l, x, y + 0.1, z, 1.05, 10, p * 0.7, COLORS[4]);
        RarityAuras.ring(l, x, y + 1.0, z, 0.75, 6, -p * 1.1, COLORS[4]);
        for (int i = 0; i < 3; ++i) {
            double a = p * 0.5 + Math.PI * 2 * (double)i / 3.0;
            l.addParticle((Particle)new FlameParticle(new Vector3(x + Math.cos(a) * 1.05, y + 0.15, z + Math.sin(a) * 1.05)));
        }
    }

    private static void mythic(Level l, double x, double y, double z, double p) {
        RarityAuras.ring(l, x, y + 0.6, z, 0.9, 5, p, COLORS[5]);
        RarityAuras.ring(l, x, y + 1.4, z, 0.8, 5, -p * 1.2, COLORS[5]);
        RarityAuras.sparkle(l, x + Math.cos(p * 2.0) * 0.3, y + 2.1, z + Math.sin(p * 2.0) * 0.3);
    }

    private static void ancient(Level l, double x, double y, double z, double p) {
        double r = 1.15;
        double base = p * 0.35;
        for (int i = 0; i < 6; ++i) {
            double a0 = base + Math.PI * 2 * (double)i / 6.0;
            double a1 = base + Math.PI * 2 * (double)(i + 1) / 6.0;
            double x0 = x + Math.cos(a0) * r;
            double z0 = z + Math.sin(a0) * r;
            double x1 = x + Math.cos(a1) * r;
            double z1 = z + Math.sin(a1) * r;
            RarityAuras.dust(l, x0, y + 0.1, z0, COLORS[6]);
            RarityAuras.dust(l, (x0 + x1) / 2.0, y + 0.1, (z0 + z1) / 2.0, COLORS[6]);
        }
        RarityAuras.dust(l, x, y + 0.1, z, COLORS[6]);
    }

    private static void divine(Level l, double x, double y, double z, double p) {
        RarityAuras.ring(l, x, y + 2.3, z, 0.45, 8, p * 0.9, COLORS[7]);
        for (int i = 0; i < 2; ++i) {
            double a = p * 0.7 + (double)i * Math.PI;
            double fall = (p * 0.6 + (double)i * 0.5) % 1.0;
            RarityAuras.sparkle(l, x + Math.cos(a) * 0.8, y + 2.2 - fall * 2.0, z + Math.sin(a) * 0.8);
        }
    }

    private static void forbidden(Level l, double x, double y, double z, double p) {
        for (int arm = 0; arm < 3; ++arm) {
            for (int i = 0; i < 6; ++i) {
                double a = p * 1.5 + Math.PI * 2 * (double)arm / 3.0 + (double)i * 0.6;
                double r = 0.4 + (double)i * 0.16;
                RarityAuras.dust(l, x + Math.cos(a) * r, y + 0.1 + (double)i * 0.13, z + Math.sin(a) * r, COLORS[8]);
            }
        }
        double a = -p;
        l.addParticle((Particle)new FlameParticle(new Vector3(x + Math.cos(a) * 0.9, y + 0.1, z + Math.sin(a) * 0.9)));
    }

    private static void absolute(Level l, double x, double y, double z, double p) {
        double[] tilt = new double[]{0.0, 1.05, -1.05};
        int[][] cols = new int[][]{COLORS[9], {150, 105, 255}, {255, 255, 255}};
        for (int ring = 0; ring < 3; ++ring) {
            double yaw = p * (0.8 + (double)ring * 0.25) + (double)ring * 2.1;
            for (int i = 0; i < 6; ++i) {
                double a = Math.PI * 2 * (double)i / 6.0 + p * 1.3;
                double lx = Math.cos(a) * 1.05;
                double ly = Math.sin(a) * 1.05 * Math.sin(tilt[ring]);
                double lz = Math.sin(a) * 1.05 * Math.cos(tilt[ring]);
                double wx = lx * Math.cos(yaw) - lz * Math.sin(yaw);
                double wz = lx * Math.sin(yaw) + lz * Math.cos(yaw);
                RarityAuras.dust(l, x + wx, y + 1.0 + ly, z + wz, cols[ring]);
            }
        }
        RarityAuras.sparkle(l, x, y + 2.2 + Math.sin(p * 2.0) * 0.1, z);
    }
}

