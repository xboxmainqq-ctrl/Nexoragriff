package ru.nexora.medievalspawn;

import static ru.nexora.medievalspawn.B.*;

/** Земля, ров, стены, угловые башни, ворота и мосты. */
final class Fortifications {
    static final int HALF = 64;      // половина стороны всей площадки
    static final int WALL = 52;      // ось стены
    static final int CLEAR_H = 56;   // на какую высоту расчищаем
    private final Canvas c;

    Fortifications(Canvas c) {
        this.c = c;
    }

    // ------------------------------------------------------------ земля и ров

    /** Одна строка площадки (x = const): расчистка, земля, ров. */
    void terrainRow(int x) {
        for (int z = -HALF; z <= HALF; z++) {
            for (int y = 1; y <= CLEAR_H; y++) {
                if (c.get(x, y, z) != AIR) c.set(x, y, z, AIR, 0);
            }
            int m = Math.max(Math.abs(x), Math.abs(z));
            boolean moat = m >= 56 && m <= 59;
            boolean edge = m == 55 || m == 60;
            if (moat) {
                c.set(x, 0, z, AIR, 0);
                for (int y = -1; y >= -3; y--) c.set(x, y, z, WATER, 0);
                c.set(x, -4, z, SAND, 0);
            } else if (edge) {
                c.set(x, 0, z, STONE_BRICK, c.sbMeta(x, 0, z));
                for (int y = -1; y >= -3; y--) c.set(x, y, z, STONE_BRICK, c.sbMeta(x, y, z));
                c.set(x, -4, z, DIRT, 0);
            } else {
                c.set(x, 0, z, GRASS, 0);
                for (int y = -1; y >= -4; y--) c.set(x, y, z, DIRT, 0);
            }
            // подсыпаем вниз, чтобы не висеть над обрывом
            for (int y = -5; y >= -40; y--) {
                int id = c.get(x, y, z);
                if (id == AIR || id == 8 || id == WATER || id == LEAVES || id == LOG || id == TALL_GRASS || id == 78) {
                    c.set(x, y, z, DIRT, 0);
                } else {
                    break;
                }
            }
        }
    }

    // ----------------------------------------------------------------- стены

    void walls() {
        for (int x = -WALL - 1; x <= WALL + 1; x++) {
            for (int z = -WALL - 1; z <= WALL + 1; z++) {
                int m = Math.max(Math.abs(x), Math.abs(z));
                if (m < WALL - 1 || m > WALL + 1) continue;
                for (int y = 1; y <= 8; y++) c.sb(x, y, z);
                int along = Math.abs(x) >= Math.abs(z) ? z : x;
                if (m == WALL + 1) {
                    c.sb(x, 9, z);
                    if ((along & 1) == 0) c.sb(x, 10, z);
                }
                if (m == WALL - 1) c.set(x, 9, z, FENCE, DARK_OAK);
                if (m == WALL && Math.floorMod(along, 8) == 3) c.set(x, 9, z, TORCH, 5);
            }
        }
        // внутренние контрфорсы
        for (int t = -48; t <= 48; t += 12) {
            if (Math.abs(t) <= 4) continue;
            boolean sideStairs = Math.abs(t) >= 20 && Math.abs(t) <= 30;
            for (int y = 1; y <= 9; y++) {
                c.sb(t, y, WALL - 2);
                c.sb(t, y, -(WALL - 2));
                if (!sideStairs) {
                    c.sb(WALL - 2, y, t);
                    c.sb(-(WALL - 2), y, t);
                }
            }
            c.set(t, 10, WALL - 2, STONE_SLAB, 5);
            c.set(t, 10, -(WALL - 2), STONE_SLAB, 5);
            if (!sideStairs) {
                c.set(WALL - 2, 10, t, STONE_SLAB, 5);
                c.set(-(WALL - 2), 10, t, STONE_SLAB, 5);
            }
        }
        // лестницы на стену (север занимает замок, лестницы рядом с ним)
        stairsUp(26, WALL - 2, true, 1, 0);      // южная стена, подъём на восток
        stairsUp(-26, WALL - 2, true, -1, 1);    // южная стена, подъём на запад
        stairsUp(26, -(WALL - 2), true, 1, 0);   // северная стена
        stairsUp(-26, -(WALL - 2), true, -1, 1); // северная стена
        stairsUp(WALL - 2, 22, false, 1, 2);     // восточная стена, подъём на юг
        stairsUp(WALL - 2, -22, false, -1, 3);   // восточная стена, подъём на север
        stairsUp(-(WALL - 2), 22, false, 1, 2);  // западная стена
        stairsUp(-(WALL - 2), -22, false, -1, 3);
    }

    /** Восемь ступеней вдоль стены. alongX — идём по оси x; step = ±1; meta = куда поднимается ступень. */
    private void stairsUp(int a, int fixed, boolean alongX, int step, int meta) {
        for (int i = 0; i < 8; i++) {
            int p = a + step * i;
            int x = alongX ? p : fixed;
            int z = alongX ? fixed : p;
            for (int y = 1; y <= i; y++) c.sb(x, y, z);
            c.set(x, 1 + i, z, STONE_BRICK_STAIRS, meta);
        }
    }

    // ---------------------------------------------------------- угловые башни

    void cornerTowers() {
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int cx = sx * WALL;
                int cz = sz * WALL;
                c.tower(cx, cz, 5.5, 17, new int[]{8, 15});
                c.cone(cx, 19, cz, 7, DARK_OAK_STAIRS, PLANKS, DARK_OAK);
                spire(cx, 19 + 7 + 1, cz, sx == sz ? RED : BLUE);
                // проходы со стены в башню
                int[] ax = {-sx, 0};
                int[] az = {0, -sz};
                for (int i = 0; i < 2; i++) {
                    for (int d = 4; d <= 6; d++) {
                        c.set(cx + ax[i] * d, 9, cz + az[i] * d, AIR, 0);
                        c.set(cx + ax[i] * d, 10, cz + az[i] * d, AIR, 0);
                    }
                }
            }
        }
    }

    /** Шпиль с флагом. */
    void spire(int x, int y, int z, int color) {
        c.fill(x, y, z, x, y + 3, z, FENCE, DARK_OAK);
        c.fill(x + 1, y + 3, z, x + 3, y + 3, z, WOOL, color);
        c.fill(x + 1, y + 2, z, x + 2, y + 2, z, WOOL, color);
        c.set(x, y + 4, z, GLOWSTONE, 0);
    }

    // ----------------------------------------------------------------- ворота

    void gates() {
        gate(0, 0, WALL);    // южные
        gate(1, -WALL, 0);   // западные
        gate(3, WALL, 0);    // восточные
    }

    private void gate(int rot, int bx, int bz) {
        Canvas.Xf f = c.xf(rot, bx, bz);
        // корпус
        f.sbFill(-7, 1, -3, 7, 12, 2);
        // проезд
        f.fill(-2, 0, -3, 2, 0, 2, COBBLE, 0);
        f.fill(-2, 1, -3, 2, 4, 2, AIR, 0);
        f.fill(-1, 5, -3, 1, 5, 2, AIR, 0);
        for (int w = -3; w <= 2; w++) {
            f.stair(-2, 5, w, STONE_BRICK_STAIRS, 1, 0, false);
            f.stair(2, 5, w, STONE_BRICK_STAIRS, -1, 0, false);
        }
        // поднятая решётка
        for (int w : new int[]{2, -3}) {
            f.fill(-2, 4, w, 2, 4, w, IRON_BARS, 0);
            f.fill(-1, 5, w, 1, 5, w, IRON_BARS, 0);
        }
        f.set(0, 6, -1, GLOWSTONE, 0);
        f.set(0, 6, 1, GLOWSTONE, 0);
        // верхняя палата
        f.fill(-6, 7, -2, 6, 11, 1, AIR, 0);
        f.fill(-6, 6, -2, 6, 6, 1, PLANKS, SPRUCE);
        for (int u : new int[]{-5, -3, 3, 5}) {
            f.fill(u, 8, 2, u, 9, 2, GLASS, 0);
            f.fill(u, 8, -3, u, 9, -3, GLASS, 0);
        }
        f.set(-4, 7, -1, TORCH, 5);
        f.set(4, 7, -1, TORCH, 5);
        // зубцы
        for (int u = -7; u <= 7; u++) {
            for (int w : new int[]{-3, 2}) if (((u + w) & 1) == 0) f.sb(u, 13, w);
        }
        for (int w = -3; w <= 2; w++) {
            if ((w & 1) == 0) {
                f.sb(-7, 13, w);
                f.sb(7, 13, w);
            }
        }
        // башенки по бокам
        for (int side = -1; side <= 1; side += 2) {
            int cx = f.wx(side * 9, 0);
            int cz = f.wz(side * 9, 0);
            c.tower(cx, cz, 3.5, 16, new int[]{8});
            c.cone(cx, 18, cz, 5, DARK_OAK_STAIRS, PLANKS, DARK_OAK);
            spire(cx, 18 + 5 + 1, cz, RED);
        }
        // знамя над аркой снаружи
        f.fill(-1, 6, 3, 1, 10, 3, WOOL, RED);
        f.fill(0, 7, 3, 0, 9, 3, WOOL, YELLOW);
        f.set(-1, 11, 3, FENCE, DARK_OAK);
        f.set(0, 11, 3, FENCE, DARK_OAK);
        f.set(1, 11, 3, FENCE, DARK_OAK);
        // мост
        for (int w = 3; w <= 8; w++) {
            f.fill(-3, 0, w, 3, 0, w, PLANKS, SPRUCE);
            if (w % 2 == 1) f.fill(-3, -1, w, 3, -1, w, LOG, SPRUCE + 4);
            f.set(-3, 1, w, FENCE, SPRUCE);
            f.set(3, 1, w, FENCE, SPRUCE);
        }
        for (int w : new int[]{3, 8}) {
            f.fill(-3, 1, w, -3, 3, w, FENCE, SPRUCE);
            f.fill(3, 1, w, 3, 3, w, FENCE, SPRUCE);
            f.set(-3, 4, w, GLOWSTONE, 0);
            f.set(3, 4, w, GLOWSTONE, 0);
        }
        // дорожка за мостом
        for (int w = 9; w <= 12; w++) {
            for (int u = -2; u <= 2; u++) {
                int h = Canvas.hash(f.wx(u, w), f.wz(u, w), 3);
                f.set(u, 0, w, h < 70 ? COBBLE : GRAVEL, 0);
            }
        }
    }
}
