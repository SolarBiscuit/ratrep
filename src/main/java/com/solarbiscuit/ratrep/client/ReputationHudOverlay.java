package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.reputation.PlayerReputation;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public final class ReputationHudOverlay implements IGuiOverlay {
    private static final long ANIM_MS = 1500L;
    private static final long HOLD_MS = 3000L;
    private static final long TRAIT_EXTRA_MS = 3000L;
    private static final long CAP_HOLD_MS = 6000L;
    private static final long FADE_MS = 500L;
    private static final int ALLY_MARKER = 250;

    private static ResourceLocation factionId;
    private static int fromValue;
    private static int toValue;
    private static int benefitThreshold;
    private static long startMs;

    private ReputationHudOverlay() {}

    public static final ReputationHudOverlay INSTANCE = new ReputationHudOverlay();

    public static void show(ResourceLocation nextFaction, int oldValue, int newValue, int threshold) {
        if (!ClientReputation.popupsEnabled()) {
            return;
        }
        factionId = nextFaction;
        fromValue = oldValue;
        toValue = newValue;
        benefitThreshold = threshold;
        startMs = System.currentTimeMillis();
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        if (factionId == null) {
            return;
        }
        long elapsed = System.currentTimeMillis() - startMs;
        long hold = HOLD_MS + extraHold();
        long total = ANIM_MS + hold + FADE_MS;
        if (elapsed > total) {
            factionId = null;
            return;
        }
        float alpha = 1.0F;
        if (elapsed > ANIM_MS + hold) {
            alpha = 1.0F - (elapsed - ANIM_MS - hold) / (float) FADE_MS;
        }
        float progress = elapsed >= ANIM_MS ? 1.0F : elapsed / (float) ANIM_MS;
        progress = Mth.clamp(progress, 0.0F, 1.0F);
        float current = Mth.lerp(progress, fromValue, toValue);
        boolean landed = elapsed >= ANIM_MS;
        Faction faction = FactionRegistry.get(factionId);
        int cap = faction == null ? PlayerReputation.DEFAULT_MAX : faction.max();
        boolean atCap = Math.abs(toValue) >= cap;

        FactionTheme theme = FactionTheme.of(factionId);
        int barWidth = 180;
        int barHeight = 12;
        int x = (width - barWidth) / 2;
        int y = Math.max(18, height / 8);
        int a = (int) (alpha * 255) << 24;

        if (landed && atCap) {
            drawMarkerOrCap(graphics, theme, theme.markerForCap(), x, y, barWidth, barHeight, elapsed, alpha);
        } else if (landed && crossedMagnitude(ALLY_MARKER)) {
            drawMarkerOrCap(graphics, theme, theme.markerForAlly(), x, y, barWidth, barHeight, elapsed, alpha);
        }

        Font font = gui.getFont();
        Component title = ReputationThresholds.factionName(factionId);
        graphics.drawString(font, title, x + (barWidth - font.width(title)) / 2, y - 14, 0xFFFFFF | a, false);

        graphics.blit(theme.icon(), x - 22, y - 4, 0.0F, 0.0F, 16, 16, 16, 16);
        graphics.blit(theme.icon(), x + barWidth + 6, y - 4, 0.0F, 0.0F, 16, 16, 16, 16);

        ReputationBarRenderer.draw(graphics, theme, x, y, barWidth, barHeight, Math.round(current),
                faction == null ? PlayerReputation.DEFAULT_MIN : faction.min(),
                faction == null ? PlayerReputation.DEFAULT_MAX : faction.max(), a);

        String valueText = String.valueOf(Math.round(current));
        int numberColor = landed ? landedNumberColor(toValue) : 0xFFFFFF;
        float scale = landed ? 1.4F : 1.0F;
        graphics.pose().pushPose();
        float nx = x + barWidth / 2.0F;
        float ny = y + barHeight + 8.0F;
        graphics.pose().translate(nx, ny, 0);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, valueText, -font.width(valueText) / 2, 0, numberColor | a, false);
        graphics.pose().popPose();

        if (benefitThreshold != 0) {
            drawTrait(graphics, font, x, y + barHeight + 26, barWidth, elapsed, alpha, a, faction);
        }
    }

    private static void drawTrait(GuiGraphics graphics, Font font, int x, int y, int barWidth,
                                  long elapsed, float alpha, int a, Faction faction) {
        boolean lost = (benefitThreshold > 0 && toValue < fromValue)
                || (benefitThreshold < 0 && toValue > fromValue);
        Component benefit = ReputationThresholds.benefitLabel(faction, benefitThreshold);
        int textWidth = font.width(benefit);
        int tx = x + (barWidth - textWidth) / 2;
        float traitAlpha = alpha;
        if (!lost) {
            float fadeIn = Mth.clamp((elapsed - ANIM_MS) / 400.0F, 0.0F, 1.0F);
            if (elapsed < ANIM_MS) {
                fadeIn = 0.0F;
            }
            traitAlpha *= fadeIn;
            int slide = Math.round((1.0F - fadeIn) * 8.0F);
            graphics.drawString(font, benefit, tx, y - slide, (lost ? 0xFF5555 : 0xFFFFFF) | ((int) (traitAlpha * 255) << 24), false);
            return;
        }
        graphics.drawString(font, benefit, tx, y, 0xFF5555 | a, false);
        float strike = Mth.clamp((elapsed - ANIM_MS) / 600.0F, 0.0F, 1.0F);
        if (elapsed >= ANIM_MS && strike > 0) {
            int strikeW = Math.round(textWidth * strike);
            graphics.fill(tx, y + 4, tx + strikeW, y + 6, 0xFFFF5555);
        }
    }

    private static void drawMarkerOrCap(GuiGraphics graphics, FactionTheme theme, FactionTheme.Marker marker,
                                        int x, int y, int barWidth, int barHeight, long elapsed, float alpha) {
        float pulse = 0.5F + 0.5F * Mth.sin((elapsed - ANIM_MS) / 180.0F);
        int pad = 6 + Math.round(pulse * 6);
        int vignette = (int) (alpha * 80 * pulse) << 24 | (theme.deep() & 0xFFFFFF);
        graphics.fill(x - pad, y - pad, x + barWidth + pad, y + barHeight + pad, vignette);
        RenderSystem.enableBlend();
        float cx = x + barWidth / 2.0F;
        float cy = y + barHeight / 2.0F;
        if (marker != null && marker.present()) {
            int frames = marker.frameCount();
            int frameSize = marker.size();
            int frametimeMs = marker.tickTime() * 50;
            long sinceLand = Math.max(0L, elapsed - ANIM_MS);
            int frame = (int) ((sinceLand / frametimeMs) % frames);
            float overlayScale = 1.0F + pulse * 0.25F;
            graphics.pose().pushPose();
            graphics.pose().translate(cx, cy, 0);
            graphics.pose().scale(overlayScale, overlayScale, 1.0F);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
            graphics.blit(marker.overlay(), -frameSize / 2, -frameSize / 2, 0.0F, (float) (frame * frameSize),
                    frameSize, frameSize, frameSize, frameSize * frames);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            graphics.pose().popPose();
            return;
        }
        graphics.pose().pushPose();
        float iconScale = 1.2F + pulse * 0.35F;
        graphics.pose().translate(cx, cy, 0);
        graphics.pose().scale(iconScale, iconScale, 1.0F);
        graphics.blit(theme.icon(), -8, -8, 0.0F, 0.0F, 16, 16, 16, 16);
        graphics.pose().popPose();
    }

    private static int landedNumberColor(int value) {
        if (value > 0) {
            return 0x55FF55;
        }
        if (value < 0) {
            return 0xFF5555;
        }
        return 0xFFFFFF;
    }

    private static long extraHold() {
        Faction faction = FactionRegistry.get(factionId);
        int cap = faction == null ? PlayerReputation.DEFAULT_MAX : faction.max();
        if (Math.abs(toValue) >= cap) {
            return CAP_HOLD_MS - HOLD_MS;
        }
        if (benefitThreshold != 0 || crossedMagnitude(ALLY_MARKER)) {
            return TRAIT_EXTRA_MS;
        }
        return 0L;
    }

    private static boolean crossedMagnitude(int mark) {
        return crossedValue(mark) || crossedValue(-mark);
    }

    private static boolean crossedValue(int mark) {
        if (fromValue == toValue) {
            return false;
        }
        if (toValue > fromValue) {
            return fromValue < mark && toValue >= mark;
        }
        return fromValue > mark && toValue <= mark;
    }
}
