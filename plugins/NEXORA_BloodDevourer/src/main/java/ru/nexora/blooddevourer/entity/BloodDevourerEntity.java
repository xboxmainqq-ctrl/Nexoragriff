package ru.nexora.blooddevourer.entity;

import cn.nukkit.entity.custom.CustomEntity;
import cn.nukkit.entity.custom.EntityDefinition;
import cn.nukkit.entity.custom.EntityManager;
import cn.nukkit.entity.mob.EntityZombie;
import cn.nukkit.level.format.FullChunk;
import cn.nukkit.nbt.tag.CompoundTag;

public final class BloodDevourerEntity extends EntityZombie implements CustomEntity {
    public static final String IDENTIFIER = "nexora:blood_devourer";
    private static EntityDefinition definition;

    public BloodDevourerEntity(FullChunk chunk, CompoundTag nbt) {
        super(chunk, nbt);
    }

    public static synchronized void register() {
        EntityDefinition existing = EntityManager.get().getDefinition(IDENTIFIER);
        if (existing != null) {
            definition = existing;
            return;
        }
        definition = EntityDefinition.builder()
            .identifier(IDENTIFIER)
            .parentEntity("minecraft:zombie")
            .spawnEgg(false)
            .alternateName("nexora_blood_devourer")
            .implementation(BloodDevourerEntity.class)
            .build();
        EntityManager.get().registerDefinition(definition);
    }

    @Override
    public EntityDefinition getEntityDefinition() {
        if (definition == null) {
            throw new IllegalStateException("Blood Devourer entity is not registered");
        }
        return definition;
    }

    @Override
    public int getNetworkId() {
        return getEntityDefinition().getRuntimeId();
    }

    @Override
    public float getWidth() {
        return 3.8F;
    }

    @Override
    public float getLength() {
        return 3.0F;
    }

    @Override
    public float getHeight() {
        return 5.2F;
    }
}
