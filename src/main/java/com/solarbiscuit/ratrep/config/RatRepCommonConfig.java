package com.solarbiscuit.ratrep.config;

import com.solarbiscuit.ratrep.faction.Factions;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RatRepCommonConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> VIRTUE_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> VIRTUE_REMOVE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AETHER_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> AETHER_REMOVE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NATURE_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NATURE_REMOVE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NEUTRAL_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NEUTRAL_REMOVE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MAGIC_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> MAGIC_REMOVE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ENDER_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ENDER_REMOVE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NETHER_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> NETHER_REMOVE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EVIL_EXTRA;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EVIL_REMOVE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.comment(
                "Add mobs to factions or strip them from the built-in/datapack presets.",
                "Use entity IDs (modid:entity). Modded mobs work the same way. Unknown IDs are ignored.",
                "If an ID is in both an extra list and a remove list, extra wins.",
                "remove also clears Factioned assignments from companion mods (for example Solar's Mobs).",
                "If the same ID is listed in more than one extra list, the first faction in display order wins.",
                "",
                "Built-in presets (also shipped under data/ratrep/ratrep/entity_factions/):",
                "Virtue: solarsmobs:arborist, solarsmobs:milliner",
                "Aether: solarsmobs:templar",
                "Nature: solarsmobs:gardener",
                "Neutral: solarsmobs:archer, solarsmobs:bard",
                "Magic: solarsmobs:traveling_wizard",
                "Ender: solarsmobs:end_warrior",
                "Nether: none in datapack (Nether Dragon Knights use Factioned in Solar's Mobs)",
                "Evil: solarsmobs:thief",
                "Not assigned: solarsmobs:femboy (dynamic faction in Solar's Mobs).",
                "Vanilla mobs are not faction members. Extra lists can still add any entity ID."
        ).push("factions");

        VIRTUE_EXTRA = extra(builder, "virtue", "solarsmobs:arborist, milliner");
        VIRTUE_REMOVE = remove(builder, "virtue");
        AETHER_EXTRA = extra(builder, "aether", "solarsmobs:templar");
        AETHER_REMOVE = remove(builder, "aether");
        NATURE_EXTRA = extra(builder, "nature", "solarsmobs:gardener");
        NATURE_REMOVE = remove(builder, "nature");
        NEUTRAL_EXTRA = extra(builder, "neutral", "solarsmobs:archer, bard");
        NEUTRAL_REMOVE = remove(builder, "neutral");
        MAGIC_EXTRA = extra(builder, "magic", "solarsmobs:traveling_wizard");
        MAGIC_REMOVE = remove(builder, "magic");
        ENDER_EXTRA = extra(builder, "ender", "solarsmobs:end_warrior");
        ENDER_REMOVE = remove(builder, "ender");
        NETHER_EXTRA = extra(builder, "nether", "none (Nether Dragon Knights use Factioned)");
        NETHER_REMOVE = remove(builder, "nether");
        EVIL_EXTRA = extra(builder, "evil", "solarsmobs:thief");
        EVIL_REMOVE = remove(builder, "evil");

        builder.pop();
        SPEC = builder.build();
    }

    private RatRepCommonConfig() {}

    public static Map<ResourceLocation, ResourceLocation> extras() {
        Map<ResourceLocation, ResourceLocation> map = new LinkedHashMap<>();
        putAll(map, VIRTUE_EXTRA.get(), Factions.VIRTUE);
        putAll(map, AETHER_EXTRA.get(), Factions.AETHER);
        putAll(map, NATURE_EXTRA.get(), Factions.NATURE);
        putAll(map, NEUTRAL_EXTRA.get(), Factions.NEUTRAL);
        putAll(map, MAGIC_EXTRA.get(), Factions.MAGIC);
        putAll(map, ENDER_EXTRA.get(), Factions.ENDER);
        putAll(map, NETHER_EXTRA.get(), Factions.NETHER);
        putAll(map, EVIL_EXTRA.get(), Factions.EVIL);
        return map;
    }

    public static Set<ResourceLocation> removals() {
        Set<ResourceLocation> set = new HashSet<>();
        addAll(set, VIRTUE_REMOVE.get());
        addAll(set, AETHER_REMOVE.get());
        addAll(set, NATURE_REMOVE.get());
        addAll(set, NEUTRAL_REMOVE.get());
        addAll(set, MAGIC_REMOVE.get());
        addAll(set, ENDER_REMOVE.get());
        addAll(set, NETHER_REMOVE.get());
        addAll(set, EVIL_REMOVE.get());
        return set;
    }

    private static ForgeConfigSpec.ConfigValue<List<? extends String>> extra(ForgeConfigSpec.Builder builder,
                                                                             String faction, String preset) {
        return builder
                .comment("Extra entity IDs added to " + faction + ". Preset: " + preset)
                .defineListAllowEmpty(List.of(faction + "_extra"), () -> new ArrayList<String>(), RatRepCommonConfig::isString);
    }

    private static ForgeConfigSpec.ConfigValue<List<? extends String>> remove(ForgeConfigSpec.Builder builder,
                                                                              String faction) {
        return builder
                .comment("Entity IDs stripped from the " + faction + " preset, datapack assignment, and Factioned code.")
                .defineListAllowEmpty(List.of(faction + "_remove"), () -> new ArrayList<String>(), RatRepCommonConfig::isString);
    }

    private static boolean isString(Object value) {
        return value instanceof String;
    }

    private static void putAll(Map<ResourceLocation, ResourceLocation> map, List<? extends String> raw,
                               ResourceLocation faction) {
        for (String entry : raw) {
            ResourceLocation id = parseId(entry);
            if (id != null) {
                map.putIfAbsent(id, faction);
            }
        }
    }

    private static void addAll(Set<ResourceLocation> set, List<? extends String> raw) {
        for (String entry : raw) {
            ResourceLocation id = parseId(entry);
            if (id != null) {
                set.add(id);
            }
        }
    }

    private static ResourceLocation parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new ResourceLocation(raw.trim());
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}
