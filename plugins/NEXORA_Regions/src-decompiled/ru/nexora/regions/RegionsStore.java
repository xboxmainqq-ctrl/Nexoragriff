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
        // Region changes are infrequent; persist each completed mutation immediately
        // so a process crash cannot discard claims, trust lists or flag updates.
        this.flush();
    }

    void flush() {
        if (this.dirty) {
            this.cfg.save();
            this.dirty = false;
        }
    }
}

