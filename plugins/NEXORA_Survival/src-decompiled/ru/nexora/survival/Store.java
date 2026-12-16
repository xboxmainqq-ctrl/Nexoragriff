/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.utils.Config
 */
package ru.nexora.survival;

import cn.nukkit.utils.Config;
import java.io.File;

final class Store {
    private final File file;
    Config cfg;
    private boolean dirty;

    Store(File file) {
        this.file = file;
        this.cfg = new Config(file, 2);
    }

    void reload() {
        this.cfg = new Config(this.file, 2);
        this.dirty = false;
    }

    void touch() {
        this.dirty = true;
    }

    void flush() {
        if (!this.dirty) {
            return;
        }
        this.cfg.save();
        this.dirty = false;
    }
}

