package com.solarbiscuit.ratrep.network;

import com.solarbiscuit.ratrep.client.ClientReputationHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ReputationPopupPacket(ResourceLocation faction, int oldValue, int newValue, int benefitThreshold) {
    public static void encode(ReputationPopupPacket packet, FriendlyByteBuf buf) {
        buf.writeResourceLocation(packet.faction);
        buf.writeVarInt(packet.oldValue);
        buf.writeVarInt(packet.newValue);
        buf.writeVarInt(packet.benefitThreshold);
    }

    public static ReputationPopupPacket decode(FriendlyByteBuf buf) {
        return new ReputationPopupPacket(buf.readResourceLocation(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(ReputationPopupPacket packet, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientReputationHandlers.handleReputationPopup(
                        packet.faction(), packet.oldValue(), packet.newValue(), packet.benefitThreshold()));
    }
}
