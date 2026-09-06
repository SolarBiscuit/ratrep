package com.solarbiscuit.ratrep.faction;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

public final class FactionLookup {
    private static Map<ResourceLocation, ResourceLocation> byEntity = Map.of();
    private static Map<TagKey<EntityType<?>>, ResourceLocation> byTag = Map.of();

    private FactionLookup() {}

    public static void replace(Map<ResourceLocation, ResourceLocation> entities,
                               Map<TagKey<EntityType<?>>, ResourceLocation> tags) {
        byEntity = Map.copyOf(entities);
        byTag = Map.copyOf(tags);
    }

    public static ResourceLocation idOf(LivingEntity entity) {
        if (entity instanceof Factioned factioned) {
            return factioned.getFactionId();
        }
        ResourceLocation direct = byEntity.get(EntityType.getKey(entity.getType()));
        if (direct != null) {
            return direct;
        }
        for (Map.Entry<TagKey<EntityType<?>>, ResourceLocation> entry : byTag.entrySet()) {
            if (entity.getType().is(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    public static Faction factionOf(LivingEntity entity) {
        return FactionRegistry.get(idOf(entity));
    }

    public static TagKey<EntityType<?>> entityTag(ResourceLocation id) {
        return TagKey.create(Registries.ENTITY_TYPE, id);
    }

    public static Map<ResourceLocation, ResourceLocation> entitySnapshot() {
        return byEntity;
    }

    public static Map<ResourceLocation, ResourceLocation> tagSnapshot() {
        Map<ResourceLocation, ResourceLocation> copy = new HashMap<>();
        byTag.forEach((tag, faction) -> copy.put(tag.location(), faction));
        return copy;
    }
}
