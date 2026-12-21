/*
 * Decompiled with CFR 0.152.
 */
package ru.nexora.worldgen;

import ru.nexora.worldgen.NexoraTerrain;

final class NexoraBiomes {
    static final int OCEAN = 0;
    static final int PLAINS = 1;
    static final int DESERT = 2;
    static final int EXTREME_HILLS = 3;
    static final int FOREST = 4;
    static final int TAIGA = 5;
    static final int SWAMP = 6;
    static final int RIVER = 7;
    static final int FROZEN_OCEAN = 10;
    static final int FROZEN_RIVER = 11;
    static final int ICE_PLAINS = 12;
    static final int BEACH = 16;
    static final int JUNGLE = 21;
    static final int DEEP_OCEAN = 24;
    static final int COLD_BEACH = 26;
    static final int BIRCH_FOREST = 27;
    static final int ROOFED_FOREST = 29;
    static final int COLD_TAIGA = 30;
    static final int MEGA_TAIGA = 32;
    static final int EXTREME_HILLS_PLUS = 34;
    static final int SAVANNA = 35;
    static final int MESA = 37;
    static final int WARM_OCEAN = 40;
    static final int DEEP_WARM_OCEAN = 41;
    static final int LUKEWARM_OCEAN = 42;
    static final int DEEP_LUKEWARM_OCEAN = 43;
    static final int COLD_OCEAN = 44;
    static final int DEEP_COLD_OCEAN = 45;
    static final int FROZEN_DEEP_OCEAN = 47;
    static final int FLOWER_FOREST = 132;
    static final int JAGGED_PEAKS = 182;
    static final int FROZEN_PEAKS = 183;
    static final int SNOWY_SLOPES = 184;
    static final int GROVE = 185;
    static final int MEADOW = 186;
    static final double FREEZE_TEMPERATURE = -0.38;
    private static final int SEA = 62;
    private static final int DEEP_FLOOR = 24;
    private final long seedTemperature;
    private final long seedHumidity;
    private final long seedVariety;

    NexoraBiomes(long seed) {
        this.seedTemperature = NexoraBiomes.mix(seed, 101);
        this.seedHumidity = NexoraBiomes.mix(seed, 102);
        this.seedVariety = NexoraBiomes.mix(seed, 103);
    }

    double temperature(int x, int z) {
        return NexoraBiomes.clamp(NexoraTerrain.fbm((double)x / 3000.0, (double)z / 3000.0, this.seedTemperature, 3) * 2.3 + 0.24, -1.0, 1.0);
    }

    double humidity(int x, int z) {
        return NexoraBiomes.clamp(NexoraTerrain.fbm((double)x / 2100.0 + 57.0, (double)z / 2100.0 - 23.0, this.seedHumidity, 3) * 2.1, -1.0, 1.0);
    }

    static double effectiveTemperature(double temperature, double height) {
        return temperature - Math.max(0.0, height - 62.0) / 230.0;
    }

    static boolean isFrozenWater(double effectiveTemperature) {
        return effectiveTemperature < -0.38;
    }

    int pick(int x, int z, double height, double river, double lake, double continent, double mountain, double slope) {
        double temperature = NexoraBiomes.effectiveTemperature(this.temperature(x, z), height);
        double humidity = this.humidity(x, z);
        if (height < 62.0) {
            if (river > 0.5 && height >= 53.0 && continent > -0.12) {
                return NexoraBiomes.isFrozenWater(temperature) ? 11 : 7;
            }
            if (lake > 0.62 && continent > -0.12) {
                return NexoraBiomes.isFrozenWater(temperature) ? 11 : 7;
            }
            return NexoraBiomes.ocean(temperature, height <= 24.0);
        }
        if (height <= 64.0 && slope < 1.4 && continent < 0.12 && mountain < 0.2) {
            return temperature < -0.2 ? 26 : 16;
        }
        if (mountain > 0.35 || height >= 135.0) {
            return NexoraBiomes.mountainBiome(height, temperature, humidity);
        }
        return this.landBiome(x, z, height, temperature, humidity);
    }

    private static int ocean(double temperature, boolean deep) {
        if (temperature < -0.38) {
            return deep ? 47 : 10;
        }
        if (temperature < -0.12) {
            return deep ? 45 : 44;
        }
        if (temperature > 0.58) {
            return deep ? 41 : 40;
        }
        if (temperature > 0.28) {
            return deep ? 43 : 42;
        }
        return deep ? 24 : 0;
    }

    private static int mountainBiome(double height, double temperature, double humidity) {
        if (height >= 205.0) {
            return temperature < -0.45 ? 183 : 182;
        }
        if (height >= 165.0) {
            return temperature < -0.2 ? 184 : 34;
        }
        if (height >= 120.0) {
            if (temperature < -0.1) {
                return humidity > 0.0 ? 185 : 184;
            }
            return humidity > 0.05 ? 185 : 186;
        }
        return 3;
    }

    private int landBiome(int x, int z, double height, double temperature, double humidity) {
        if (temperature < -0.5) {
            return humidity > 0.0 ? 30 : 12;
        }
        if (temperature < -0.2) {
            if (humidity > 0.45) {
                return 32;
            }
            return humidity > -0.15 ? 5 : 12;
        }
        if (temperature < 0.4) {
            if (humidity > 0.3 && height <= 66.0) {
                return 6;
            }
            if (humidity < 0.05) {
                return 1;
            }
            if (humidity < 0.3) {
                double variety = NexoraTerrain.fbm((double)x / 420.0, (double)z / 420.0, this.seedVariety, 2);
                if (variety > 0.28) {
                    return 132;
                }
                return variety < -0.12 ? 27 : 4;
            }
            return 29;
        }
        if (humidity < -0.4 && temperature > 0.62) {
            return 37;
        }
        if (humidity < -0.12) {
            return 2;
        }
        if (humidity < 0.35) {
            return 35;
        }
        return 21;
    }

    static boolean isDesertLike(int biome) {
        return biome == 2 || biome == 37;
    }

    static boolean isFrozenBiome(int biome) {
        return biome == 10 || biome == 47 || biome == 11;
    }

    static boolean isColdLand(int biome) {
        return biome == 12 || biome == 30 || biome == 26 || biome == 184 || biome == 183;
    }

    private static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private static long mix(long seed, int k) {
        long h = seed + (long)k * -7046029254386353131L;
        h = (h ^ h >>> 30) * -4658895280553007687L;
        h = (h ^ h >>> 27) * -7723592293110705685L;
        return h ^ h >>> 31;
    }
}

