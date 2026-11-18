package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import com.solarbiscuit.ratrep.network.SyncFactionsPacket;
import com.solarbiscuit.ratrep.network.TogglePopupsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

public final class ClientReputationHandlers {
    private ClientReputationHandlers() {}

    public static void handleSyncFactions(SyncFactionsPacket packet) {
        SyncFactionsPacket.apply(packet);
    }

    public static void handleSyncReputation(Map<ResourceLocation, Integer> scores) {
        ClientReputation.replace(scores);
    }

    public static void handleReputationPopup(ResourceLocation faction, int oldValue, int newValue, int benefitThreshold) {
        ReputationHudOverlay.show(faction, oldValue, newValue, benefitThreshold);
        ReputationSounds.play(faction, oldValue, newValue);
    }

    public static void handleTradeReputation(ResourceLocation faction, int reputation, float discountPercent) {
        ClientReputation.setTradeOverlay(faction, reputation, discountPercent);
    }

    public static void handleTogglePopups(byte mode) {
        boolean enabled = RatRepClientConfig.REPUTATION_POPUPS.get();
        boolean next = switch (mode) {
            case TogglePopupsPacket.ON -> true;
            case TogglePopupsPacket.OFF -> false;
            default -> !enabled;
        };
        RatRepClientConfig.REPUTATION_POPUPS.set(next);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.translatable(
                    next ? "command.ratrep.popups.on" : "command.ratrep.popups.off"), true);
        }
    }
}
