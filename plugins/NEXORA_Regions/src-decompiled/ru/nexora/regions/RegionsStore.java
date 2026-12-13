/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.utils.Config
 */
package ru.nexora.regions;

import cn.nukkit.utils.Config;
import java.io.File;

final class RegionsStore {
    final Config cfg;
    private boolean dirty;

    RegionsStore(File file) {
        this.cfg = new Config(file, 2);
    }

    void touch() {
        this.dirty = true;
    }

    void flush() {
        if (this.dirty) {
            this.cfg.save();
            this.dirty = false;
        }
    }
}

