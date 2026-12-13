/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.entity.custom.CustomEntity
 *  cn.nukkit.entity.custom.EntityDefinition
 *  cn.nukkit.entity.custom.EntityManager
 *  cn.nukkit.entity.mob.EntityWolf
 *  cn.nukkit.level.format.FullChunk
 *  cn.nukkit.nbt.tag.CompoundTag
 */
package ru.nexora.beasts.entity;

import cn.nukkit.entity.custom.CustomEntity;
import cn.nukkit.entity.custom.EntityDefinition;
import cn.nukkit.entity.custom.EntityManager;
import cn.nukkit.entity.mob.EntityWolf;
import cn.nukkit.level.format.FullChunk;
import cn.nukkit.nbt.tag.CompoundTag;

public final class NexoraDragonEntity
extends EntityWolf
implements CustomEntity {
    public static final String IDENTIFIER = "nexora:beast_dragon";
    private static EntityDefinition definition;

    public NexoraDragonEntity(FullChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    public float getGravity() {
        return 0.0f;
    }

    public static synchronized void register() {
        EntityDefinition existing = EntityManager.get().getDefinition(IDENTIFIER);
        if (existing != null) {
            definition = existing;
            return;
        }
        EntityDefinition created = EntityDefinition.builder().identifier(IDENTIFIER).parentEntity("minecraft:wolf").spawnEgg(false).alternateName("nexora_beast_dragon").implementation(NexoraDragonEntity.class).build();
        EntityManager.get().registerDefinition(created);
        definition = created;
    }

    public EntityDefinition getEntityDefinition() {
        if (definition == null) {
            throw new IllegalStateException("NEXORA dragon entity was not registered");
        }
        return definition;
    }

    public int getNetworkId() {
        return this.getEntityDefinition().getRuntimeId();
    }
}

