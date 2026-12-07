package com.solarbiscuit.ratrep.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;

public final class FactionThemeManager extends SimpleJsonResourceReloadListener {
    private static final Gson GSON = new GsonBuilder().setLenient().create();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile Map<ResourceLocation, FactionTheme> themes = Map.of();

    public FactionThemeManager() {
        super(GSON, "ratrep/themes");
    }

    public static FactionTheme get(ResourceLocation id) {
        return id == null ? null : themes.get(id);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, FactionTheme> loaded = new HashMap<>();
        files.forEach((id, element) -> {
            // One bad theme must not fail the whole client resource reload.
            try {
                if (!element.isJsonObject()) {
                    throw new JsonParseException("top level must be a JSON object { ... }");
                }
                loaded.put(id, parse(id, element.getAsJsonObject()));
            } catch (RuntimeException e) {
                LOGGER.error("[RatRep] Skipping theme file {}: {}", id, e.getMessage());
            }
        });
        themes = Map.copyOf(loaded);
        clearDerivedCaches();
    }

    /** Drops everything computed from themes or client config (colors, fallbacks, readable text). */
    public static void clearDerivedCaches() {
        FactionTheme.clearCaches();
        FactionPalette.clearCaches();
        GuiTheme.clearCaches();
        ReputationScreen.invalidateLayouts();
    }

    private static FactionTheme parse(ResourceLocation id, JsonObject json) {
        ResourceLocation icon = readRl(json, "icon", new ResourceLocation(id.getNamespace(),
                "textures/gui/reputation/" + id.getPath() + ".png"));
        ResourceLocation bar = json.has("bar") ? new ResourceLocation(GsonHelper.getAsString(json, "bar")) : null;
        ResourceLocation frame = json.has("frame") ? new ResourceLocation(GsonHelper.getAsString(json, "frame")) : null;
        JsonObject colors = json.has("colors") ? json.getAsJsonObject("colors") : new JsonObject();
        int pale = parseColor(colors, "pale", 0xE0E0E0);
        int deep = parseColor(colors, "deep", 0x757575);
        int negativePale = parseColor(colors, "negative_pale", 0x616161);
        int negativeDeep = parseColor(colors, "negative_deep", 0x212121);
        int border = parseColor(colors, "border", 0xBDBDBD);
        int name = parseColor(colors, "name", deep);
        JsonObject sounds = json.has("sounds") ? json.getAsJsonObject("sounds") : new JsonObject();
        JsonObject markers = json.has("markers") ? json.getAsJsonObject("markers") : new JsonObject();
        return new FactionTheme(icon, bar, frame, pale, deep, negativePale, negativeDeep, border, name,
                optionalSound(sounds, "milestone"),
                optionalSound(sounds, "max"),
                optionalSound(sounds, "min"),
                parseMarker(markers, "250"),
                parseMarker(markers, "500"));
    }

    private static FactionTheme.Marker parseMarker(JsonObject markers, String key) {
        if (!markers.has(key) || !markers.get(key).isJsonObject()) {
            return null;
        }
        JsonObject row = markers.getAsJsonObject(key);
        if (!row.has("overlay")) {
            return null;
        }
        String raw = GsonHelper.getAsString(row, "overlay");
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return new FactionTheme.Marker(
                new ResourceLocation(raw),
                GsonHelper.getAsInt(row, "frames", 8),
                GsonHelper.getAsInt(row, "frame_size", 64),
                GsonHelper.getAsInt(row, "frametime", 2));
    }

    private static ResourceLocation readRl(JsonObject json, String key, ResourceLocation fallback) {
        return json.has(key) ? new ResourceLocation(GsonHelper.getAsString(json, key)) : fallback;
    }

    private static ResourceLocation optionalSound(JsonObject sounds, String key) {
        if (!sounds.has(key)) {
            return null;
        }
        String raw = GsonHelper.getAsString(sounds, key);
        return raw == null || raw.isBlank() ? null : new ResourceLocation(raw);
    }

    private static int parseColor(JsonObject colors, String key, int fallback) {
        if (!colors.has(key)) {
            return fallback;
        }
        String raw = GsonHelper.getAsString(colors, key).trim();
        if (raw.startsWith("#")) {
            raw = raw.substring(1);
        }
        try {
            return Integer.parseInt(raw, 16) & 0xFFFFFF;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
