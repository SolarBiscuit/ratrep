package com.solarbiscuit.ratrep;

import com.solarbiscuit.ratlib.config.SolConfigPaths;
import com.solarbiscuit.ratlib.network.NetworkChannel;
import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import com.solarbiscuit.ratrep.config.RatRepCommonConfig;
import com.solarbiscuit.ratrep.network.ReputationPopupPacket;
import com.solarbiscuit.ratrep.network.SyncFactionsPacket;
import com.solarbiscuit.ratrep.network.SyncReputationPacket;
import com.solarbiscuit.ratrep.network.TogglePopupsPacket;
import com.solarbiscuit.ratrep.network.TradeReputationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.network.NetworkDirection;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

@Mod(RatRep.MOD_ID)
public class RatRep {
    public static final String MOD_ID = "ratrep";
    public static final NetworkChannel NETWORK = new NetworkChannel(MOD_ID, "3");

    @SuppressWarnings("removal")
    public RatRep() {
        SolConfigPaths.migrateFile("ratrep-client.toml", SolConfigPaths.file(MOD_ID, "ratrep-client.toml"));
        SolConfigPaths.migrateFile("ratrep-common.toml", SolConfigPaths.file(MOD_ID, "ratrep-common.toml"));
        migrateFactionConfigKeys();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, RatRepClientConfig.SPEC,
                SolConfigPaths.file(MOD_ID, "ratrep-client.toml"));
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, RatRepCommonConfig.SPEC,
                SolConfigPaths.file(MOD_ID, "ratrep-common.toml"));
        registerPackets();
    }

    private static void migrateFactionConfigKeys() {
        Path path = SolConfigPaths.resolve(SolConfigPaths.file(MOD_ID, "ratrep-common.toml"));
        if (!Files.isRegularFile(path)) {
            return;
        }
        try {
            String text = Files.readString(path, StandardCharsets.UTF_8);
            String updated = text;
            if (!updated.contains("aether_extra")) {
                updated = updated.replace("holy_extra", "aether_extra");
            }
            if (!updated.contains("aether_remove")) {
                updated = updated.replace("holy_remove", "aether_remove");
            }
            if (!updated.contains("nether_extra")) {
                updated = updated.replace("demonic_extra", "nether_extra");
            }
            if (!updated.contains("nether_remove")) {
                updated = updated.replace("demonic_remove", "nether_remove");
            }
            if (!updated.equals(text)) {
                Files.writeString(path, updated, StandardCharsets.UTF_8);
            }
        } catch (IOException ignored) {
        }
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
