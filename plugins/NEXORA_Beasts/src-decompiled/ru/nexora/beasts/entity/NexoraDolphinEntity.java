/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.nukkit.entity.custom.CustomEntity
 *  cn.nukkit.entity.custom.EntityDefinition
 *  cn.nukkit.entity.custom.EntityManager
 *  cn.nukkit.entity.passive.EntityDolphin
 *  cn.nukkit.level.format.FullChunk
 *  cn.nukkit.nbt.tag.CompoundTag
 */
package ru.nexora.beasts.entity;

import cn.nukkit.entity.custom.CustomEntity;
import cn.nukkit.entity.custom.EntityDefinition;
import cn.nukkit.entity.custom.EntityManager;
import cn.nukkit.entity.passive.EntityDolphin;
import cn.nukkit.level.format.FullChunk;
import cn.nukkit.nbt.tag.CompoundTag;

public final class NexoraDolphinEntity
extends EntityDolphin
implements CustomEntity {
    public static final String IDENTIFIER = "nexora:beast_dolphin";
    private static EntityDefinition definition;

    public NexoraDolphinEntity(FullChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    public static synchronized void register() {
        EntityDefinition existing = EntityManager.get().getDefinition(IDENTIFIER);
        if (existing != null) {
            definition = existing;
            return;
        }
        definition = EntityDefinition.builder().identifier(IDENTIFIER).parentEntity("minecraft:dolphin").spawnEgg(false).alternateName("nexora_beast_dolphin").implementation(NexoraDolphinEntity.class).build();
        EntityManager.get().registerDefinition(definition);
    }

    public EntityDefinition getEntityDefinition() {
        if (definition == null) {
            throw new IllegalStateException("NEXORA dolphin entity was not registered");
        }
        return definition;
    }

    public int getNetworkId() {
        return this.getEntityDefinition().getRuntimeId();
    }
}

