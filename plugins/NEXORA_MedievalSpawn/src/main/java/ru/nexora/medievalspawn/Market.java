package ru.nexora.medievalspawn;

import static ru.nexora.medievalspawn.B.*;

/** Торговые палатки, кузница, мельница и колодец. */
final class Market {
    private final Canvas c;

    Market(Canvas c) {
        this.c = c;
    }

    /** Палатка с полосатым навесом. (bx,bz) — центр, rot — куда смотрит прилавок. */
    void stall(int bx, int bz, int rot, int color1, int color2) {
        Canvas.Xf f = c.xf(rot, bx, bz);
        // стойки
        for (int u : new int[]{-2, 2}) {
            for (int w : new int[]{0, 3}) f.fill(u, 1, w, u, 3, w, FENCE, SPRUCE);
        }
        // навес с полосами
        for (int u = -3; u <= 3; u++) {
            int col = (u & 1) == 0 ? color1 : color2;
            f.set(u, 4, -1, WOOL, col);
            f.set(u, 4, 0, WOOL, col);
            f.set(u, 4, 1, WOOL, col);
            f.set(u, 4, 2, WOOL, col);
            f.set(u, 4, 3, WOOL, col);
            f.set(u, 3, -1, CARPET, col);
        }
        // прилавок и товар
        f.fill(-2, 1, 1, 2, 1, 1, PLANKS, SPRUCE);
        f.fill(-2, 2, 1, 2, 2, 1, WOOD_SLAB, SPRUCE);
        f.set(-1, 3, 1, TORCH, 5);
        f.set(1, 3, 1, TORCH, 5);
        f.fill(-2, 1, 3, 2, 1, 3, HAY, 0);
        f.set(-2, 1, 2, CHEST, 0);
        f.set(2, 1, 2, BOOKSHELF, 0);
        f.set(0, 1, 2, CAULDRON, 3);
    }

    void stalls() {
        // вдоль улицы на западной стороне площади и на восточной, лицом к площади
        stall(-18, -9, 0, RED, WHITE);
        stall(-18, 9, 2, BLUE, WHITE);
        stall(18, -9, 0, ORANGE, WHITE);
        stall(18, 9, 2, GREEN, WHITE);
    }

    /** Колодец с навесом. */
    void well(int x, int z) {
        c.disc(x, z, 0, 2.5, STONE_BRICK, 0);
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d <= 2.5 && d > 1.3) c.set(x + dx, 1, z + dz, COBBLE, 0);
                else if (d <= 1.3) {
                    c.set(x + dx, 0, z + dz, WATER, 0);
                    c.set(x + dx, -1, z + dz, WATER, 0);
                }
            }
        for (int u : new int[]{-2, 2}) {
            c.fill(x + u, 2, z, x + u, 4, z, FENCE, DARK_OAK);
        }
        for (int dz = -1; dz <= 1; dz++) {
            c.set(x - 2, 5, z + dz, DARK_OAK_STAIRS, 0);
            c.set(x + 2, 5, z + dz, DARK_OAK_STAIRS, 1);
            for (int dx = -1; dx <= 1; dx++) c.set(x + dx, 6, z + dz, PLANKS, DARK_OAK);
        }
        c.fill(x - 1, 5, z, x + 1, 5, z, PLANKS, DARK_OAK);
        c.set(x, 4, z, FENCE, DARK_OAK);
        c.set(x, 3, z, FENCE, DARK_OAK);
    }

    /** Кузница: открытая мастерская с горном и наковальней. */
    void smithy(int bx, int bz, int rot) {
        Canvas.Xf f = c.xf(rot, bx, bz);
        f.fill(-4, 0, -2, 4, 0, 6, COBBLE, 0);
        // три глухие стены
        for (int y = 1; y <= 4; y++) {
            for (int u = -4; u <= 4; u++) {
                f.sb(u, y, 6);
            }
            for (int w = -1; w <= 5; w++) {
                f.sb(-4, y, w);
                f.sb(4, y, w);
            }
        }
        // крыша и опорные столбы
        for (int u : new int[]{-4, 4}) f.fill(u, 1, -2, u, 4, -2, LOG2, 1);
        for (int u = -5; u <= 5; u++) {
            f.stair(u, 5, -2, DARK_OAK_STAIRS, 0, 1, false);
            f.stair(u, 5, 6, DARK_OAK_STAIRS, 0, -1, false);
            f.fill(u, 5, -1, u, 5, 5, PLANKS, DARK_OAK);
        }
        // горн
        f.fill(-3, 1, 5, -1, 3, 5, STONE_BRICK, 0);
        f.face(-2, 1, 5, FURNACE, 0, -1);
        f.fill(-2, 4, 5, -2, 6, 5, STONE_BRICK, 0);
        f.set(-2, 7, 5, STONE_SLAB, 5);
        // наковальня и бочка с водой
        f.set(1, 1, 3, ANVIL, 0);
        f.set(3, 1, 3, CAULDRON, 3);
        f.set(3, 1, 1, CRAFTING, 0);
        f.face(3, 1, 5, CHEST, 0, -1);
        f.set(0, 4, 0, GLOWSTONE, 0);
        f.set(-3, 3, 4, TORCH, 5);
    }

    /** Ветряная мельница: конусная башня с лопастями. */
    void windmill(int cx, int cz) {
        c.disc(cx, cz, 0, 5.5, COBBLE, 0);
        for (int y = 1; y <= 14; y++) {
            double r = 4.4 - y * 0.1;
            double rin = r - 1.0;
            int ir = (int) Math.ceil(r);
            for (int dx = -ir; dx <= ir; dx++)
                for (int dz = -ir; dz <= ir; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > r) continue;
                    if (d > rin) {
                        boolean win = (y == 5 || y == 9) && (dx == 0 || dz == 0) && (Math.abs(dx) + Math.abs(dz) >= (int) rin);
                        if (win) c.set(cx + dx, y, cz + dz, GLASS, 0);
                        else if (y <= 2) c.sb(cx + dx, y, cz + dz);
                        else c.set(cx + dx, y, cz + dz, TERRACOTTA, WHITE);
                    } else {
                        c.set(cx + dx, y, cz + dz, AIR, 0);
                    }
                }
            if (y % 5 == 0) c.disc(cx, cz, y, rin, PLANKS, SPRUCE);
        }
        c.fill(cx, 1, cz, cx, 3, cz, AIR, 0);
        // дверь на юг
        c.fill(cx, 1, cz + 3, cx, 2, cz + 4, AIR, 0);
        c.cone(cx, 15, cz, 5, DARK_OAK_STAIRS, PLANKS, DARK_OAK);
        // вал и лопасти (на север, к полю)
        int ay = 12;
        c.fill(cx, ay, cz - 5, cx, ay, cz - 4, LOG2, 1);
        int fx = cx, fz = cz - 6;
        c.set(fx, ay, fz, LOG2, 1);
        for (int i = 1; i <= 9; i++) {
            c.set(fx + i, ay, fz - 1, FENCE, DARK_OAK);
            c.set(fx - i, ay, fz - 1, FENCE, DARK_OAK);
            c.set(fx, ay + i, fz - 1, FENCE, DARK_OAK);
            c.set(fx, ay - i, fz - 1, FENCE, DARK_OAK);
        }
        for (int i = 2; i <= 9; i++) {
            for (int[] d : new int[][]{{i, 1}, {-i, 1}, {1, i}, {-1, i}}) {
                int dx = d[0], dy = d[1];
                if (Math.abs(d[0]) == 1 && Math.abs(d[1]) >= 2) {
                    dx = d[0];
                    dy = d[1];
                    c.set(fx + dx, ay + dy, fz - 1, WOOL, WHITE);
                } else {
                    c.set(fx + dx, ay + dy, fz - 1, WOOL, WHITE);
                }
            }
            c.set(fx + 1, ay - i, fz - 1, WOOL, WHITE);
            c.set(fx - 1, ay - i, fz - 1, WOOL, WHITE);
        }
    }
}
