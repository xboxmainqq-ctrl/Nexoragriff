package ru.nexora.medievalspawn;

/**
 * Куда генератор ставит блоки. В игре это уровень Nukkit, в тестах — память.
 * Координаты мировые.
 */
public interface BlockSink {
    void set(int x, int y, int z, int id, int meta);

    /** Идентификатор блока в мире (0 = воздух). */
    int get(int x, int y, int z);
}
