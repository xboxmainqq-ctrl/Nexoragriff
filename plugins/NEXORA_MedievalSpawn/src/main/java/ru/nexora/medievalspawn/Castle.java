package ru.nexora.medievalspawn;

import static ru.nexora.medievalspawn.B.*;

/** Замок у северной стены: внешняя стена с воротами, двор и главный зал. */
final class Castle {
    private static final int FRONT = -31;   // ось южной (фасадной) стены замка
    private static final int SIDE = 22;     // ось боковых стен
    private final Canvas c;

    Castle(Canvas c) {
        this.c = c;
    }

    void build() {
        courtyard();
        outerWalls();
        frontGate();
        keep();
    }

    // ------------------------------------------------------------------ двор

    private void courtyard() {
        // площадка двора
        c.fill(-SIDE + 2, 0, -50, SIDE - 2, 0, FRONT - 2, GRASS, 0);
        // мощёная дорога от ворот к залу
        for (int z = FRONT - 1; z >= -38; z--) {
            for (int x = -3; x <= 3; x++) {
                int h = Canvas.hash(x, z, 5);
                c.set(x, 0, z, Math.abs(x) == 3 ? STONE_BRICK : (h < 60 ? COBBLE : MOSSY), 0);
            }
        }
        // боковые клумбы
        for (int side = -1; side <= 1; side += 2) {
            for (int z = -44; z <= -34; z++) {
                for (int x = 5; x <= 9; x++) {
                    int xx = side * x;
                    c.set(xx, 0, z, GRASS, 0);
                    int h = Canvas.hash(xx, z, 11);
                    if (h < 30) c.set(xx, 1, z, POPPY, 0);
                    else if (h < 55) c.set(xx, 1, z, DANDELION, 0);
                }
            }
            // фонари вдоль дороги
            for (int z = -34; z >= -37; z -= 3) lamp(side * 4, z);
        }
        // фонтаны во дворе
        for (int side = -1; side <= 1; side += 2) {
            int cx = side * 15;
            int cz = -41;
            c.disc(cx, cz, 0, 3.4, STONE_BRICK, 0);
            c.disc(cx, cz, 0, 2.4, WATER, 0);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > 2.4 && d <= 3.4) c.set(cx + dx, 1, cz + dz, STONE_BRICK, 0);
                }
            }
            c.fill(cx, 1, cz, cx, 4, cz, STONE_BRICK, 3);
            c.set(cx, 5, cz, SEA_LANTERN, 0);
        }
    }

    private void lamp(int x, int z) {
        c.fill(x, 1, z, x, 3, z, FENCE, DARK_OAK);
        c.set(x, 4, z, GLOWSTONE, 0);
    }

    // ----------------------------------------------------------- наружные стены

    private void outerWalls() {
        // фасадная стена
        for (int x = -SIDE - 1; x <= SIDE + 1; x++) {
            for (int z = FRONT - 1; z <= FRONT + 1; z++) {
                for (int y = 1; y <= 11; y++) c.sb(x, y, z);
                if (z == FRONT + 1) {
                    c.sb(x, 12, z);
                    if ((x & 1) == 0) c.sb(x, 13, z);
                }
                if (z == FRONT - 1) c.set(x, 12, z, FENCE, DARK_OAK);
            }
        }
        // боковые стены
        for (int s = -1; s <= 1; s += 2) {
            for (int z = FRONT - 1; z >= -52; z--) {
                for (int x = s * (SIDE - 1); x != s * (SIDE + 2); x += s) {
                    for (int y = 1; y <= 11; y++) c.sb(x, y, z);
                    if (x == s * (SIDE + 1)) {
                        c.sb(x, 12, z);
                        if ((z & 1) == 0) c.sb(x, 13, z);
                    }
                    if (x == s * (SIDE - 1)) c.set(x, 12, z, FENCE, DARK_OAK);
                }
            }
        }
        // угловые башни фасада
        for (int s = -1; s <= 1; s += 2) {
            int cx = s * SIDE;
            c.tower(cx, FRONT, 5.5, 22, new int[]{11, 18});
            c.cone(cx, 24, FRONT, 7, DARK_OAK_STAIRS, PLANKS, DARK_OAK);
            spire(cx, 24 + 7 + 1, FRONT, s < 0 ? RED : BLUE);
            // проход со стены внутрь башни
            for (int d = 4; d <= 6; d++) {
                c.set(cx, 12, FRONT - d, AIR, 0);
                c.set(cx, 13, FRONT - d, AIR, 0);
            }
            // знамёна на фасаде башни
            c.fill(cx - 1, 14, FRONT + 6, cx + 1, 18, FRONT + 6, WOOL, s < 0 ? RED : BLUE);
            c.fill(cx, 15, FRONT + 6, cx, 17, FRONT + 6, WOOL, YELLOW);
        }
    }

    private void spire(int x, int y, int z, int color) {
        c.fill(x, y, z, x, y + 3, z, FENCE, DARK_OAK);
        c.fill(x + 1, y + 2, z, x + 3, y + 3, z, WOOL, color);
        c.set(x, y + 4, z, GLOWSTONE, 0);
    }

    // ---------------------------------------------------------------- ворота

    private void frontGate() {
        Canvas.Xf f = c.xf(0, 0, FRONT);
        // проём
        f.fill(-3, 0, -3, 3, 0, 3, COBBLE, 0);
        f.fill(-3, 1, -3, 3, 5, 3, AIR, 0);
        f.fill(-2, 6, -3, 2, 6, 3, AIR, 0);
        f.fill(-1, 7, -3, 1, 7, 3, AIR, 0);
        for (int w = -2; w <= 2; w++) {
            f.stair(-3, 6, w, STONE_BRICK_STAIRS, 1, 0, false);
            f.stair(3, 6, w, STONE_BRICK_STAIRS, -1, 0, false);
            f.stair(-2, 7, w, STONE_BRICK_STAIRS, 1, 0, false);
            f.stair(2, 7, w, STONE_BRICK_STAIRS, -1, 0, false);
        }
        // герса
        for (int w : new int[]{-2, 2}) {
            f.fill(-3, 5, w, 3, 5, w, IRON_BARS, 0);
            f.fill(-2, 6, w, 2, 6, w, IRON_BARS, 0);
            f.fill(-1, 7, w, 1, 7, w, IRON_BARS, 0);
        }
        f.set(0, 8, 0, GLOWSTONE, 0);
        // статуи-стражи по бокам арки: колонны с огнями
        for (int side = -1; side <= 1; side += 2) {
            f.fill(side * 6, 1, 3, side * 6, 8, 3, STONE_BRICK, 3);
            f.set(side * 6, 9, 3, SEA_LANTERN, 0);
        }
        // большие знамёна над аркой
        f.fill(-2, 9, 3, 2, 13, 3, WOOL, RED);
        f.fill(-1, 10, 3, 1, 12, 3, WOOL, YELLOW);
        f.fill(0, 9, 3, 0, 13, 3, WOOL, RED);
        // парадные ступени наружу, в сторону площади
        for (int i = 0; i < 3; i++) {
            f.fill(-4, 0, 4 + i, 4, 0, 4 + i, STONE_BRICK, 0);
        }
    }

    // ---------------------------------------------------------------- главный зал

    private void keep() {
        int x1 = -11, x2 = 11, z1 = -50, z2 = -38;
        // корпус
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++)
                for (int y = 1; y <= 20; y++) c.sb(x, y, z);
        // полость: зал на два этажа высотой
        c.fill(x1 + 2, 1, z1 + 2, x2 - 2, 10, z2 - 2, AIR, 0);
        c.fill(x1 + 2, 0, z1 + 2, x2 - 2, 0, z2 - 2, QUARTZ, 0);
        // пол: ковёр и узор
        for (int x = x1 + 2; x <= x2 - 2; x++) {
            for (int z = z1 + 2; z <= z2 - 2; z++) {
                if (((x + z) & 1) == 0) c.set(x, 0, z, STONE_BRICK, 3);
            }
        }
        c.fill(-1, 1, z1 + 2, 1, 1, z2 - 1, CARPET, RED);
        // галерея 2-го этажа
        c.fill(x1 + 2, 11, z1 + 2, x2 - 2, 11, z1 + 4, PLANKS, DARK_OAK);
        c.fill(x1 + 2, 11, z2 - 4, x2 - 2, 11, z2 - 2, PLANKS, DARK_OAK);
        c.fill(x1 + 2, 11, z1 + 2, x1 + 3, 11, z2 - 2, PLANKS, DARK_OAK);
        c.fill(x2 - 3, 11, z1 + 2, x2 - 2, 11, z2 - 2, PLANKS, DARK_OAK);
        // верхний холл над галереей
        c.fill(x1 + 2, 12, z1 + 2, x2 - 2, 19, z2 - 2, AIR, 0);
        c.fill(x1 + 4, 11, z1 + 5, x2 - 4, 11, z2 - 5, AIR, 0);
        // колонны
        for (int x : new int[]{-8, -4, 4, 8}) {
            for (int z : new int[]{z1 + 4, z2 - 4}) {
                c.fill(x, 1, z, x, 10, z, STONE_BRICK, 3);
            }
        }
        // входная арка и проход на юг
        c.fill(-2, 0, z2, 2, 0, z2, COBBLE, 0);
        c.fill(-2, 1, z2 - 1, 2, 5, z2, AIR, 0);
        c.fill(-1, 6, z2 - 1, 1, 6, z2, AIR, 0);
        for (int z = z2 - 1; z <= z2; z++) {
            c.set(-2, 6, z, STONE_BRICK_STAIRS, 0);
            c.set(2, 6, z, STONE_BRICK_STAIRS, 1);
        }
        // ступени крыльца
        for (int i = 0; i < 3; i++) c.fill(-3, 0, z2 + 1 + i, 3, 0, z2 + 1 + i, STONE_BRICK, 0);
        // окна — высокие, по фасаду (юг) и бокам, насквозь через обе плиты стены
        for (int x = -9; x <= 9; x += 3) {
            if (Math.abs(x) <= 3) continue;
            c.fill(x, 3, z2 - 1, x, 6, z2, GLASS, 0);
            c.fill(x, 14, z2 - 1, x, 17, z2, GLASS, 0);
        }
        for (int z = z1 + 4; z <= z2 - 4; z += 3) {
            c.fill(x1, 3, z, x1 + 1, 6, z, GLASS, 0);
            c.fill(x2 - 1, 3, z, x2, 6, z, GLASS, 0);
            c.fill(x1, 14, z, x1 + 1, 17, z, GLASS, 0);
            c.fill(x2 - 1, 14, z, x2, 17, z, GLASS, 0);
        }
        // пилястры на фасаде
        for (int x = x1; x <= x2; x += 3) {
            if (Math.abs(x) <= 3) continue;
            c.fill(x, 1, z2 + 1, x, 19, z2 + 1, STONE_BRICK, 3);
        }
        // стремянка на галерею
        c.fill(x1 + 2, 1, z2 - 2, x1 + 2, 12, z2 - 2, LADDER, 5);
        // трон на помосте
        c.fill(-3, 0, z1 + 2, 3, 1, z1 + 4, STONE_BRICK, 3);
        c.fill(-3, 3, z1 + 2, 3, 9, z1 + 2, WOOL, RED);
        c.fill(-1, 4, z1 + 2, 1, 8, z1 + 2, WOOL, YELLOW);
        c.fill(0, 2, z1 + 2, 0, 7, z1 + 2, QUARTZ, 0);
        c.set(0, 2, z1 + 3, QUARTZ_STAIRS, 3);
        c.set(-1, 2, z1 + 3, QUARTZ, 0);
        c.set(1, 2, z1 + 3, QUARTZ, 0);
        c.set(0, 8, z1 + 2, GLOWSTONE, 0);
        // люстры
        for (int z = -47; z <= -41; z += 3) {
            c.fill(0, 17, z, 0, 19, z, FENCE, DARK_OAK);
            c.fill(-1, 16, z, 1, 16, z, FENCE, DARK_OAK);
            c.set(-1, 15, z, GLOWSTONE, 0);
            c.set(1, 15, z, GLOWSTONE, 0);
            c.set(0, 15, z, GLOWSTONE, 0);
        }
        // факелы вдоль стен зала
        for (int z = z1 + 3; z <= z2 - 3; z += 4) {
            c.set(x1 + 2, 4, z, TORCH, 1);
            c.set(x2 - 2, 4, z, TORCH, 2);
        }
        // крыша — высокая двускатная вдоль x
        for (int layer = 0; layer < 8; layer++) {
            int za = z1 - 1 + layer;
            int zb = z2 + 1 - layer;
            if (za > zb) break;
            if (za == zb) {
                for (int x = x1 - 2; x <= x2 + 2; x++) c.set(x, 21 + layer, za, PLANKS, DARK_OAK);
                break;
            }
            for (int x = x1 - 2; x <= x2 + 2; x++) {
                c.set(x, 21 + layer, za, DARK_OAK_STAIRS, 2);
                c.set(x, 21 + layer, zb, DARK_OAK_STAIRS, 3);
            }
            for (int z = za + 1; z <= zb - 1; z++) {
                for (int x = x1 - 1; x <= x2 + 1; x++) c.set(x, 21 + layer, z, PLANKS, DARK_OAK);
            }
        }
        // башенки на углах зала
        int[][] corners = {{x1, z1}, {x2, z1}, {x1, z2}, {x2, z2}};
        for (int[] cr : corners) {
            c.tower(cr[0], cr[1], 4.5, 26, new int[]{11, 19});
            c.cone(cr[0], 28, cr[1], 6, DARK_OAK_STAIRS, PLANKS, DARK_OAK);
            spire(cr[0], 28 + 6 + 1, cr[1], cr[0] < 0 ? RED : BLUE);
        }
        // знамёна на фасаде зала
        for (int s = -1; s <= 1; s += 2) {
            c.fill(s * 6 - 1, 8, z2 + 2, s * 6 + 1, 13, z2 + 2, WOOL, s < 0 ? BLUE : RED);
            c.fill(s * 6, 9, z2 + 2, s * 6, 12, z2 + 2, WOOL, YELLOW);
        }
    }
}
