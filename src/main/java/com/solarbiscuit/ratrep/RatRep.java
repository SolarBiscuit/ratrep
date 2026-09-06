package com.solarbiscuit.ratrep;

import com.solarbiscuit.ratlib.network.NetworkChannel;
import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import com.solarbiscuit.ratrep.network.ReputationPopupPacket;
import com.solarbiscuit.ratrep.network.SyncFactionsPacket;
import com.solarbiscuit.ratrep.network.SyncReputationPacket;
import com.solarbiscuit.ratrep.network.TogglePopupsPacket;
import com.solarbiscuit.ratrep.network.TradeReputationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkDirection;

@Mod(RatRep.MOD_ID)
public class RatRep {
    public static final String MOD_ID = "ratrep";
    public static final NetworkChannel NETWORK = new NetworkChannel(MOD_ID, "1");

    @SuppressWarnings("removal")
    public RatRep() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, RatRepClientConfig.SPEC);
        registerPackets();
    }

    private static void registerPackets() {
        NETWORK.register(SyncFactionsPacket.class, NetworkDirection.PLAY_TO_CLIENT,
                SyncFactionsPacket::encode, SyncFactionsPacket::decode, SyncFactionsPacket::handle);
        NETWORK.register(SyncReputationPacket.class, NetworkDirection.PLAY_TO_CLIENT,
                SyncReputationPacket::encode, SyncReputationPacket::decode, SyncReputationPacket::handle);
        NETWORK.register(ReputationPopupPacket.class, NetworkDirection.PLAY_TO_CLIENT,
                ReputationPopupPacket::encode, ReputationPopupPacket::decode, ReputationPopupPacket::handle);
        NETWORK.register(TradeReputationPacket.class, NetworkDirection.PLAY_TO_CLIENT,
                TradeReputationPacket::encode, TradeReputationPacket::decode, TradeReputationPacket::handle);
        NETWORK.register(TogglePopupsPacket.class, NetworkDirection.PLAY_TO_CLIENT,
                TogglePopupsPacket::encode, TogglePopupsPacket::decode, TogglePopupsPacket::handle);
    }

    @SuppressWarnings("removal")
    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
