package com.solarbiscuit.ratrep.network;

import com.solarbiscuit.ratrep.client.ClientReputationHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public record SyncReputationPacket(Map<ResourceLocation, Integer> scores) {
    public static SyncReputationPacket of(Map<ResourceLocation, Integer> scores) {
        return new SyncReputationPacket(Map.copyOf(scores));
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
