package com.solarbiscuit.ratrep.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.solarbiscuit.ratlib.client.config.SolConfigScreen;
import com.solarbiscuit.ratlib.client.config.SolConfigTabs;
import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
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
    @SuppressWarnings("removal")
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Client setup runs mods in parallel; register on the main thread.
        event.enqueueWork(() -> SolConfigTabs.register(RatRep.MOD_ID, Component.translatable("screen.solconfig.tab.ratrep"), 0, entries -> {
            entries.enumCycle(Component.translatable("options.ratrep.gui_theme"),
                    RatRepClientConfig.GUI_THEME,
                    mode -> Component.translatable("options.ratrep.gui_theme." + mode.name().toLowerCase()),
                    RatRepClientConfig.SPEC);
            entries.enumCycle(Component.translatable("options.ratrep.color_vision"),
                    RatRepClientConfig.COLOR_VISION,
                    vision -> Component.translatable("options.ratrep.color_vision." + vision.name().toLowerCase()),
                    RatRepClientConfig.SPEC);
            entries.toggle(Component.translatable("options.ratrep.popups"),
                    RatRepClientConfig.REPUTATION_POPUPS, RatRepClientConfig.SPEC);
        }));
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (mc, parent) -> SolConfigScreen.open(parent, RatRep.MOD_ID)));
    }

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

    @SubscribeEvent
    public static void onClientConfig(ModConfigEvent event) {
        // GUI theme / color vision changed (file edit or config screen): recompute derived colors.
        // Config events can arrive off the render thread, so hand the work to it.
        if (event.getConfig().getSpec() == RatRepClientConfig.SPEC) {
            Minecraft.getInstance().execute(FactionThemeManager::clearDerivedCaches);
        }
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
            Component line = ClientReputation.tradeLabel();
            if (line != null) {
                event.getGuiGraphics().drawString(Minecraft.getInstance().font, line, 8, 6, 0xFFFFFF, true);
            }
        }

        @SubscribeEvent
        public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
            // Don't carry the last server's standings or pop-ups into the next one.
            ClientReputation.clear();
            ReputationHudOverlay.reset();
        }

        @SubscribeEvent
        public static void onScreenClose(ScreenEvent.Closing event) {
            if (event.getScreen() instanceof MerchantScreen) {
                ClientReputation.clearTradeOverlay();
            }
        }
    }
}
