package com.solarbiscuit.ratrep.faction;

import com.solarbiscuit.ratrep.RatRep;
import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class Factions {
    public static final ResourceLocation VIRTUE = RatRep.id("virtue");
    public static final ResourceLocation AETHER = RatRep.id("aether");
    public static final ResourceLocation NATURE = RatRep.id("nature");
    public static final ResourceLocation NEUTRAL = RatRep.id("neutral");
    public static final ResourceLocation MAGIC = RatRep.id("magic");
    public static final ResourceLocation ENDER = RatRep.id("ender");
    public static final ResourceLocation NETHER = RatRep.id("nether");
    public static final ResourceLocation EVIL = RatRep.id("evil");

    /** @deprecated Use {@link #AETHER}. Kept so older Solar's Mobs jars do not NoSuchFieldError. */
    @Deprecated
    public static final ResourceLocation HOLY = AETHER;
    /** @deprecated Use {@link #NETHER}. Kept so older Solar's Mobs jars do not NoSuchFieldError. */
    @Deprecated
    public static final ResourceLocation DEMONIC = NETHER;

    public static final List<ResourceLocation> DISPLAY_ORDER = List.of(
            VIRTUE, AETHER, NATURE, NEUTRAL, MAGIC, ENDER, NETHER, EVIL);

    private static final Map<ResourceLocation, ResourceLocation> OPPOSITES = Map.of(
            VIRTUE, EVIL,
            EVIL, VIRTUE,
            AETHER, NETHER,
            NETHER, AETHER);

    private static final Map<ResourceLocation, ResourceLocation> ALIASES = Map.of(
            RatRep.id("holy"), AETHER,
            RatRep.id("demonic"), NETHER);

    private Factions() {}

    public static ResourceLocation canonicalize(ResourceLocation id) {
        if (id == null) {
            return null;
        }
        ResourceLocation aliased = ALIASES.get(id);
        if (aliased != null) {
            return aliased;
        }
        if ("minecraft".equals(id.getNamespace())) {
            if ("holy".equals(id.getPath())) {
                return AETHER;
            }
            if ("demonic".equals(id.getPath())) {
                return NETHER;
            }
        }
        return id;
    }

    public static ResourceLocation opposite(ResourceLocation id) {
        return id == null ? null : OPPOSITES.get(id);
    }

    public static int displayIndex(ResourceLocation id) {
        int index = DISPLAY_ORDER.indexOf(id);
        return index < 0 ? DISPLAY_ORDER.size() : index;
    }

    public static Comparator<Faction> displayComparator() {
        return Comparator
                .comparingInt((Faction faction) -> displayIndex(faction.id()))
                .thenComparing(faction -> faction.id().toString());
    }
}
