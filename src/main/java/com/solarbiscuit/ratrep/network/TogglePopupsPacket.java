package com.solarbiscuit.ratrep.network;

import com.solarbiscuit.ratrep.client.ClientReputationHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record TogglePopupsPacket(byte mode) {
    public static final byte TOGGLE = 0;
    public static final byte ON = 1;
    public static final byte OFF = 2;

    public static void encode(TogglePopupsPacket packet, FriendlyByteBuf buf) {
        buf.writeByte(packet.mode);
    }

    public static TogglePopupsPacket decode(FriendlyByteBuf buf) {
        return new TogglePopupsPacket(buf.readByte());
    }

    public static void handle(TogglePopupsPacket packet, Supplier<NetworkEvent.Context> ctx) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientReputationHandlers.handleTogglePopups(packet.mode()));
    }
}
