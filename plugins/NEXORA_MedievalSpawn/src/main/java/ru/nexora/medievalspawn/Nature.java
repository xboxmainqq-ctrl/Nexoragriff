package ru.nexora.medievalspawn;

import static ru.nexora.medievalspawn.B.*;

/** Деревья, кусты и цветы. */
final class Nature {
    private Nature() {}

    /** Дуб с шарообразной кроной. Стоит на y=0 (землю под ним не трогает). */
    static void oak(Canvas c, int x, int z, int height) {
        c.fill(x, 1, z, x, height, z, LOG, B.OAK);
        crown(c, x, height, z, 3, LEAVES, 0, x * 7 + z);
    }

    /** Ель — ступенчатый конус. */
    static void spruce(Canvas c, int x, int z, int height) {
        c.fill(x, 1, z, x, height + 1, z, LOG, SPRUCE);
        for (int y = 2; y <= height + 1; y++) {
            int lvl = height + 1 - y;              // 0 у макушки
            int rr = Math.min(3, (lvl + 1) / 2 + (lvl % 2));
            if (lvl == 0) rr = 0;
            for (int dx = -rr; dx <= rr; dx++)
                for (int dz = -rr; dz <= rr; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) > rr + 1) continue;
                    if (dx == 0 && dz == 0) continue;
                    if (c.get(x + dx, y, z + dz) == AIR) c.set(x + dx, y, z + dz, LEAVES, SPRUCE);
                }
        }
        c.set(x, height + 2, z, LEAVES, SPRUCE);
    }

    /** Берёза. */
    static void birch(Canvas c, int x, int z, int height) {
        c.fill(x, 1, z, x, height, z, LOG, BIRCH);
        crown(c, x, height, z, 2, LEAVES, BIRCH, x * 3 + z * 11);
    }

    private static void crown(Canvas c, int cx, int top, int cz, int r, int id, int meta, int seed) {
        for (int dy = -2; dy <= 2; dy++) {
            int rr = dy == 2 ? r - 2 : dy == 1 ? r - 1 : r;
            if (dy == -2) rr = r - 1;
            for (int dx = -rr; dx <= rr; dx++) {
                for (int dz = -rr; dz <= rr; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > rr + 0.3) continue;
                    if (Math.abs(dx) == rr && Math.abs(dz) == rr && Canvas.hash(cx + dx, cz + dz + dy, seed) < 50) continue;
                    int y = top + dy;
                    if (y < 1) continue;
                    if (c.get(cx + dx, y, cz + dz) == AIR) c.set(cx + dx, y, cz + dz, id, meta);
                }
            }
        }
        c.set(cx, top + 3, cz, id, meta);
    }

    static void bush(Canvas c, int x, int z) {
        c.set(x, 1, z, LEAVES, 0);
        if (Canvas.hash(x, z, 1) < 50) c.set(x + 1, 1, z, LEAVES, 0);
        if (Canvas.hash(x, z, 2) < 50) c.set(x, 1, z + 1, LEAVES, 0);
        if (Canvas.hash(x, z, 3) < 40) c.set(x, 2, z, LEAVES, 0);
    }

    static void flowers(Canvas c, int x, int z) {
        int h = Canvas.hash(x, z, 6);
        if (c.get(x, 0, z) != GRASS) return;
        if (c.get(x, 1, z) != AIR) return;
        if (h < 6) c.set(x, 1, z, POPPY, 0);
        else if (h < 12) c.set(x, 1, z, DANDELION, 0);
        else if (h < 30) c.set(x, 1, z, TALL_GRASS, 1);
    }

    /** Поле пшеницы. */
    static void field(Canvas c, int x1, int z1, int x2, int z2) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                boolean ditch = ((x - Math.min(x1, x2)) % 3) == 2;
                if (ditch) {
                    c.set(x, 0, z, WATER, 0);
                } else {
                    c.set(x, 0, z, FARMLAND, 7);
                    c.set(x, 1, z, WHEAT, 7);
                }
            }
        }
        for (int z = Math.min(z1, z2) - 1; z <= Math.max(z1, z2) + 1; z++) {
            c.set(Math.min(x1, x2) - 1, 1, z, FENCE, 0);
            c.set(Math.max(x1, x2) + 1, 1, z, FENCE, 0);
        }
        for (int x = Math.min(x1, x2) - 1; x <= Math.max(x1, x2) + 1; x++) {
            c.set(x, 1, Math.min(z1, z2) - 1, FENCE, 0);
            c.set(x, 1, Math.max(z1, z2) + 1, FENCE, 0);
        }
    }
}
