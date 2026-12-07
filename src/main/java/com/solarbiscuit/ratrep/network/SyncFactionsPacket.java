package com.solarbiscuit.ratrep.network;

import com.solarbiscuit.ratrep.client.ClientReputationHandlers;
import com.solarbiscuit.ratrep.data.FactionParser;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionLookup;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public record SyncFactionsPacket(
        Map<ResourceLocation, Faction> factions,
        Map<ResourceLocation, ResourceLocation> entityFactions,
        Map<ResourceLocation, ResourceLocation> tagFactions,
        Set<ResourceLocation> removedEntities
) {
    public static SyncFactionsPacket create() {
        return new SyncFactionsPacket(FactionRegistry.snapshot(), FactionLookup.entitySnapshot(),
                FactionLookup.tagSnapshot(), FactionLookup.blockedSnapshot());
    }

    public static void encode(SyncFactionsPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.factions.size());
        packet.factions.values().forEach(faction -> FactionParser.encode(buf, faction));
        buf.writeVarInt(packet.entityFactions.size());
        packet.entityFactions.forEach((entity, faction) -> {
            buf.writeResourceLocation(entity);
            buf.writeResourceLocation(faction);
        });
        buf.writeVarInt(packet.tagFactions.size());
        packet.tagFactions.forEach((tag, faction) -> {
            buf.writeResourceLocation(tag);
            buf.writeResourceLocation(faction);
        });
        buf.writeCollection(packet.removedEntities, FriendlyByteBuf::writeResourceLocation);
    }

    public static SyncFactionsPacket decode(FriendlyByteBuf buf) {
        int factionCount = buf.readVarInt();
        Map<ResourceLocation, Faction> factions = new LinkedHashMap<>();
        for (int i = 0; i < factionCount; i++) {
            Faction faction = FactionParser.decode(buf);
            factions.put(faction.id(), faction);
        }
        int entityCount = buf.readVarInt();
        // Ordered collections: tag order is the match order and must survive the round trip.
        Map<ResourceLocation, ResourceLocation> entities = new LinkedHashMap<>();
        for (int i = 0; i < entityCount; i++) {
            entities.put(buf.readResourceLocation(), buf.readResourceLocation());
        }
        int tagCount = buf.readVarInt();
        Map<ResourceLocation, ResourceLocation> tags = new LinkedHashMap<>();
        for (int i = 0; i < tagCount; i++) {
            tags.put(buf.readResourceLocation(), buf.readResourceLocation());
        }
        Set<ResourceLocation> removed = buf.readCollection(LinkedHashSet::new, FriendlyByteBuf::readResourceLocation);
        return new SyncFactionsPacket(factions, entities, tags, removed);
    }

    public static void handle(SyncFactionsPacket packet, Supplier<NetworkEvent.Context> ctx) {
        // Singleplayer / LAN host: the integrated server in this JVM already owns these tables.
        // Applying here would rewrite the server's state from the render thread.
        if (ctx.get().getNetworkManager().isMemoryConnection()) {
            return;
        }
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientReputationHandlers.handleSyncFactions(packet));
    }

    public static void apply(SyncFactionsPacket packet) {
        FactionRegistry.replace(packet.factions);
        Map<TagKey<EntityType<?>>, ResourceLocation> tags = new LinkedHashMap<>();
        packet.tagFactions.forEach((id, faction) -> tags.put(TagKey.create(Registries.ENTITY_TYPE, id), faction));
        FactionLookup.replace(packet.entityFactions, tags, packet.removedEntities);
    }
}
