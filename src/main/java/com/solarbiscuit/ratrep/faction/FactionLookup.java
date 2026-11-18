package com.solarbiscuit.ratrep.faction;

import com.solarbiscuit.ratrep.config.RatRepCommonConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class FactionLookup {
    private static Map<ResourceLocation, ResourceLocation> datapackEntities = Map.of();
    private static Map<TagKey<EntityType<?>>, ResourceLocation> datapackTags = Map.of();
    private static Map<ResourceLocation, ResourceLocation> byEntity = Map.of();
    private static Map<TagKey<EntityType<?>>, ResourceLocation> byTag = Map.of();
    private static Set<ResourceLocation> blocked = Set.of();

    private FactionLookup() {}

    public static void replaceDatapack(Map<ResourceLocation, ResourceLocation> entities,
                                       Map<TagKey<EntityType<?>>, ResourceLocation> tags) {
        datapackEntities = Map.copyOf(entities);
        datapackTags = Map.copyOf(tags);
        rebuild();
    }

    public static void rebuild() {
        if (!RatRepCommonConfig.SPEC.isLoaded()) {
            replace(datapackEntities, datapackTags, Set.of());
            return;
        }
        Map<ResourceLocation, ResourceLocation> extras = RatRepCommonConfig.extras();
        Set<ResourceLocation> removals = RatRepCommonConfig.removals();
        Set<ResourceLocation> removed = new HashSet<>(removals);
        extras.keySet().forEach(removed::remove);

        Map<ResourceLocation, ResourceLocation> merged = new HashMap<>(datapackEntities);
        merged.putAll(extras);

        replace(merged, datapackTags, removed);
    }

    public static void replace(Map<ResourceLocation, ResourceLocation> entities,
                               Map<TagKey<EntityType<?>>, ResourceLocation> tags) {
        replace(entities, tags, Set.of());
    }

    public static void replace(Map<ResourceLocation, ResourceLocation> entities,
                               Map<TagKey<EntityType<?>>, ResourceLocation> tags,
                               Set<ResourceLocation> removed) {
        byEntity = Map.copyOf(entities);
        byTag = Map.copyOf(tags);
        blocked = Set.copyOf(removed);
    }

    public static ResourceLocation idOf(LivingEntity entity) {
        ResourceLocation key = EntityType.getKey(entity.getType());
        if (blocked.contains(key)) {
            return null;
        }
        ResourceLocation direct = byEntity.get(key);
        if (direct != null) {
            return direct;
        }
        if (entity instanceof com.solarbiscuit.ratlib.faction.Factioned factioned) {
            return factioned.getFactionId();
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

    public static Set<ResourceLocation> blockedSnapshot() {
        return blocked;
    }
}
