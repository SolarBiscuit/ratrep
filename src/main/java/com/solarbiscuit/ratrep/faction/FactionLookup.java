package com.solarbiscuit.ratrep.faction;

import com.solarbiscuit.ratrep.config.RatRepCommonConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Entity → faction lookup.
 *
 * <p>Lookup order (first match wins): config/datapack removal, direct entity mapping,
 * {@code Factioned} code, entity-type tags in rule order. Tag rules keep the order they were
 * given in (datapack files sorted by id, then in-file order), so an entity in two mapped tags
 * always resolves the same way on every launch and on both sides.
 *
 * <p>The type-based part of the lookup is cached per {@link EntityType}. The cache is dropped
 * whenever the tables change and when tags are rebound ({@link #invalidateCache()}).
 */
public final class FactionLookup {
    private static final Comparator<ResourceLocation> BY_ID = Comparator.comparing(ResourceLocation::toString);

    private enum Kind { BLOCKED, DIRECT, OTHER }

    /** Type-level result. For OTHER, {@code faction} is the tag result (may be null). */
    private record Resolution(Kind kind, ResourceLocation faction) {}

    private static final Resolution BLOCKED = new Resolution(Kind.BLOCKED, null);
    private static final Resolution NONE = new Resolution(Kind.OTHER, null);

    private record TagRule(TagKey<EntityType<?>> tag, ResourceLocation faction) {}

    /** One immutable generation of the tables plus its own cache; swapped atomically. */
    private record State(Map<ResourceLocation, ResourceLocation> byEntity,
                         List<TagRule> tags,
                         Set<ResourceLocation> blocked,
                         ConcurrentHashMap<EntityType<?>, Resolution> cache) {
        State withFreshCache() {
            return new State(this.byEntity, this.tags, this.blocked, new ConcurrentHashMap<>());
        }
    }

    private static volatile Map<ResourceLocation, ResourceLocation> datapackEntities = Map.of();
    private static volatile Map<TagKey<EntityType<?>>, ResourceLocation> datapackTags = Map.of();
    private static volatile State state = new State(Map.of(), List.of(), Set.of(), new ConcurrentHashMap<>());

    private FactionLookup() {}

    /** Datapack tables. Iteration order of {@code tags} is kept as the tag match order. */
    public static void replaceDatapack(Map<ResourceLocation, ResourceLocation> entities,
                                       Map<TagKey<EntityType<?>>, ResourceLocation> tags) {
        datapackEntities = Collections.unmodifiableMap(new LinkedHashMap<>(entities));
        datapackTags = Collections.unmodifiableMap(new LinkedHashMap<>(tags));
        rebuild();
    }

    public static void rebuild() {
        if (!RatRepCommonConfig.SPEC.isLoaded()) {
            replace(datapackEntities, datapackTags, Set.of());
            return;
        }
        Map<ResourceLocation, ResourceLocation> extras = RatRepCommonConfig.extras();
        Set<ResourceLocation> removed = new HashSet<>(RatRepCommonConfig.removals());
        extras.keySet().forEach(removed::remove);

        Map<ResourceLocation, ResourceLocation> merged = new LinkedHashMap<>(datapackEntities);
        merged.putAll(extras);

        replace(merged, datapackTags, removed);
    }

    public static void replace(Map<ResourceLocation, ResourceLocation> entities,
                               Map<TagKey<EntityType<?>>, ResourceLocation> tags) {
        replace(entities, tags, Set.of());
    }

    /**
     * Replaces the live tables. Entities and removals are stored sorted by id (so snapshots and
     * sync packets are byte-identical run to run); tag rules keep {@code tags}' iteration order.
     */
    public static void replace(Map<ResourceLocation, ResourceLocation> entities,
                               Map<TagKey<EntityType<?>>, ResourceLocation> tags,
                               Set<ResourceLocation> removed) {
        List<TagRule> rules = new ArrayList<>(tags.size());
        tags.forEach((tag, faction) -> rules.add(new TagRule(tag, faction)));
        state = new State(sortedMap(entities), List.copyOf(rules), sortedSet(removed), new ConcurrentHashMap<>());
    }

    /** Drops cached per-type results. Call when entity-type tags are rebound. */
    public static void invalidateCache() {
        state = state.withFreshCache();
    }

    public static ResourceLocation idOf(LivingEntity entity) {
        State current = state;
        EntityType<?> type = entity.getType();
        Resolution resolution = current.cache.get(type);
        if (resolution == null) {
            resolution = resolve(current, type);
            current.cache.putIfAbsent(type, resolution);
        }
        switch (resolution.kind) {
            case BLOCKED:
                return null;
            case DIRECT:
                return resolution.faction;
            default:
                if (entity instanceof com.solarbiscuit.ratlib.faction.Factioned factioned) {
                    return factioned.getFactionId();
                }
                return resolution.faction;
        }
    }

    private static Resolution resolve(State current, EntityType<?> type) {
        ResourceLocation key = EntityType.getKey(type);
        if (current.blocked.contains(key)) {
            return BLOCKED;
        }
        ResourceLocation direct = current.byEntity.get(key);
        if (direct != null) {
            return new Resolution(Kind.DIRECT, direct);
        }
        for (TagRule rule : current.tags) {
            if (type.is(rule.tag)) {
                return new Resolution(Kind.OTHER, rule.faction);
            }
        }
        return NONE;
    }

    public static Faction factionOf(LivingEntity entity) {
        return FactionRegistry.get(idOf(entity));
    }

    public static TagKey<EntityType<?>> entityTag(ResourceLocation id) {
        return TagKey.create(Registries.ENTITY_TYPE, id);
    }

    /** Entity → faction, sorted by entity id. */
    public static Map<ResourceLocation, ResourceLocation> entitySnapshot() {
        return state.byEntity;
    }

    /** Tag id → faction, in tag match order. */
    public static Map<ResourceLocation, ResourceLocation> tagSnapshot() {
        Map<ResourceLocation, ResourceLocation> copy = new LinkedHashMap<>();
        for (TagRule rule : state.tags) {
            copy.putIfAbsent(rule.tag.location(), rule.faction);
        }
        return copy;
    }

    /** Removed entity ids, sorted. */
    public static Set<ResourceLocation> blockedSnapshot() {
        return state.blocked;
    }

    private static Map<ResourceLocation, ResourceLocation> sortedMap(Map<ResourceLocation, ResourceLocation> in) {
        List<ResourceLocation> keys = new ArrayList<>(in.keySet());
        keys.sort(BY_ID);
        Map<ResourceLocation, ResourceLocation> out = new LinkedHashMap<>();
        for (ResourceLocation key : keys) {
            out.put(key, in.get(key));
        }
        return Collections.unmodifiableMap(out);
    }

    private static Set<ResourceLocation> sortedSet(Collection<ResourceLocation> in) {
        List<ResourceLocation> keys = new ArrayList<>(in);
        keys.sort(BY_ID);
        return Collections.unmodifiableSet(new LinkedHashSet<>(keys));
    }
}
