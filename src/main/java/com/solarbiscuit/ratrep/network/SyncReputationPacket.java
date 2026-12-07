package com.solarbiscuit.ratrep.network;

import com.solarbiscuit.ratrep.client.ClientReputationHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public record SyncReputationPacket(Map<ResourceLocation, Integer> scores) {
    /** Copies {@code scores} sorted by faction id, so the encoded bytes don't depend on map order. */
    public static SyncReputationPacket of(Map<ResourceLocation, Integer> scores) {
        List<ResourceLocation> keys = new ArrayList<>(scores.keySet());
        keys.sort(Comparator.comparing(ResourceLocation::toString));
        Map<ResourceLocation, Integer> sorted = new LinkedHashMap<>();
        for (ResourceLocation key : keys) {
            sorted.put(key, scores.get(key));
        }
        return new SyncReputationPacket(Collections.unmodifiableMap(sorted));
    }

    public static void encode(SyncReputationPacket packet, FriendlyByteBuf buf) {
        buf.writeVarInt(packet.scores.size());
        packet.scores.forEach((faction, value) -> {
            buf.writeResourceLocation(faction);
            buf.writeVarInt(value);
        });
    }

    public static SyncReputationPacket decode(FriendlyByteBuf buf) {
        Map<ResourceLocation, Integer> scores = new HashMap<>();
        int size = buf.readVarInt();
        for (int i = 0; i < size; i++) {
            scores.put(buf.readResourceLocation(), buf.readVarInt());
        }
        return new SyncReputationPacket(scores);
    }

    public static void handle(SyncReputationPacket packet, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientReputationHandlers.handleSyncReputation(packet.scores()));
    }
}
