/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.entity.custom.CustomEntity
 *  cn.nukkit.entity.custom.EntityDefinition
 *  cn.nukkit.entity.custom.EntityManager
 *  cn.nukkit.entity.passive.EntityFox
 *  cn.nukkit.level.format.FullChunk
 *  cn.nukkit.nbt.tag.CompoundTag
 */
package ru.nexora.beasts.entity;

import cn.nukkit.entity.custom.CustomEntity;
import cn.nukkit.entity.custom.EntityDefinition;
import cn.nukkit.entity.custom.EntityManager;
import cn.nukkit.entity.passive.EntityFox;
import cn.nukkit.level.format.FullChunk;
import cn.nukkit.nbt.tag.CompoundTag;

public final class NexoraFoxEntity
extends EntityFox
implements CustomEntity {
    public static final String IDENTIFIER = "nexora:beast_fox";
    private static EntityDefinition definition;

    public NexoraFoxEntity(FullChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    public static synchronized void register() {
        EntityDefinition existing = EntityManager.get().getDefinition(IDENTIFIER);
        if (existing != null) {
            definition = existing;
            return;
        }
        EntityDefinition created = EntityDefinition.builder().identifier(IDENTIFIER).parentEntity("minecraft:fox").spawnEgg(false).alternateName("nexora_beast_fox").implementation(NexoraFoxEntity.class).build();
        EntityManager.get().registerDefinition(created);
        definition = created;
    }

    public EntityDefinition getEntityDefinition() {
        if (definition == null) {
            throw new IllegalStateException("NEXORA fox entity was not registered");
        }
        return definition;
    }

    public int getNetworkId() {
        return this.getEntityDefinition().getRuntimeId();
    }
}

