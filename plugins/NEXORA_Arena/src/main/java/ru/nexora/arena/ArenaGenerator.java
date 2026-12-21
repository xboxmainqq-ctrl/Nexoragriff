package ru.nexora.arena;

import java.util.ArrayList;
import java.util.List;

import static ru.nexora.arena.B.*;

/**
 * Круглая арена-колизей. Локальные координаты: (0,0) — центр, y=0 — уровень поля.
 * Ничего не знает про Nukkit, пишет в {@link BlockSink}.
 */
public final class ArenaGenerator {
    /** Радиус боевого поля. */
    public static final double FLOOR_R = 50.5;
    /** Число рядов трибун (каждый ряд на блок выше и на блок дальше). */
    public static final int ROWS = 12;
    public static final double STANDS_R = FLOOR_R + ROWS;        // 62.5
    public static final double PROMENADE_R = STANDS_R + 3;       // 65.5
    public static final double WALL_R = PROMENADE_R + 2;         // 67.5
    public static final double APRON_R = WALL_R + 3;             // 70.5
    public static final double OUTER_R = APRON_R + 3;            // 73.5
    /** Граница-барьер: ровно за внешней стеной. */
    public static final int BARRIER_R = 68;
    /** Высота барьера над полем. */
    public static final int CEILING = 50;
    public static final int WALL_H = 24;
    public static final int HALF = 74;
    public static final int CLEAR_H = 62;
    /** Сколько места нужно над землёй и под ней. */
    public static final int HEIGHT_NEEDED = CLEAR_H + 2;
    public static final int DEPTH_NEEDED = 6;

    private final Canvas c;

    public ArenaGenerator(BlockSink sink, int originX, int groundY, int originZ) {
        this.c = new Canvas(sink, originX, groundY, originZ);
    }

    public List<Runnable> steps() {
        List<Runnable> s = new ArrayList<>();
        for (int x = -HALF; x <= HALF; x++) {
            final int xx = x;
            s.add(() -> row(xx));
        }
        s.add(this::gates);
        s.add(this::towers);
        s.add(this::decorate);
        return s;
    }

    // ------------------------------------------------------------- геометрия

    private static double angle(int x, int z) {
        return Math.toDegrees(Math.atan2(z, x));
    }

    /** Поперечное расстояние до ближайшего луча из серии с шагом step (градусов), смещённой на offset. */
    private static double lateral(double ang, double r, double step, double offset) {
        double f = (ang - offset) / step;
        double frac = Math.abs(f - Math.rint(f));
        return frac * Math.toRadians(step) * r;
    }

    // --------------------------------------------------------------- колонки

    private void row(int x) {
        for (int z = -HALF; z <= HALF; z++) column(x, z);
    }

    private void column(int x, int z) {
        double r = Math.sqrt((double) x * x + (double) z * z);
        if (r > OUTER_R) return;

        for (int y = 1; y <= CLEAR_H; y++) {
            if (c.get(x, y, z) != AIR) c.set(x, y, z, AIR, 0);
        }

        if (r <= FLOOR_R) {
            floor(x, z, r);
        } else if (r <= STANDS_R) {
            stands(x, z, r);
        } else if (r <= PROMENADE_R) {
            for (int y = 0; y <= 11; y++) c.sb(x, y, z);
            promenadeTop(x, z);
        } else if (r <= WALL_R) {
            wall(x, z, r);
        } else if (r <= APRON_R) {
            apron(x, z, r);
        } else {
            c.set(x, 0, z, GRASS, 0);
            for (int y = -1; y >= -4; y--) c.set(x, y, z, DIRT, 0);
        }

        // подсыпка вниз, чтобы арена не висела над обрывом
        for (int y = -5; y >= -40; y--) {
            int id = c.get(x, y, z);
            if (id == AIR || id == 8 || id == WATER || id == LEAVES || id == LOG || id == TALL_GRASS || id == 78) {
                c.set(x, y, z, r <= APRON_R ? STONE : DIRT, 0);
            } else {
                break;
            }
        }
    }

    private void floor(int x, int z, double r) {
        int id = SAND, meta = 0;
        if (r <= 5.5) {
            if (((x + z) & 1) == 0) {
                id = QUARTZ;
            } else {
                id = TERRACOTTA;
                meta = RED;
            }
        } else if (r <= 7) {
            id = STONE_BRICK;
            meta = 3;
        } else if ((r >= 20 && r < 21.5) || (r >= 34 && r < 35.5) || (r >= 47.5 && r < 48.5)) {
            id = TERRACOTTA;
            meta = RED;
        } else if ((r >= 21.5 && r < 22.5) || (r >= 35.5 && r < 36.5) || (r >= 48.5 && r < 49.3)) {
            id = TERRACOTTA;
            meta = WHITE;
        } else if (r >= 49.3) {
            id = STONE_BRICK;
            meta = c.sbMeta(x, 0, z);
        } else if (Canvas.hash(x, z, 31) < 14) {
            id = SANDSTONE;
        }
        c.set(x, 0, z, id, meta);
        for (int y = -1; y >= -3; y--) c.set(x, y, z, STONE, 0);
    }

    private void stands(int x, int z, double r) {
        int k = (int) (r - FLOOR_R);
        if (k >= ROWS) k = ROWS - 1;
        int h = k + 1;
        for (int y = 0; y < h; y++) c.sb(x, y, z);
        double ang = angle(x, z);
        boolean aisle = lateral(ang, r, 45, 0) <= 1.2;
        if (aisle) {
            c.set(x, h, z, STONE_BRICK, k % 4 == 3 ? 3 : 0);
        } else {
            int meta = Math.abs(x) >= Math.abs(z) ? (x > 0 ? 0 : 1) : (z > 0 ? 2 : 3);
            c.set(x, h, z, STONE_BRICK_STAIRS, meta);
        }
        for (int y = -1; y >= -3; y--) c.set(x, y, z, STONE, 0);
    }

    private void promenadeTop(int x, int z) {
        c.set(x, 12, z, ((x + z) & 1) == 0 ? STONE_BRICK : COBBLE, 0);
    }

    private void wall(int x, int z, double r) {
        double ang = angle(x, z);
        for (int y = 0; y <= 11; y++) c.sb(x, y, z);
        for (int y = 12; y <= WALL_H; y++) c.sb(x, y, z);
        // бойницы с решётками
        if (lateral(ang, r, 12, 0) <= 0.7) {
            for (int y = 15; y <= 19; y++) c.set(x, y, z, IRON_BARS, 0);
        }
        // зубцы
        if (((Math.floorDiv(x, 2) + Math.floorDiv(z, 2)) & 1) == 0) c.sb(x, WALL_H + 1, z);
        else if (r > WALL_R - 1) c.set(x, WALL_H + 1, z, STONE_SLAB, 5);
    }

    private void apron(int x, int z, double r) {
        int h = Canvas.hash(x, z, 41);
        c.set(x, 0, z, r > APRON_R - 0.6 ? STONE_BRICK : (h < 60 ? COBBLE : GRAVEL), 0);
        for (int y = -1; y >= -3; y--) c.set(x, y, z, STONE, 0);
        // контрфорсы на внешней стороне стены
        if (r <= WALL_R + 1.2) {
            double ang = angle(x, z);
            if (lateral(ang, r, 12, 6) <= 1.1) {
                for (int y = 1; y <= 21; y++) c.sb(x, y, z);
                c.set(x, 22, z, STONE_SLAB, 5);
            }
        }
    }

    // ----------------------------------------------------------------- ворота

    private void gates() {
        for (int k = 0; k < 4; k++) {
            Canvas.Xf f = c.xf(k, 0, 0);
            int w0 = 51, w1 = 68;
            // боковые стены тоннеля в низкой части трибун
            for (int w = w0; w <= 57; w++) {
                f.sbFill(-4, 1, w, -4, 5, w);
                f.sbFill(4, 1, w, 4, 5, w);
            }
            // проход
            f.fill(-3, 0, w0, 3, 0, w1 + 3, COBBLE, 0);
            f.fill(-3, 1, w0, 3, 4, w1, AIR, 0);
            for (int w = w0; w <= w1; w++) f.sbFill(-3, 5, w, 3, 5, w);
            // подвешенная решётка у поля
            f.fill(-3, 4, w0, 3, 4, w0, IRON_BARS, 0);
            f.fill(-3, 3, w0, -3, 3, w0, IRON_BARS, 0);
            f.fill(3, 3, w0, 3, 3, w0, IRON_BARS, 0);
            // свет и факелы
            for (int w = 54; w <= 66; w += 4) {
                f.set(0, 5, w, GLOWSTONE, 0);
                f.torch(-3, 3, w, 1, 0);
                f.torch(3, 3, w, -1, 0);
            }
            // портал снаружи: колонны и знамя
            for (int side = -1; side <= 1; side += 2) {
                f.fill(side * 5, 1, 66, side * 5, 9, 67, STONE_BRICK, 3);
                f.set(side * 5, 10, 66, SEA_LANTERN, 0);
                f.set(side * 5, 10, 67, SEA_LANTERN, 0);
            }
            f.fill(-4, 6, 68, 4, 6, 68, STONE_BRICK, 3);
            f.fill(-3, 7, 68, 3, 11, 68, WOOL, RED);
            f.fill(-1, 8, 68, 1, 10, 68, WOOL, YELLOW);
            f.fill(-4, 12, 68, 4, 12, 68, FENCE, DARK_OAK);
            // тропа наружу
            for (int w = w1 + 1; w <= w1 + 4; w++) {
                f.fill(-3, 0, w, 3, 0, w, STONE_BRICK, 0);
            }
        }
    }

    // ----------------------------------------------------------------- башни

    private void towers() {
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(22.5 + 45 * i);
            int cx = (int) Math.round(69 * Math.cos(a));
            int cz = (int) Math.round(69 * Math.sin(a));
            c.tower(cx, cz, 4.5, 30, new int[]{12, 22});
            c.cone(cx, 32, cz, 6, DARK_OAK_STAIRS, PLANKS, DARK_OAK);
            int color = (i & 1) == 0 ? RED : BLUE;
            c.fill(cx, 39, cz, cx, 42, cz, FENCE, DARK_OAK);
            c.fill(cx + 1, 41, cz, cx + 3, 42, cz, WOOL, color);
            c.set(cx, 43, cz, GLOWSTONE, 0);
        }
    }

    // --------------------------------------------------------------- декор

    private void decorate() {
        // фонари на поле
        for (int i = 0; i < 8; i++) {
            double a = Math.toRadians(45 * i + 22.5);
            int x = (int) Math.round(46 * Math.cos(a));
            int z = (int) Math.round(46 * Math.sin(a));
            lamp(x, 0, z, 3);
        }
        // трибунные фонари на променаде (с шагом 15°)
        for (int i = 0; i < 24; i++) {
            double a = Math.toRadians(15 * i + 7.5);
            int x = (int) Math.round(64 * Math.cos(a));
            int z = (int) Math.round(64 * Math.sin(a));
            if (lateral(angle(x, z), 64, 90, 0) <= 5.5) continue;
            lamp(x, 12, z, 2);
        }
        // центр: постамент с четырьмя светильниками
        c.disc(0, 0, 1, 3.5, STONE_BRICK, 3);
        c.disc(0, 0, 2, 1.5, QUARTZ, 0);
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int x = sx * 5, z = sz * 5;
                c.fill(x, 1, z, x, 3, z, STONE_BRICK, 3);
                c.set(x, 4, z, SEA_LANTERN, 0);
            }
        }
    }

    private void lamp(int x, int y, int z, int postHeight) {
        c.set(x, y + 1, z, COBBLE_WALL, 0);
        for (int i = 2; i <= postHeight; i++) c.set(x, y + i, z, FENCE, DARK_OAK);
        c.set(x, y + postHeight + 1, z, SEA_LANTERN, 0);
    }
}
