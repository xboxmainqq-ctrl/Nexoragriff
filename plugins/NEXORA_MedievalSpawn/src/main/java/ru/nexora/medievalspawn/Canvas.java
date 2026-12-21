package ru.nexora.medievalspawn;

import static ru.nexora.medievalspawn.B.*;

/**
 * Холст: локальные координаты (0,0) — центр спавна, y=0 — верхний слой земли.
 * Ось x на восток, z на юг (север = -z).
 */
final class Canvas {
    final BlockSink sink;
    final int ox, gy, oz;

    Canvas(BlockSink sink, int originX, int groundY, int originZ) {
        this.sink = sink;
        this.ox = originX;
        this.gy = groundY;
        this.oz = originZ;
    }

    void set(int x, int y, int z, int id, int meta) {
        sink.set(ox + x, gy + y, oz + z, id, meta);
    }

    void set(int x, int y, int z, int id) {
        set(x, y, z, id, 0);
    }

    int get(int x, int y, int z) {
        return sink.get(ox + x, gy + y, oz + z);
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, int id, int meta) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    set(x, y, z, id, meta);
    }

    void fill(int x1, int y1, int z1, int x2, int y2, int z2, int id) {
        fill(x1, y1, z1, x2, y2, z2, id, 0);
    }

    /** Псевдослучайное число 0..99, всегда одно и то же для одной точки. */
    static int hash(int x, int z, int salt) {
        int h = x * 374761393 + z * 668265263 + salt * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;
        return (h & 0x7fffffff) % 100;
    }

    /** Каменный кирпич с редким мхом и трещинами. */
    int sbMeta(int x, int y, int z) {
        int h = hash(x + y * 31, z - y * 17, 7);
        if (h < 12) return 1;
        if (h < 26) return 2;
        return 0;
    }

    void sb(int x, int y, int z) {
        set(x, y, z, STONE_BRICK, sbMeta(x, y, z));
    }

    void sbFill(int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++)
                    sb(x, y, z);
    }

    /** Мета ступеней: направление, в которое ступень поднимается (0=E,1=W,2=S,3=N), +4 перевёрнутая. */
    static int dirMeta(int dx, int dz) {
        if (dx > 0) return 0;
        if (dx < 0) return 1;
        if (dz > 0) return 2;
        return 3;
    }

    /** Мета направленных блоков (печь, сундук, лестница): куда «смотрит» лицевая сторона. */
    static int faceMeta(int dx, int dz) {
        if (dz < 0) return 2;
        if (dz > 0) return 3;
        if (dx < 0) return 4;
        return 5;
    }

    /** Круглая площадка. */
    void disc(int cx, int cz, int y, double r, int id, int meta) {
        int ir = (int) Math.ceil(r);
        for (int dx = -ir; dx <= ir; dx++)
            for (int dz = -ir; dz <= ir; dz++)
                if (Math.sqrt(dx * dx + dz * dz) <= r) set(cx + dx, y, cz + dz, id, meta);
    }

    /** Пирамидальная («коническая») крыша из ступеней. */
    void cone(int cx, int y0, int cz, int r, int stairId, int fillId, int fillMeta) {
        for (int l = 0; l <= r + 1; l++) {
            double rr = r - l + 0.5;
            if (rr < 0) break;
            int y = y0 + l;
            int ir = (int) Math.ceil(rr);
            for (int dx = -ir; dx <= ir; dx++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > rr) continue;
                    if (dx == 0 && dz == 0) {
                        set(cx, y, cz, fillId, fillMeta);
                        continue;
                    }
                    if (d > rr - 1.0) {
                        int dir;
                        if (Math.abs(dx) >= Math.abs(dz)) dir = dx > 0 ? 1 : 0;
                        else dir = dz > 0 ? 3 : 2;
                        set(cx + dx, y, cz + dz, stairId, dir);
                    } else {
                        set(cx + dx, y, cz + dz, fillId, fillMeta);
                    }
                }
            }
        }
    }

    /** Круглая башня: оболочка, пустое нутро, перекрытия, щели-окна, лестница-стремянка. */
    void tower(int cx, int cz, double outerR, int height, int[] floors) {
        double innerR = outerR - 1.6;
        int lx = (int) Math.floor(innerR); // столбец стремянки
        int ir = (int) Math.ceil(outerR);
        for (int dx = -ir; dx <= ir; dx++) {
            for (int dz = -ir; dz <= ir; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > outerR) continue;
                boolean shell = d > innerR;
                for (int y = 1; y <= height; y++) {
                    if (shell) {
                        boolean slit = Math.abs(dx) == Math.abs(dz) && dx != 0 && (y == 5 || y == 6 || y == 12 || y == 13) && y < height - 1;
                        if (slit) set(cx + dx, y, cz + dz, GLASS, 0);
                        else sb(cx + dx, y, cz + dz);
                    } else {
                        set(cx + dx, y, cz + dz, AIR, 0);
                    }
                }
                if (!shell) {
                    set(cx + dx, 0, cz + dz, COBBLE, 0);
                    for (int fy : floors) {
                        if (dx == lx && dz == 0) continue; // проём под лестницу
                        set(cx + dx, fy, cz + dz, PLANKS, SPRUCE);
                    }
                }
            }
        }
        // стремянка у восточной стены
        for (int y = 1; y <= height - 1; y++) set(cx + lx, y, cz, LADDER, 4);
        // кольцо-карниз
        disc(cx, cz, height + 1, outerR + 0.8, STONE_SLAB, 3);
        disc(cx, cz, height + 1, outerR - 0.2, STONE_BRICK, 0);
    }

    /** Квадратный шпиль-пирамида: half — половина стороны основания. */
    void pyramid(int cx, int y0, int cz, int half, int stairId, int fillId, int fillMeta) {
        for (int l = 0; l <= half; l++) {
            int r = half - l;
            int y = y0 + l;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean edgeX = Math.abs(dx) == r;
                    boolean edgeZ = Math.abs(dz) == r;
                    if (r == 0) {
                        set(cx, y, cz, fillId, fillMeta);
                    } else if (edgeX && edgeZ) {
                        set(cx + dx, y, cz + dz, fillId, fillMeta);
                    } else if (edgeX) {
                        set(cx + dx, y, cz + dz, stairId, dx > 0 ? 1 : 0);
                    } else if (edgeZ) {
                        set(cx + dx, y, cz + dz, stairId, dz > 0 ? 3 : 2);
                    } else {
                        set(cx + dx, y, cz + dz, fillId, fillMeta);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- поворот

    Xf xf(int rot, int x, int z) {
        return new Xf(rot, x, z);
    }

    /**
     * Повёрнутая система координат. u — вбок, w — вглубь (при rot=0: u=x, w=z).
     * rot 1: w смотрит на запад, rot 2: на север, rot 3: на восток.
     */
    final class Xf {
        final int k, bx, bz;

        Xf(int k, int bx, int bz) {
            this.k = ((k % 4) + 4) % 4;
            this.bx = bx;
            this.bz = bz;
        }

        int rx(int u, int w) {
            switch (k) {
                case 1: return -w;
                case 2: return -u;
                case 3: return w;
                default: return u;
            }
        }

        int rz(int u, int w) {
            switch (k) {
                case 1: return u;
                case 2: return -w;
                case 3: return -u;
                default: return w;
            }
        }

        int wx(int u, int w) {
            return bx + rx(u, w);
        }

        int wz(int u, int w) {
            return bz + rz(u, w);
        }

        void set(int u, int v, int w, int id, int meta) {
            Canvas.this.set(wx(u, w), v, wz(u, w), id, meta);
        }

        void set(int u, int v, int w, int id) {
            set(u, v, w, id, 0);
        }

        void fill(int u1, int v1, int w1, int u2, int v2, int w2, int id, int meta) {
            for (int u = Math.min(u1, u2); u <= Math.max(u1, u2); u++)
                for (int v = Math.min(v1, v2); v <= Math.max(v1, v2); v++)
                    for (int w = Math.min(w1, w2); w <= Math.max(w1, w2); w++)
                        set(u, v, w, id, meta);
        }

        void fill(int u1, int v1, int w1, int u2, int v2, int w2, int id) {
            fill(u1, v1, w1, u2, v2, w2, id, 0);
        }

        void sb(int u, int v, int w) {
            Canvas.this.sb(wx(u, w), v, wz(u, w));
        }

        void sbFill(int u1, int v1, int w1, int u2, int v2, int w2) {
            for (int u = Math.min(u1, u2); u <= Math.max(u1, u2); u++)
                for (int v = Math.min(v1, v2); v <= Math.max(v1, v2); v++)
                    for (int w = Math.min(w1, w2); w <= Math.max(w1, w2); w++)
                        sb(u, v, w);
        }

        /** Локальное направление (du,dw) в мировой вектор (dx,dz). */
        int[] dir(int du, int dw) {
            return new int[]{rx(du, dw), rz(du, dw)};
        }

        /** Ступень: поднимается в локальную сторону (du,dw); up — перевёрнутая. */
        void stair(int u, int v, int w, int id, int du, int dw, boolean up) {
            int[] d = dir(du, dw);
            set(u, v, w, id, dirMeta(d[0], d[1]) + (up ? 4 : 0));
        }

        /** Направленный блок (печь, сундук, лестница), лицевая сторона в локальную (du,dw). */
        void face(int u, int v, int w, int id, int du, int dw) {
            int[] d = dir(du, dw);
            set(u, v, w, id, faceMeta(d[0], d[1]));
        }

        /** Настенный факел, направленный в локальную сторону (du,dw) — от стены. */
        void torch(int u, int v, int w, int du, int dw) {
            int[] d = dir(du, dw);
            int meta = d[0] > 0 ? 1 : d[0] < 0 ? 2 : d[1] > 0 ? 3 : 4;
            set(u, v, w, TORCH, meta);
        }

        /** Бревно, лежащее вдоль u (alongU) или вдоль w. */
        void beam(int u, int v, int w, int type, boolean alongU) {
            boolean worldX = (k % 2 == 0) == alongU;
            set(u, v, w, LOG, type + (worldX ? 4 : 8));
        }
    }
}
