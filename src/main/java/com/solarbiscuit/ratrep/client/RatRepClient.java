package com.solarbiscuit.ratrep.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RatRepClient {
    public static final KeyMapping OPEN_REPUTATION = new KeyMapping(
            "key.ratrep.open_reputation",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.ratrep");

    private RatRepClient() {}

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("reputation_popup", ReputationHudOverlay.INSTANCE);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_REPUTATION);
    }

    @SubscribeEvent
    public static void registerReloaders(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new FactionThemeManager());
    }

    @Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
    public static final class ForgeClient {
        private ForgeClient() {}

        @SubscribeEvent
        public static void onKey(InputEvent.Key event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null) {
                return;
            }
            while (OPEN_REPUTATION.consumeClick()) {
                mc.setScreen(new ReputationScreen());
            }
        }

        @SubscribeEvent
        public static void onScreenRender(ScreenEvent.Render.Post event) {
            if (!(event.getScreen() instanceof MerchantScreen) || !ClientReputation.hasTradeOverlay()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            Component line = Component.translatable("ratrep.reputation.trade_label",
                    ReputationThresholds.factionName(ClientReputation.tradeFaction()),
                    ClientReputation.tradeReputation(),
                    ClientReputation.tradeDiscount());
            event.getGuiGraphics().drawString(mc.font, line, 8, 6, 0xFFFFFF, true);
        }

        @SubscribeEvent
        public static void onScreenClose(ScreenEvent.Closing event) {
            if (event.getScreen() instanceof MerchantScreen) {
                ClientReputation.clearTradeOverlay();
            }
        }
    }
}
