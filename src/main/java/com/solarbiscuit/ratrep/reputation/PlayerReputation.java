package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.Factions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class PlayerReputation {
    public static final int DEFAULT_MIN = -1000;
    public static final int DEFAULT_MAX = 1000;

    private static final Map<String, ResourceLocation> LEGACY_KEYS = Map.of(
            "VIRTUE", Factions.VIRTUE,
            "NEUTRAL", Factions.NEUTRAL,
            "EVIL", Factions.EVIL,
            "HOLY", Factions.AETHER,
            "AETHER", Factions.AETHER,
            "DEMONIC", Factions.NETHER,
            "NETHER", Factions.NETHER,
            "ENDER", Factions.ENDER,
            "NATURE", Factions.NATURE,
            "MAGIC", Factions.MAGIC
    );

    private final Map<ResourceLocation, Integer> scores = new HashMap<>();

    public int get(ResourceLocation faction) {
        return this.scores.getOrDefault(faction, 0);
    }

    public int set(ResourceLocation faction, int value, int min, int max) {
        int clamped = Mth.clamp(value, min, max);
        this.scores.put(faction, clamped);
        return clamped;
    }

    public void copyFrom(PlayerReputation other) {
        this.scores.clear();
        this.scores.putAll(other.scores);
    }

    public boolean isEmpty() {
        return this.scores.isEmpty() || this.scores.values().stream().allMatch(v -> v == 0);
    }

    public Map<ResourceLocation, Integer> snapshot() {
        return Map.copyOf(this.scores);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        this.scores.forEach((faction, value) -> {
            if (value != 0) {
                tag.putInt(faction.toString(), value);
            }
        });
        return tag;
    }

    public void load(CompoundTag tag) {
        this.scores.clear();
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = parseKey(key);
            if (id != null) {
                this.scores.put(id, tag.getInt(key));
            }
        }
    }

    private static ResourceLocation parseKey(String key) {
        ResourceLocation legacy = LEGACY_KEYS.get(key.toUpperCase(Locale.ROOT));
        if (legacy != null) {
            return legacy;
        }
        return Factions.canonicalize(ResourceLocation.tryParse(key));
    }
}
