package com.solarbiscuit.ratrep.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionLookup;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.network.SyncFactionsPacket;
import com.solarbiscuit.ratrep.reputation.KillProfiles;
import com.solarbiscuit.ratrep.reputation.ReputationService;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ReputationData {
    private static final Gson GSON = new GsonBuilder().setLenient().create();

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
        for (ServerPlayer player : event.getPlayerList().getPlayers()) {
            RatRep.NETWORK.sendTo(player, packet);
        }
    }

    public static final class FactionLoader extends SimpleJsonResourceReloadListener {
        public FactionLoader() {
            super(GSON, "ratrep/factions");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, Faction> loaded = new LinkedHashMap<>();
            files.forEach((fileId, element) -> {
                JsonObject json = element.getAsJsonObject();
                ResourceLocation id = json.has("id")
                        ? new ResourceLocation(GsonHelper.getAsString(json, "id"))
                        : fileId;
                loaded.put(id, FactionParser.fromJson(id, json));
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
            Map<ResourceLocation, ResourceLocation> entities = new HashMap<>();
            Map<TagKey<EntityType<?>>, ResourceLocation> tags = new HashMap<>();
            files.forEach((fileId, element) -> {
                JsonObject json = element.getAsJsonObject();
                ResourceLocation faction = new ResourceLocation(GsonHelper.getAsString(json, "faction"));
                if (json.has("entity")) {
                    entities.put(new ResourceLocation(GsonHelper.getAsString(json, "entity")), faction);
                }
                if (json.has("tag")) {
                    tags.put(TagKey.create(Registries.ENTITY_TYPE,
                            new ResourceLocation(GsonHelper.getAsString(json, "tag"))), faction);
                }
            });
            FactionLookup.replace(entities, tags);
        }
    }

    public static final class KillProfileLoader extends SimpleJsonResourceReloadListener {
        public KillProfileLoader() {
            super(GSON, "ratrep/kill_profiles");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            Map<ResourceLocation, List<Faction.KillAdjustment>> profiles = new HashMap<>();
            files.forEach((fileId, element) -> {
                JsonObject json = element.getAsJsonObject();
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
                profiles.put(entity, List.copyOf(adjustments));
            });
            KillProfiles.replace(profiles);
        }
    }
}
