/*
 * Decompiled with CFR 0.152.
 */
package ru.nexora.worldgen;

public final class NexoraTerrain {
    public static final int SEA_LEVEL = 62;
    public static final int OUT_HEIGHT = 0;
    public static final int OUT_RIVER = 1;
    public static final int OUT_MOUNTAIN = 2;
    public static final int OUT_CONTINENT = 3;
    public static final int OUT_LAKE = 4;
    public static final int OUT_COUNT = 5;
    private static final double SPAWN_X = 64.0;
    private static final double SPAWN_Z = 64.0;
    private static final double[] SX;
    private static final double[] SY;
    private static final double[] SM;
    private final long sCont;
    private final long sEros;
    private final long sRange;
    private final long sRidge;
    private final long sValley;
    private final long sRiver;
    private final long sWarpA;
    private final long sWarpB;
    private final long sHill;
    private final long sFine;
    private final long sSeabed;
    private final long sPatch;
    private final long sSnow;
    private final long sLake;
    static final double CONT_GAIN = 1.55;
    static final double CONT_OFFSET = 0.02;
    static final double MASK_LO = -0.06;
    static final double MASK_HI = 0.2;
    static final double RIVER_WIDTH = 0.017;
    private static final double[] GX;
    private static final double[] GZ;

    public NexoraTerrain(long seed) {
        this.sCont = NexoraTerrain.mix(seed, 1);
        this.sEros = NexoraTerrain.mix(seed, 2);
        this.sRange = NexoraTerrain.mix(seed, 3);
        this.sRidge = NexoraTerrain.mix(seed, 4);
        this.sValley = NexoraTerrain.mix(seed, 5);
        this.sRiver = NexoraTerrain.mix(seed, 6);
        this.sWarpA = NexoraTerrain.mix(seed, 7);
        this.sWarpB = NexoraTerrain.mix(seed, 8);
        this.sHill = NexoraTerrain.mix(seed, 9);
        this.sFine = NexoraTerrain.mix(seed, 10);
        this.sSeabed = NexoraTerrain.mix(seed, 11);
        this.sPatch = NexoraTerrain.mix(seed, 12);
        this.sSnow = NexoraTerrain.mix(seed, 13);
        this.sLake = NexoraTerrain.mix(seed, 14);
    }

    public void sample(int x, int z, double[] out) {
        double bed;
        double dxs = (double)x - 64.0;
        double dzs = (double)z - 64.0;
        double spawnW = 1.0 - NexoraTerrain.smooth(Math.sqrt(dxs * dxs + dzs * dzs), 120.0, 950.0);
        double wx = (double)x + 150.0 * NexoraTerrain.fbm((double)x / 800.0, (double)z / 800.0, this.sWarpA, 3);
        double wz = (double)z + 150.0 * NexoraTerrain.fbm((double)x / 800.0, (double)z / 800.0, this.sWarpB, 3);
        double c = NexoraTerrain.clamp(1.55 * NexoraTerrain.fbm(wx / 2800.0, wz / 2800.0, this.sCont, 5) + 0.02, -1.0, 1.0);
        c = c * (1.0 - spawnW) + 0.14 * spawnW;
        double base = NexoraTerrain.spline(c);
        double land = NexoraTerrain.smooth(c, -0.02, 0.18);
        double oceanW = NexoraTerrain.smooth(-c, 0.1, 0.4);
        double e = NexoraTerrain.fbm(wx / 1500.0, wz / 1500.0, this.sEros, 4);
        double rangeN = NexoraTerrain.fbm(wx / 2000.0 + 31.7, wz / 2000.0 - 12.9, this.sRange, 3);
        double mask = NexoraTerrain.smooth(0.5 * -e + 0.5 * rangeN, -0.06, 0.2);
        double mountainW = land * mask * (1.0 - NexoraTerrain.smooth(spawnW, 0.15, 0.75));
        double ridge = NexoraTerrain.ridged(wx / 520.0, wz / 520.0, this.sRidge, 6);
        double valley = NexoraTerrain.smooth(NexoraTerrain.fbm(wx / 900.0 + 7.7, wz / 900.0 + 3.1, this.sValley, 3), 0.1, 0.55);
        double shape = Math.pow(NexoraTerrain.clamp(ridge, 0.0, 1.0), 1.35) * (1.0 - 0.55 * valley);
        double mountain = mountainW * (26.0 + 190.0 * shape);
        double rough = NexoraTerrain.smooth(-e, -0.3, 0.5);
        double coastCalm = 0.3 + 0.7 * NexoraTerrain.smooth(Math.abs(base - 62.0), 3.0, 16.0);
        double hills = NexoraTerrain.fbm(wx / 230.0, wz / 230.0, this.sHill, 4) * (3.0 + 14.0 * rough) * land * coastCalm;
        double seabed = NexoraTerrain.fbm(wx / 320.0, wz / 320.0, this.sSeabed, 3) * 8.0 * oceanW;
        double h = base + (hills += NexoraTerrain.fbm(wx / 38.0, wz / 38.0, this.sFine ^ 0x5DEECE66DL, 2) * 1.8 * land * coastCalm) + (mountain += mountainW * 9.0 * NexoraTerrain.fbm(wx / 55.0, wz / 55.0, this.sFine, 3)) + (seabed -= 10.0 * NexoraTerrain.smooth(-c, 0.55, 0.9));
        double rn = Math.abs(NexoraTerrain.fbm(wx / 1100.0, wz / 1100.0, this.sRiver, 3));
        double lowland = (1.0 - NexoraTerrain.smooth(h, 76.0, 108.0)) * NexoraTerrain.smooth(c, 0.01, 0.1) * (1.0 - 0.85 * spawnW);
        double lakeNoise = NexoraTerrain.fbm(wx / 680.0 + 19.3, wz / 680.0 - 41.7, this.sLake, 3);
        double lake = NexoraTerrain.smooth(lakeNoise, 0.12, 0.48) * lowland;
        h -= 9.0 * lake;
        double channel = (1.0 - NexoraTerrain.smooth(rn, 0.0, 0.017)) * lowland;
        double wide = (1.0 - NexoraTerrain.smooth(rn, 0.0, 0.061200000000000004)) * lowland;
        if ((h -= 5.0 * wide) > (bed = 59.0 - 2.0 * channel)) {
            h -= (h - bed) * NexoraTerrain.smooth(channel, 0.0, 0.85);
        }
        if (h > 270.0) {
            h = 270.0 + (h - 270.0) * 0.55;
        }
        out[0] = h;
        out[1] = channel;
        out[2] = mountainW;
        out[3] = c;
        out[4] = lake;
    }

    public double snowLine(int x, int z) {
        return 172.0 + 22.0 * NexoraTerrain.fbm((double)x / 170.0, (double)z / 170.0, this.sSnow, 3);
    }

    public double patch(int x, int z) {
        return NexoraTerrain.fbm((double)x / 34.0, (double)z / 34.0, this.sPatch, 2);
    }

    private static double spline(double c) {
        int n = SX.length;
        if (c <= SX[0]) {
            return SY[0];
        }
        if (c >= SX[n - 1]) {
            return SY[n - 1];
        }
        int k = 0;
        while (c > SX[k + 1]) {
            ++k;
        }
        double h = SX[k + 1] - SX[k];
        double t = (c - SX[k]) / h;
        double t2 = t * t;
        double t3 = t2 * t;
        return (2.0 * t3 - 3.0 * t2 + 1.0) * SY[k] + (t3 - 2.0 * t2 + t) * h * SM[k] + (-2.0 * t3 + 3.0 * t2) * SY[k + 1] + (t3 - t2) * h * SM[k + 1];
    }

    static double smooth(double v, double lo, double hi) {
        double t = NexoraTerrain.clamp((v - lo) / (hi - lo), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    static double fbm(double x, double z, long seed, int octaves) {
        double sum = 0.0;
        double amp = 1.0;
        double norm = 0.0;
        double freq = 1.0;
        for (int i = 0; i < octaves; ++i) {
            sum += amp * NexoraTerrain.noise(x * freq + (double)i * 47.31, z * freq + (double)i * 91.17, seed + (long)i * 2654435761L);
            norm += amp;
            amp *= 0.5;
            freq *= 2.03;
        }
        return sum / norm;
    }

    static double ridged(double x, double z, long seed, int octaves) {
        double sum = 0.0;
        double amp = 1.0;
        double norm = 0.0;
        double freq = 1.0;
        double weight = 1.0;
        for (int i = 0; i < octaves; ++i) {
            double n = NexoraTerrain.noise(x * freq + (double)i * 31.17, z * freq + (double)i * 73.91, seed + (long)i * 2135587861L);
            double s = 1.0 - Math.abs(n);
            s *= s;
            weight = NexoraTerrain.clamp((s *= weight) * 2.0, 0.0, 1.0);
            sum += s * amp;
            norm += amp;
            amp *= 0.5;
            freq *= 2.07;
        }
        return sum / norm;
    }

    static double noise(double x, double z, long seed) {
        int x0 = NexoraTerrain.floor(x);
        int z0 = NexoraTerrain.floor(z);
        double fx = x - (double)x0;
        double fz = z - (double)z0;
        double u = NexoraTerrain.quintic(fx);
        double v = NexoraTerrain.quintic(fz);
        double n00 = NexoraTerrain.grad(x0, z0, seed, fx, fz);
        double n10 = NexoraTerrain.grad(x0 + 1, z0, seed, fx - 1.0, fz);
        double n01 = NexoraTerrain.grad(x0, z0 + 1, seed, fx, fz - 1.0);
        double n11 = NexoraTerrain.grad(x0 + 1, z0 + 1, seed, fx - 1.0, fz - 1.0);
        double a = n00 + (n10 - n00) * u;
        double b = n01 + (n11 - n01) * u;
        return (a + (b - a) * v) * 1.41421356;
    }

    private static double grad(int ix, int iz, long seed, double dx, double dz) {
        int g = (int)(NexoraTerrain.hash(ix, iz, seed) >>> 60);
        return GX[g] * dx + GZ[g] * dz;
    }

    private static long hash(int x, int z, long seed) {
        long h = seed + (long)x * -7046029254386353131L + (long)z * -4417276706812531889L;
        h ^= h >>> 33;
        h *= -49064778989728563L;
        h ^= h >>> 33;
        h *= -4265267296055464877L;
        h ^= h >>> 33;
        return h;
    }

    private static long mix(long seed, int k) {
        long h = seed + (long)k * -7046029254386353131L;
        h = (h ^ h >>> 30) * -4658895280553007687L;
        h = (h ^ h >>> 27) * -7723592293110705685L;
        return h ^ h >>> 31;
    }

    private static double quintic(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static int floor(double v) {
        int i = (int)v;
        return v < (double)i ? i - 1 : i;
    }

    static {
        int k;
        SX = new double[]{-1.0, -0.7, -0.52, -0.42, -0.32, -0.22, -0.12, -0.04, 0.03, 0.12, 0.35, 0.7, 1.0};
        SY = new double[]{-46.0, -42.0, -34.0, -12.0, 30.0, 44.0, 52.0, 59.0, 64.0, 70.0, 82.0, 98.0, 112.0};
        SM = new double[SX.length];
        int n = SX.length;
        double[] d = new double[n - 1];
        for (k = 0; k < n - 1; ++k) {
            d[k] = (SY[k + 1] - SY[k]) / (SX[k + 1] - SX[k]);
        }
        NexoraTerrain.SM[0] = d[0];
        NexoraTerrain.SM[n - 1] = d[n - 2];
        for (k = 1; k < n - 1; ++k) {
            NexoraTerrain.SM[k] = d[k - 1] * d[k] <= 0.0 ? 0.0 : (d[k - 1] + d[k]) * 0.5;
        }
        for (k = 0; k < n - 1; ++k) {
            if (d[k] == 0.0) {
                NexoraTerrain.SM[k] = 0.0;
                NexoraTerrain.SM[k + 1] = 0.0;
                continue;
            }
            double a = SM[k] / d[k];
            double b = SM[k + 1] / d[k];
            double s = a * a + b * b;
            if (!(s > 9.0)) continue;
            double t = 3.0 / Math.sqrt(s);
            NexoraTerrain.SM[k] = t * a * d[k];
            NexoraTerrain.SM[k + 1] = t * b * d[k];
        }
        GX = new double[16];
        GZ = new double[16];
        for (int i = 0; i < 16; ++i) {
            double a = (double)i * 0.39269908169872414;
            NexoraTerrain.GX[i] = Math.cos(a);
            NexoraTerrain.GZ[i] = Math.sin(a);
        }
    }
}

