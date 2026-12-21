/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.level.format.generic.BaseFullChunk
 *  cn.nukkit.level.generator.Normal
 */
package ru.nexora.worldgen;

import cn.nukkit.level.format.generic.BaseFullChunk;
import cn.nukkit.level.generator.Normal;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import ru.nexora.worldgen.NexoraBiomes;
import ru.nexora.worldgen.NexoraTerrain;

public final class NexoraGenerator
extends Normal {
    private static final Logger LOG = Logger.getLogger("NEXORA-WorldGen");
    private static final int SEA = 62;
    private static final int GRID = 18;
    private static final int B_BEDROCK = 7;
    private static final int B_SAND = 12;
    private static final int B_GRAVEL = 13;
    private static final int B_SNOW = 80;
    private static final int B_CLAY = 82;
    private static final int B_SNOW_LAYER = 78;
    private static final int B_ICE = 79;
    private static final int B_PODZOL = 243;
    private static final int B_TERRACOTTA = 172;
    private NexoraTerrain terrain;
    private NexoraBiomes biomes;
    private long terrainSeed;
    private boolean rangeKnown;
    private int minY = 0;
    private int maxY = 255;
    private int failures;

    public NexoraGenerator() {
    }

    public NexoraGenerator(Map<String, Object> options) {
        super(options);
    }

    public String getName() {
        return "nexora";
    }

    public void generateChunk(int chunkX, int chunkZ) {
        block3: {
            super.generateChunk(chunkX, chunkZ);
            BaseFullChunk chunk = this.getChunkManager().getChunk(chunkX, chunkZ);
            if (chunk == null) {
                return;
            }
            try {
                this.shape(chunk, chunkX, chunkZ);
            }
            catch (RuntimeException exception) {
                if (this.failures++ >= 3) break block3;
                LOG.log(Level.SEVERE, "NEXORA terrain pass failed for chunk " + chunkX + "," + chunkZ + "; vanilla terrain kept", exception);
            }
        }
    }

    private void shape(BaseFullChunk chunk, int chunkX, int chunkZ) {
        long seed = this.getChunkManager().getSeed();
        if (this.terrain == null || this.terrainSeed != seed) {
            this.terrain = new NexoraTerrain(seed);
            this.biomes = new NexoraBiomes(seed);
            this.terrainSeed = seed;
        }
        if (!this.rangeKnown) {
            this.detectBuildRange(chunk);
        }
        NexoraTerrain t = this.terrain;
        NexoraBiomes nb = this.biomes;
        int lo = this.minY;
        int hi = this.maxY;
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        double[] heights = new double[324];
        double[] rivers = new double[324];
        double[] lakes = new double[324];
        double[] mountains = new double[324];
        double[] continents = new double[324];
        double[] sample = new double[5];
        for (int gz = 0; gz < 18; ++gz) {
            for (int gx = 0; gx < 18; ++gx) {
                t.sample(baseX + gx - 1, baseZ + gz - 1, sample);
                heights[gz * 18 + gx] = sample[0];
                rivers[gz * 18 + gx] = sample[1];
                lakes[gz * 18 + gx] = sample[4];
                mountains[gz * 18 + gx] = sample[2];
                continents[gz * 18 + gx] = sample[3];
            }
        }
        for (int z = 0; z < 16; ++z) {
            for (int x = 0; x < 16; ++x) {
                int idx = (z + 1) * 18 + (x + 1);
                double slopeX = (heights[idx + 1] - heights[idx - 1]) * 0.5;
                double slopeZ = (heights[idx + 18] - heights[idx - 18]) * 0.5;
                double slope = Math.sqrt(slopeX * slopeX + slopeZ * slopeZ);
                int target = (int)Math.round(heights[idx]);
                target = Math.max(lo + 5, Math.min(hi - 4, target));
                this.shapeColumn(chunk, t, nb, x, z, baseX + x, baseZ + z, target, slope, rivers[idx], lakes[idx], mountains[idx], continents[idx], lo, hi);
            }
        }
    }

    private void shapeColumn(BaseFullChunk chunk, NexoraTerrain t, NexoraBiomes nb, int x, int z, int wx, int wz, int target, double slope, double river, double lake, double mountain, double continent, int lo, int hi) {
        int y;
        int filler;
        int top;
        int y2;
        int surface = this.findSurface(chunk, x, z, lo, hi);
        int biome = nb.pick(wx, wz, target, river, lake, continent, mountain, slope);
        double climate = nb.temperature(wx, wz);
        if (chunk.getBlockId(x, lo, z) == 0) {
            int limit = Math.min(hi, Math.max(surface, target));
            for (y2 = lo; y2 <= limit && chunk.getBlockId(x, y2, z) == 0; ++y2) {
                chunk.setBlockId(x, y2, z, y2 == lo ? 7 : 1);
            }
        }
        if (target > surface) {
            for (y2 = Math.max(surface + 1, lo); y2 <= target; ++y2) {
                chunk.setBlockId(x, y2, z, 1);
            }
        } else if (target < surface) {
            for (y2 = surface; y2 > target; --y2) {
                chunk.setBlockId(x, y2, z, 0);
            }
        }
        int depth = 62 - target;
        double patch = t.patch(wx, wz);
        boolean desert = biome == 2;
        boolean mesa = biome == 37;
        boolean beach = biome == 16 || biome == 26;
        int fillerDepth = 3;
        if (target < 62) {
            if (depth <= 6) {
                top = 12;
                filler = 12;
            } else if (depth <= 22) {
                filler = top = patch > 0.12 ? 13 : 12;
            } else {
                top = patch > 0.2 ? 82 : 13;
                filler = 13;
                fillerDepth = 2;
            }
        } else if (beach) {
            top = 12;
            filler = 12;
        } else if ((double)target >= t.snowLine(wx, wz) + 45.0 * climate && slope < 1.6) {
            top = 80;
            filler = 1;
            fillerDepth = 2;
        } else if (slope >= 1.25 || target >= 215) {
            top = 1;
            filler = 1;
        } else if (desert && target <= 125) {
            top = 12;
            filler = 12;
            fillerDepth = 4;
        } else if (mesa) {
            top = 12;
            filler = 172;
            fillerDepth = 7;
        } else if (biome == 32) {
            top = 243;
            filler = 3;
        } else if (target >= 125 && patch > 0.35) {
            top = 13;
            filler = 1;
        } else {
            top = 2;
            filler = 3;
        }
        if (mesa && top == 12) {
            chunk.setBlock(x, target, z, 12, 1);
        } else {
            chunk.setBlockId(x, target, z, top);
        }
        for (y = target - 1; y >= Math.max(lo, target - fillerDepth); --y) {
            int block = chunk.getBlockId(x, y, z);
            if (block == 0 || block == 9) continue;
            chunk.setBlockId(x, y, z, filler);
        }
        if (target < 62) {
            for (y = target + 1; y <= 62 && y <= hi; ++y) {
                chunk.setBlockId(x, y, z, 9);
            }
            if (NexoraBiomes.isFrozenBiome(biome) && 62 <= hi) {
                chunk.setBlockId(x, 62, z, 79);
            }
        } else if (top == 2 && NexoraBiomes.isColdLand(biome) && target + 1 <= hi) {
            chunk.setBlockId(x, target + 1, z, 78);
        }
        chunk.setBiomeId(x, z, biome);
    }

    private int findSurface(BaseFullChunk chunk, int x, int z, int lo, int hi) {
        for (int y = hi; y >= lo; --y) {
            int id = chunk.getBlockId(x, y, z);
            if (id == 0 || id == 9) continue;
            return y;
        }
        return lo - 1;
    }

    private void detectBuildRange(BaseFullChunk chunk) {
        this.minY = NexoraGenerator.canUse(chunk, -64) ? -64 : 0;
        this.maxY = NexoraGenerator.canUse(chunk, 319) ? 319 : 255;
        this.rangeKnown = true;
        LOG.info("NEXORA terrain build range: Y " + this.minY + ".." + this.maxY);
    }

    private static boolean canUse(BaseFullChunk chunk, int y) {
        try {
            int original = chunk.getBlockId(0, y, 0);
            int probe = original == 1 ? 3 : 1;
            chunk.setBlockId(0, y, 0, probe);
            boolean ok = chunk.getBlockId(0, y, 0) == probe;
            chunk.setBlockId(0, y, 0, original);
            return ok;
        }
        catch (RuntimeException exception) {
            return false;
        }
    }
}

