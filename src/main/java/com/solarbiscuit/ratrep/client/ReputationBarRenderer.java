package com.solarbiscuit.ratrep.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class ReputationBarRenderer {
    /** Bar track. Opaque black at full opacity (the 1.1.0 look); fades with the bar. */
    private static final int TRACK = 0xFF000000;

    private ReputationBarRenderer() {}

    public static void draw(GuiGraphics graphics, FactionTheme theme, int x, int y, int width, int height,
                            int reputation, int min, int max, int alphaBits) {
        draw(graphics, theme, null, x, y, width, height, reputation, min, max, alphaBits);
    }

    /**
     * Draws the bar. {@code alphaBits} carries the opacity in its top byte (0xFF000000 = opaque) and
     * is applied once to everything, fills and textures alike. Callers should not also set a
     * shader-color alpha around this call.
     */
    public static void draw(GuiGraphics graphics, FactionTheme theme, ResourceLocation factionId,
                            int x, int y, int width, int height,
                            int reputation, int min, int max, int alphaBits) {
        int alpha = alphaBits >>> 24;
        FactionPalette.Colors colors = FactionPalette.colors(factionId, theme);
        if (theme.frame() != null) {
            blit(graphics, theme.frame(), x - 4, y - 4, width + 8, height + 8, width + 8, height + 8, alpha);
        } else {
            graphics.fill(x - 2, y - 2, x + width + 2, y + height + 2, GuiTheme.scaleAlpha(0xFF000000 | colors.border(), alpha));
            graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, GuiTheme.scaleAlpha(TRACK, alpha));
            graphics.fill(x, y, x + width, y + height, GuiTheme.scaleAlpha(TRACK, alpha));
        }

        float t = (reputation - min) / (float) Math.max(1, max - min);
        int fill = Mth.clamp(Math.round(t * width), 0, width);
        if (theme.bar() != null && fill > 0) {
            blit(graphics, theme.bar(), x, y, fill, height, width, height, alpha);
        } else if (fill > 0) {
            graphics.fill(x, y, x + fill, y + height,
                    GuiTheme.scaleAlpha(0xFF000000 | theme.fillFor(reputation, min, max, colors), alpha));
        }
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h,
                             int texW, int texH, int alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha / 255.0F);
        graphics.blit(texture, x, y, 0.0F, 0.0F, w, h, texW, texH);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }
}
