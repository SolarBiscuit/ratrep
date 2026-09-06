package com.solarbiscuit.ratrep.network;

import com.solarbiscuit.ratrep.client.ClientReputationHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record TradeReputationPacket(ResourceLocation faction, int reputation, int discountPercent) {
    public static void encode(TradeReputationPacket packet, FriendlyByteBuf buf) {
        buf.writeResourceLocation(packet.faction);
        buf.writeVarInt(packet.reputation);
        buf.writeVarInt(packet.discountPercent);
    }

    public static TradeReputationPacket decode(FriendlyByteBuf buf) {
        return new TradeReputationPacket(buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(TradeReputationPacket packet, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientReputationHandlers.handleTradeReputation(
                        packet.faction(), packet.reputation(), packet.discountPercent()));
    }
}
