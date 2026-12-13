package ru.nexora.medievalspawn;

import static ru.nexora.medievalspawn.B.*;

/** Улицы, площадь с фонтаном, дома и таверна. */
final class Town {
    private final Canvas c;

    Town(Canvas c) {
        this.c = c;
    }

    // ------------------------------------------------------------------- улицы

    void streets() {
        // главная улица север—юг: от ворот замка до южных ворот
        for (int z = -30; z <= 52; z++)
            for (int x = -3; x <= 3; x++) pave(x, z, Math.abs(x) == 3);
        // главная улица запад—восток
        for (int x = -51; x <= 51; x++)
            for (int z = -3; z <= 3; z++) pave(x, z, Math.abs(z) == 3);
        // тротуары-тропинки вдоль улиц
        for (int z = -30; z <= 50; z++) {
            if (Math.abs(z) <= 4) continue;
            path(-4, z);
            path(4, z);
        }
        for (int x = -50; x <= 50; x++) {
            if (Math.abs(x) <= 4) continue;
            path(x, -4);
            path(x, 4);
        }
        // кольцевая дорога вдоль стены (на севере — только вне замка)
        for (int t = -49; t <= 49; t++) {
            for (int r = 47; r <= 48; r++) {
                if (Math.abs(t) > 3) {
                    path(t, r);          // юг
                    path(r, t);          // восток
                    path(-r, t);         // запад
                }
                if (Math.abs(t) >= 25) path(t, -r); // север — только вне замка
            }
        }
        // фонари вдоль главных улиц (между дверями домов)
        for (int z : new int[]{-26, -15, 26, 37}) {
            lamp(-4, z);
            lamp(4, z);
        }
        for (int x : new int[]{-46, -36, -26, 26, 46}) {
            lamp(x, -4);
            lamp(x, 4);
        }
        lamp(36, 4);
    }

    private void pave(int x, int z, boolean kerb) {
        int h = Canvas.hash(x, z, 21);
        int id;
        int meta = 0;
        if (kerb) {
            id = STONE_BRICK;
            meta = 0;
        } else if (h < 55) id = COBBLE;
        else if (h < 75) id = GRAVEL;
        else if (h < 90) id = MOSSY;
        else {
            id = STONE_BRICK;
            meta = 2;
        }
        c.set(x, 0, z, id, meta);
    }

    private void path(int x, int z) {
        if (c.get(x, 0, z) == GRASS) c.set(x, 0, z, Canvas.hash(x, z, 4) < 80 ? GRASS_PATH : GRAVEL, 0);
    }

    /** Фонарный столб. */
    void lamp(int x, int z) {
        c.set(x, 1, z, COBBLE_WALL, 0);
        c.fill(x, 2, z, x, 4, z, FENCE, DARK_OAK);
        c.set(x, 5, z, GLOWSTONE, 0);
        c.set(x, 6, z, STONE_SLAB, 3);
        c.set(x - 1, 4, z, FENCE, DARK_OAK);
        c.set(x + 1, 4, z, FENCE, DARK_OAK);
    }

    // ----------------------------------------------------------------- площадь

    void plaza() {
        for (int x = -12; x <= 12; x++) {
            for (int z = -12; z <= 12; z++) {
                int m = Math.max(Math.abs(x), Math.abs(z));
                double d = Math.sqrt(x * x + z * z);
                int id;
                int meta = 0;
                if (m == 12) {
                    id = STONE_BRICK;
                } else if (d > 6.6 && d <= 7.6) {
                    id = STONE_BRICK;
                    meta = 3;
                } else if (((x + z) & 1) == 0) {
                    id = STONE_BRICK;
                } else {
                    id = COBBLE;
                }
                c.set(x, 0, z, id, meta);
            }
        }
        // фонтан
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > 6.6) continue;
                if (d <= 5.5) {
                    c.set(dx, -1, dz, STONE_BRICK, 0);
                    c.set(dx, 0, dz, WATER, 0);
                } else {
                    c.set(dx, 0, dz, STONE_BRICK, 0);
                    c.set(dx, 1, dz, STONE_BRICK, c.sbMeta(dx, 1, dz));
                }
                if (d <= 2.8) {
                    c.fill(dx, 0, dz, dx, 2, dz, STONE_BRICK, 0);
                    if (d > 1.8) c.set(dx, 3, dz, STONE_BRICK, 3);
                    else c.set(dx, 3, dz, WATER, 0);
                }
            }
        }
        c.fill(0, 3, 0, 0, 9, 0, STONE_BRICK, 3);
        c.set(0, 10, 0, SEA_LANTERN, 0);
        // скамьи по периметру
        for (int t = -8; t <= 8; t += 4) {
            if (t == 0) continue;
            c.set(t, 1, -11, STONE_BRICK_STAIRS, 2);
            c.set(t, 1, 11, STONE_BRICK_STAIRS, 3);
            c.set(-11, 1, t, STONE_BRICK_STAIRS, 0);
            c.set(11, 1, t, STONE_BRICK_STAIRS, 1);
        }
        // клумбы-деревья по углам
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                int px = sx * 9, pz = sz * 9;
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        boolean rim = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                        c.set(px + dx, 0, pz + dz, rim ? STONE_BRICK : GRASS, 0);
                        if (rim) c.set(px + dx, 1, pz + dz, STONE_SLAB, 5);
                    }
                }
                Nature.oak(c, px, pz, 5);
                lamp(sx * 11, sz * 11);
            }
        }
    }

    // ------------------------------------------------------------------- дома

    void houses() {
        int[] pl = {WHITE, LGRAY, YELLOW, ORANGE};
        // северная сторона улицы запад—восток (лицом на юг, rot 2)
        house(-21, -5, 2, 9, 10, 2, pl[0], 0, true);
        house(-31, -5, 2, 9, 9, 2, pl[1], 1, false);
        house(-41, -5, 2, 9, 11, 2, pl[2], 2, true);
        house(21, -5, 2, 9, 10, 2, pl[3], 1, true);
        tavern(35, -5, 2);
        // южная сторона (лицом на север, rot 0)
        house(-21, 5, 0, 9, 10, 2, pl[2], 3, true);
        house(-31, 5, 0, 9, 9, 1, pl[0], 0, false);
        house(-41, 5, 0, 9, 10, 2, pl[3], 1, true);
        house(21, 5, 0, 9, 10, 2, pl[1], 0, true);
        house(31, 5, 0, 9, 9, 2, pl[0], 2, false);
        house(41, 5, 0, 9, 10, 2, pl[2], 3, true);
        // восточная сторона улицы север—юг (лицом на запад, rot 3)
        house(5, 20, 3, 9, 10, 2, pl[1], 0, true);
        house(5, 31, 3, 9, 9, 2, pl[3], 1, false);
        house(5, 42, 3, 9, 10, 1, pl[0], 2, true);
        house(5, -21, 3, 9, 9, 2, pl[2], 3, true);
        // западная сторона (лицом на восток, rot 1)
        house(-5, 20, 1, 9, 10, 2, pl[3], 1, true);
        house(-5, 31, 1, 9, 9, 2, pl[0], 0, false);
        house(-5, 42, 1, 9, 10, 2, pl[1], 3, true);
        house(-5, -21, 1, 9, 9, 2, pl[2], 2, true);
    }

    /**
     * Фахверковый дом. (bx,bz) — центр фасада, rot — поворот, W — ширина (нечётная), D — глубина.
     * roofKind: 0 кирпич, 1 тёмный дуб, 2 ель, 3 булыжник.
     */
    void house(int bx, int bz, int rot, int W, int D, int floors, int plaster, int roofKind, boolean ridgeAlongW) {
        int h = W / 2;
        int H = 4 * floors;
        Canvas.Xf f = c.xf(rot, bx, bz);
        // пол и расчистка
        f.fill(-h, 0, 0, h, 0, D - 1, PLANKS, SPRUCE);
        f.fill(-h + 1, 1, 1, h - 1, H, D - 2, AIR, 0);
        // стены
        for (int u = -h; u <= h; u++) {
            for (int w = 0; w < D; w++) {
                boolean frontBack = w == 0 || w == D - 1;
                boolean side = Math.abs(u) == h;
                if (!frontBack && !side) continue;
                boolean corner = frontBack && side;
                int idx = frontBack ? u + h : w;
                for (int y = 1; y <= H; y++) {
                    if (y == 1) {
                        int hh = Canvas.hash(f.wx(u, w), f.wz(u, w), 9);
                        f.set(u, y, w, hh < 20 ? MOSSY : COBBLE, 0);
                    } else {
                        f.set(u, y, w, TERRACOTTA, plaster);
                    }
                    if (corner) {
                        f.set(u, y, w, LOG, SPRUCE);
                    } else if (y % 4 == 0) {
                        f.beam(u, y, w, SPRUCE, frontBack);
                    } else if (idx % 3 == 0 && y > 1) {
                        f.set(u, y, w, LOG, SPRUCE);
                    } else if (idx % 3 == 1 && (y % 4 == 2 || y % 4 == 3)) {
                        f.set(u, y, w, GLASS, 0);
                    }
                }
            }
        }
        // дверь спереди
        f.fill(0, 1, 0, 0, 2, 0, AIR, 0);
        f.set(0, 3, 0, PLANKS, DARK_OAK);
        f.set(-1, 3, 0, LOG, SPRUCE);
        f.set(1, 3, 0, LOG, SPRUCE);
        f.fill(-1, 1, 0, -1, 2, 0, LOG, SPRUCE);
        f.fill(1, 1, 0, 1, 2, 0, LOG, SPRUCE);
        f.fill(-1, 0, -1, 1, 0, -1, COBBLE, 0);
        f.torch(-2, 2, -1, 0, -1);
        f.torch(2, 2, -1, 0, -1);
        // перекрытия
        for (int k = 1; k <= floors; k++) {
            int y = 4 * k;
            f.fill(-h + 1, y, 1, h - 1, y, D - 2, PLANKS, SPRUCE);
            f.set(0, y, D / 2, GLOWSTONE, 0);
        }
        if (floors >= 2 && D >= 8) {
            for (int i = 0; i < 4; i++) f.stair(h - 1, 1 + i, 1 + i, SPRUCE_STAIRS, 0, 1, false);
            f.set(h - 1, 4, 2, AIR, 0);
            f.set(h - 1, 4, 3, AIR, 0);
        }
        // крыша
        int[] roof = roofStyle(roofKind);
        gableRoof(f, h, D, H, ridgeAlongW, roof[0], roof[1], roof[2], TERRACOTTA, plaster);
        // украшение фронтонов
        if (ridgeAlongW && h >= 3) {
            for (int w : new int[]{0, D - 1}) {
                f.fill(0, H + 1, w, 0, H + h - 1, w, LOG, SPRUCE);
                f.set(-1, H + 2, w, GLASS, 0);
                f.set(1, H + 2, w, GLASS, 0);
            }
        }
        // дымоход
        int top = H + 1 + 3 + 2;
        f.fill(-(h - 2), H, D - 3, -(h - 2), top, D - 3, STONE_BRICK, 0);
        f.set(-(h - 2), top + 1, D - 3, STONE_SLAB, 5);
        // обстановка
        f.face(-(h - 2), 1, D - 2, FURNACE, 0, -1);
        f.set(-(h - 3), 1, D - 2, CRAFTING, 0);
        f.face(h - 1, 1, D - 2, CHEST, 0, -1);
        f.fill(-1, 1, 2, 1, 1, 3, CARPET, RED);
        f.set(0, 1, D / 2 + 1, FENCE, SPRUCE);
        f.set(0, 2, D / 2 + 1, WOOD_PLATE, 0);
        f.set(-2, 1, D / 2 + 1, SPRUCE_STAIRS, 0);
        f.set(2, 1, D / 2 + 1, SPRUCE_STAIRS, 1);
        if (floors >= 2) {
            f.fill(-h + 1, 5, D - 2, -h + 1, 6, D - 2, BOOKSHELF, 0);
            f.fill(-h + 2, 5, D - 2, -h + 2, 6, D - 2, BOOKSHELF, 0);
            f.face(h - 1, 5, D - 2, CHEST, 0, -1);
            f.fill(-1, 5, 2, 1, 5, 3, CARPET, BLUE);
        }
        // цветочные ящики и цветы у фасада
        for (int u = -h + 2; u <= h - 2; u += 3) {
            if (Math.abs(u) <= 1) continue;
            f.set(u, 1, -1, Canvas.hash(u, bx + bz, 2) < 50 ? POPPY : DANDELION, 0);
        }
    }

    /** {стиль ступеней, блок крыши, мета}. */
    private int[] roofStyle(int kind) {
        switch (kind) {
            case 0: return new int[]{BRICK_STAIRS, BRICK, 0};
            case 1: return new int[]{DARK_OAK_STAIRS, PLANKS, DARK_OAK};
            case 2: return new int[]{SPRUCE_STAIRS, PLANKS, SPRUCE};
            default: return new int[]{COBBLE_STAIRS, COBBLE, 0};
        }
    }

    /**
     * Двускатная крыша. alongW — конёк идёт вдоль глубины (фронтоны на фасаде и на задней стене).
     */
    void gableRoof(Canvas.Xf f, int h, int D, int H, boolean alongW, int stairId, int fillId, int fillMeta,
                   int gableId, int gableMeta) {
        if (alongW) {
            for (int l = 0; ; l++) {
                int ua = -(h + 1) + l, ub = (h + 1) - l, y = H + 1 + l;
                if (ua > ub) break;
                if (ua == ub) {
                    for (int w = -1; w <= D; w++) f.set(ua, y, w, fillId, fillMeta);
                    break;
                }
                for (int w = -1; w <= D; w++) {
                    f.stair(ua, y, w, stairId, 1, 0, false);
                    f.stair(ub, y, w, stairId, -1, 0, false);
                }
                for (int u = ua + 1; u <= ub - 1; u++) {
                    for (int w = 0; w < D; w++) {
                        if (w == 0 || w == D - 1) f.set(u, y, w, gableId, gableMeta);
                        else f.set(u, y, w, fillId, fillMeta);
                    }
                }
            }
        } else {
            for (int l = 0; ; l++) {
                int wa = -1 + l, wb = D - l, y = H + 1 + l;
                if (wa > wb) break;
                if (wa == wb) {
                    for (int u = -h - 1; u <= h + 1; u++) f.set(u, y, wa, fillId, fillMeta);
                    break;
                }
                for (int u = -h - 1; u <= h + 1; u++) {
                    f.stair(u, y, wa, stairId, 0, 1, false);
                    f.stair(u, y, wb, stairId, 0, -1, false);
                }
                for (int w = wa + 1; w <= wb - 1; w++) {
                    for (int u = -h; u <= h; u++) {
                        if (u == -h || u == h) f.set(u, y, w, gableId, gableMeta);
                        else f.set(u, y, w, fillId, fillMeta);
                    }
                }
            }
        }
    }

    // ----------------------------------------------------------------- таверна

    void tavern(int bx, int bz, int rot) {
        house(bx, bz, rot, 15, 11, 2, WHITE, 1, true);
        Canvas.Xf f = c.xf(rot, bx, bz);
        // балкон над входом
        f.fill(-4, 4, -2, 4, 4, -1, PLANKS, DARK_OAK);
        for (int u = -4; u <= 4; u++) f.set(u, 5, -2, FENCE, DARK_OAK);
        f.fill(-4, 5, -2, -4, 5, -1, FENCE, DARK_OAK);
        f.fill(4, 5, -2, 4, 5, -1, FENCE, DARK_OAK);
        for (int u : new int[]{-4, 4}) f.fill(u, 1, -2, u, 3, -2, LOG, SPRUCE);
        f.fill(0, 5, 0, 0, 6, 0, AIR, 0);      // выход на балкон
        // навес над крыльцом
        for (int u = -2; u <= 2; u++) f.stair(u, 4, -3, SPRUCE_STAIRS, 0, 1, false);
        // вывеска на кронштейне
        f.fill(-7, 6, -1, -7, 6, -3, FENCE, DARK_OAK);
        f.fill(-7, 4, -3, -7, 5, -3, PLANKS, DARK_OAK);
        f.fill(-7, 7, -3, -7, 7, -3, FENCE, DARK_OAK);
        f.set(-7, 5, -3, WOOL, YELLOW);
        f.set(-7, 4, -3, WOOL, BROWN);
        // бочки (из брёвен и сена) у входа
        f.fill(6, 1, -1, 6, 2, -1, HAY, 0);
        f.fill(7, 1, -1, 7, 1, -1, HAY, 0);
        // летняя веранда сзади — столы
        for (int u = -3; u <= 3; u += 3) {
            f.set(u, 1, 13, FENCE, SPRUCE);
            f.set(u, 2, 13, WOOD_PLATE, 0);
            f.set(u - 1, 1, 13, SPRUCE_STAIRS, 0);
            f.set(u + 1, 1, 13, SPRUCE_STAIRS, 1);
        }
        // барная стойка внутри
        f.fill(-6, 1, 6, 0, 1, 6, PLANKS, DARK_OAK);
        f.fill(-6, 2, 6, 0, 2, 6, WOOD_SLAB, DARK_OAK);
        for (int u = -6; u <= -1; u += 2) f.fill(u, 1, 9, u, 2, 9, BOOKSHELF, 0);
        f.set(5, 1, 3, CAULDRON, 3);
    }
}
