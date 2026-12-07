package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.faction.Factions;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class PlayerReputation {
    public static final int DEFAULT_MIN = -1000;
    public static final int DEFAULT_MAX = 1000;

    private static final Comparator<ResourceLocation> BY_ID = Comparator.comparing(ResourceLocation::toString);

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

    // Primitive values: no Integer boxing on every write (the Integer cache only covers -128..127).
    private final Object2IntOpenHashMap<ResourceLocation> scores = new Object2IntOpenHashMap<>();

    public PlayerReputation() {
        this.scores.defaultReturnValue(0);
    }

    public int get(ResourceLocation faction) {
        return this.scores.getInt(faction);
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
        for (IntIterator it = this.scores.values().iterator(); it.hasNext(); ) {
            if (it.nextInt() != 0) {
                return false;
            }
        }
        return true;
    }

    /** Immutable copy, ordered by faction id so anything built from it is deterministic. */
    public Map<ResourceLocation, Integer> snapshot() {
        Map<ResourceLocation, Integer> out = new LinkedHashMap<>();
        for (ResourceLocation id : sortedKeys()) {
            out.put(id, this.scores.getInt(id));
        }
        return Collections.unmodifiableMap(out);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        for (ResourceLocation id : sortedKeys()) {
            int value = this.scores.getInt(id);
            if (value != 0) {
                tag.putInt(id.toString(), value);
            }
        }
        return tag;
    }

    /**
     * Loads saved standings. Canonical {@code namespace:path} keys win over legacy keys
     * ({@code HOLY}, {@code ratrep:demonic}, ...) that resolve to the same faction.
     */
    public void load(CompoundTag tag) {
        this.scores.clear();
        List<String> keys = new ArrayList<>(tag.getAllKeys());
        Collections.sort(keys);
        List<String> legacy = new ArrayList<>();
        for (String key : keys) {
            ResourceLocation parsed = LEGACY_KEYS.containsKey(key.toUpperCase(Locale.ROOT))
                    ? null
                    : ResourceLocation.tryParse(key);
            if (parsed != null && parsed.equals(Factions.canonicalize(parsed))) {
                this.scores.put(parsed, tag.getInt(key));
            } else {
                legacy.add(key);
            }
        }
        for (String key : legacy) {
            ResourceLocation id = parseKey(key);
            if (id != null && !this.scores.containsKey(id)) {
                this.scores.put(id, tag.getInt(key));
            }
        }
    }

    private List<ResourceLocation> sortedKeys() {
        List<ResourceLocation> keys = new ArrayList<>(this.scores.size());
        for (Object2IntMap.Entry<ResourceLocation> entry : this.scores.object2IntEntrySet()) {
            keys.add(entry.getKey());
        }
        keys.sort(BY_ID);
        return keys;
    }

    private static ResourceLocation parseKey(String key) {
        ResourceLocation legacy = LEGACY_KEYS.get(key.toUpperCase(Locale.ROOT));
        if (legacy != null) {
            return legacy;
        }
        return Factions.canonicalize(ResourceLocation.tryParse(key));
    }
}
