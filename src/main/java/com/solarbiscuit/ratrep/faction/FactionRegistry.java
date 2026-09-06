package com.solarbiscuit.ratrep.faction;

import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FactionRegistry {
    private static Map<ResourceLocation, Faction> factions = Map.of();

    private FactionRegistry() {}

    public static void replace(Map<ResourceLocation, Faction> next) {
        Map<ResourceLocation, Faction> copy = new LinkedHashMap<>();
        next.forEach((id, faction) -> {
            if (faction != null && faction.enabled()) {
                copy.put(id, faction);
            }
        });
        factions = Collections.unmodifiableMap(copy);
    }

    public static Faction get(ResourceLocation id) {
        return id == null ? null : factions.get(id);
    }

    public static Collection<Faction> all() {
        return factions.values();
    }

    public static Map<ResourceLocation, Faction> snapshot() {
        return factions;
    }

    public static boolean isEmpty() {
        return factions.isEmpty();
    }
}
