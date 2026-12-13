package ru.nexora.medievalspawn;

import java.util.ArrayList;
import java.util.List;

import static ru.nexora.medievalspawn.B.*;

/**
 * Собирает весь спавн как список небольших шагов, чтобы плагин мог выполнять их по несколько за тик
 * и не вешать сервер. Генератор ничего не знает про Nukkit — он пишет в {@link BlockSink}.
 */
public final class SpawnGenerator {
    /** Половина стороны всей площадки (включая ров и опушку). */
    public static final int HALF = Fortifications.HALF;
    /** Сколько блоков вверх нужно свободно над землёй. */
    public static final int HEIGHT_NEEDED = 60;
    /** Сколько блоков вниз может быть засыпано. */
    public static final int DEPTH_NEEDED = 6;

    /** Где ставить точку спавна относительно центра (на южной улице у площади). */
    public static final int SPAWN_X = 0, SPAWN_Z = 15;

    private final Canvas c;

    public SpawnGenerator(BlockSink sink, int originX, int groundY, int originZ) {
        this.c = new Canvas(sink, originX, groundY, originZ);
    }

    public List<Runnable> steps() {
        List<Runnable> s = new ArrayList<>();
        final Fortifications fort = new Fortifications(c);
        final Town town = new Town(c);
        final Market market = new Market(c);
        final Castle castle = new Castle(c);

        for (int x = -HALF; x <= HALF; x++) {
            final int xx = x;
            s.add(() -> fort.terrainRow(xx));
        }
        s.add(fort::walls);
        s.add(fort::cornerTowers);
        s.add(fort::gates);
        s.add(town::streets);
        s.add(town::plaza);
        s.add(town::houses);
        s.add(() -> town.tavern(35, -5, 2));
        s.add(market::stalls);
        s.add(() -> market.well(-24, 40));
        s.add(() -> market.smithy(-30, 28, 0));
        s.add(() -> market.windmill(32, 28));
        s.add(() -> Nature.field(c, 22, 38, 42, 46));
        s.add(castle::build);
        s.add(this::decorate);
        return s;
    }

    /** Деревья, кусты и цветы на свободной траве. */
    private void decorate() {
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = -HALF; z <= HALF; z++) {
                int m = Math.max(Math.abs(x), Math.abs(z));
                if (m >= 55 && m <= 60) continue;
                if (c.get(x, 0, z) != GRASS || c.get(x, 1, z) != AIR) continue;
                int h = Canvas.hash(x, z, 77);
                boolean outside = m > 60;
                boolean inside = m < 55;
                if (outside) {
                    if (h < 14 && free(x, z, 3)) {
                        int t = Canvas.hash(x, z, 78);
                        if (t < 55) Nature.oak(c, x, z, 5 + t % 3);
                        else if (t < 80) Nature.spruce(c, x, z, 7 + t % 4);
                        else Nature.birch(c, x, z, 5);
                    } else if (h < 28) {
                        Nature.bush(c, x, z);
                    } else {
                        Nature.flowers(c, x, z);
                    }
                } else if (inside) {
                    if (h < 2 && free(x, z, 4) && Math.abs(x) > 6 && Math.abs(z) > 6) {
                        Nature.oak(c, x, z, 5);
                    } else if (h < 4) {
                        Nature.bush(c, x, z);
                    } else {
                        Nature.flowers(c, x, z);
                    }
                }
            }
        }
    }

    /** В квадрате r вокруг точки нет ничего, кроме травы и воздуха. */
    private boolean free(int x, int z, int r) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                if (c.get(x + dx, 0, z + dz) != GRASS) return false;
                if (c.get(x + dx, 1, z + dz) != AIR) return false;
            }
        return true;
    }
}
