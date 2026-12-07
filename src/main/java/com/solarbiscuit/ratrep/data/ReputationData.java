package com.solarbiscuit.ratrep.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.config.RatRepCommonConfig;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionLookup;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.network.SyncFactionsPacket;
import com.solarbiscuit.ratrep.reputation.KillProfiles;
import com.solarbiscuit.ratrep.reputation.ReputationService;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.BiConsumer;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ReputationData {
    private static final Gson GSON = new GsonBuilder().setLenient().create();
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Files are read in this order, so "first file wins" is stable across launches and machines. */
    private static final Comparator<ResourceLocation> FILE_ORDER = Comparator.comparing(ResourceLocation::toString);

    private ReputationData() {}

    @SubscribeEvent
    public static void addListeners(AddReloadListenerEvent event) {
        event.addListener(new FactionLoader());
        event.addListener(new EntityFactionLoader());
        event.addListener(new KillProfileLoader());
    }

    @SubscribeEvent
    public static void sync(OnDatapackSyncEvent event) {
        ReputationService.ensureBenefitTypes();
        SyncFactionsPacket packet = SyncFactionsPacket.create();
        if (event.getPlayer() != null) {
            RatRep.NETWORK.sendTo(event.getPlayer(), packet);
            return;
        }
        broadcast(packet);
    }

    /** Tag membership changed (both sides), so cached entity → faction results are stale. */
    @SubscribeEvent
    public static void tagsUpdated(TagsUpdatedEvent event) {
        FactionLookup.invalidateCache();
    }

    /** Encodes once and sends the same payload to every player. */
    private static void broadcast(SyncFactionsPacket packet) {
        RatRep.NETWORK.raw().send(PacketDistributor.ALL.noArg(), packet);
    }

    public static final class FactionLoader extends SimpleJsonResourceReloadListener {
        public FactionLoader() {
            super(GSON, "ratrep/factions");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, Faction> loaded = new LinkedHashMap<>();
            eachFile("faction", files, (fileId, json) -> {
                ResourceLocation id = json.has("id")
                        ? new ResourceLocation(GsonHelper.getAsString(json, "id"))
                        : fileId;
                Faction faction = FactionParser.fromJson(id, json);
                if (loaded.putIfAbsent(id, faction) != null) {
                    LOGGER.warn("[RatRep] Faction {} is defined again in {}; keeping the first definition", id, fileId);
                }
            });
            FactionRegistry.replace(loaded);
        }
    }

    public static final class EntityFactionLoader extends SimpleJsonResourceReloadListener {
        public EntityFactionLoader() {
            super(GSON, "ratrep/entity_factions");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            // Ordered: tag rules are matched in this order (first match wins).
            Map<ResourceLocation, ResourceLocation> entities = new LinkedHashMap<>();
            Map<TagKey<EntityType<?>>, ResourceLocation> tags = new LinkedHashMap<>();
            eachFile("entity faction", files, (fileId, json) -> {
                ResourceLocation faction = new ResourceLocation(GsonHelper.getAsString(json, "faction"));
                // Collect per file so a bad file adds nothing.
                Map<ResourceLocation, ResourceLocation> fileEntities = new LinkedHashMap<>();
                Map<TagKey<EntityType<?>>, ResourceLocation> fileTags = new LinkedHashMap<>();
                for (String raw : strings(json, "entity", "entities")) {
                    putEntity(fileEntities, raw, faction, fileId);
                }
                for (String raw : strings(json, "tag", "tags")) {
                    putTag(fileTags, raw, faction, fileId);
                }
                fileEntities.forEach((entity, value) -> mergeFirst(entities, entity, value, "entity", fileId));
                fileTags.forEach((tag, value) -> mergeFirst(tags, tag, value, "tag", fileId));
            });
            FactionLookup.replaceDatapack(entities, tags);
        }
    }

    public static final class KillProfileLoader extends SimpleJsonResourceReloadListener {
        public KillProfileLoader() {
            super(GSON, "ratrep/kill_profiles");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, List<Faction.KillAdjustment>> profiles = new LinkedHashMap<>();
            eachFile("kill profile", files, (fileId, json) -> {
                ResourceLocation entity = json.has("entity")
                        ? new ResourceLocation(GsonHelper.getAsString(json, "entity"))
                        : fileId;
                List<Faction.KillAdjustment> adjustments = new ArrayList<>();
                if (json.has("adjustments")) {
                    json.getAsJsonArray("adjustments").forEach(rowEl -> {
                        JsonObject row = rowEl.getAsJsonObject();
                        adjustments.add(new Faction.KillAdjustment(
                                new ResourceLocation(GsonHelper.getAsString(row, "faction")),
                                GsonHelper.getAsInt(row, "delta")));
                    });
                }
                if (profiles.putIfAbsent(entity, List.copyOf(adjustments)) != null) {
                    LOGGER.warn("[RatRep] Kill profile for {} is defined again in {}; keeping the first one", entity, fileId);
                }
            });
            KillProfiles.replace(profiles);
        }
    }

    /**
     * Runs {@code reader} on each file in id order, logging and skipping any file that fails
     * instead of letting one bad file abort the whole datapack reload.
     */
    private static void eachFile(String kind, Map<ResourceLocation, JsonElement> files,
                                 BiConsumer<ResourceLocation, JsonObject> reader) {
        Map<ResourceLocation, JsonElement> ordered = new TreeMap<>(FILE_ORDER);
        ordered.putAll(files);
        ordered.forEach((fileId, element) -> {
            try {
                if (!element.isJsonObject()) {
                    throw new JsonParseException("top level must be a JSON object { ... }");
                }
                reader.accept(fileId, element.getAsJsonObject());
            } catch (RuntimeException e) {
                LOGGER.error("[RatRep] Skipping {} file {}: {}", kind, fileId, e.getMessage());
            }
        });
    }

    /** First file (in id order) to map a key keeps it; a conflicting later mapping is logged. */
    private static <K> void mergeFirst(Map<K, ResourceLocation> into, K key, ResourceLocation faction,
                                       String kind, ResourceLocation fileId) {
        ResourceLocation existing = into.putIfAbsent(key, faction);
        if (existing != null && !Objects.equals(existing, faction)) {
            Object shown = key instanceof TagKey<?> tag ? tag.location() : key;
            LOGGER.warn("[RatRep] {} {} is mapped to {} and again to {} in {}; keeping {}",
                    kind, shown, existing, faction, fileId, existing);
        }
    }

    /** Reads {@code single} (a string) plus {@code plural} (an array, or a lone string). */
    private static List<String> strings(JsonObject json, String single, String plural) {
        List<String> out = new ArrayList<>();
        if (json.has(single)) {
            out.add(GsonHelper.getAsString(json, single));
        }
        if (json.has(plural)) {
            JsonElement value = json.get(plural);
            if (value.isJsonArray()) {
                value.getAsJsonArray().forEach(row -> out.add(row.getAsString()));
            } else {
                out.add(GsonHelper.getAsString(json, plural));
            }
        }
        return out;
    }

    private static void putEntity(Map<ResourceLocation, ResourceLocation> entities, String raw,
                                  ResourceLocation faction, ResourceLocation fileId) {
        ResourceLocation id = parseId(raw);
        if (id == null) {
            LOGGER.warn("[RatRep] Ignoring invalid entity id '{}' in {}", raw, fileId);
            return;
        }
        entities.put(id, faction);
    }

    private static void putTag(Map<TagKey<EntityType<?>>, ResourceLocation> tags, String raw,
                               ResourceLocation faction, ResourceLocation fileId) {
        // Tags are commonly written "#ns:path" elsewhere in datapacks; accept that form.
        String trimmed = raw == null ? null : raw.trim();
        ResourceLocation id = parseId(trimmed != null && trimmed.startsWith("#") ? trimmed.substring(1) : trimmed);
        if (id == null) {
            LOGGER.warn("[RatRep] Ignoring invalid tag id '{}' in {}", raw, fileId);
            return;
        }
        tags.put(TagKey.create(Registries.ENTITY_TYPE, id), faction);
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

    @Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ConfigReload {
        private ConfigReload() {}

        @SubscribeEvent
        public static void onConfig(ModConfigEvent event) {
            if (event.getConfig().getType() != ModConfig.Type.COMMON
                    || event.getConfig().getSpec() != RatRepCommonConfig.SPEC) {
                return;
            }
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return;
            }
            // Config reloads arrive on Forge's file-watcher thread; touch the tables and the
            // network only from the server thread.
            server.execute(() -> {
                FactionLookup.rebuild();
                broadcast(SyncFactionsPacket.create());
            });
        }
    }
}
