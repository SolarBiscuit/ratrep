package com.solarbiscuit.ratrep.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class ReputationBarRenderer {
    private ReputationBarRenderer() {}

    public static void draw(GuiGraphics graphics, FactionTheme theme, int x, int y, int width, int height,
                            int reputation, int min, int max, int alphaBits) {
        draw(graphics, theme, null, x, y, width, height, reputation, min, max, alphaBits);
    }

    public static void draw(GuiGraphics graphics, FactionTheme theme, ResourceLocation factionId,
                            int x, int y, int width, int height,
                            int reputation, int min, int max, int alphaBits) {
        FactionPalette.Colors colors = FactionPalette.colors(factionId, theme);
        if (theme.frame() != null) {
            graphics.blit(theme.frame(), x - 4, y - 4, 0.0F, 0.0F, width + 8, height + 8, width + 8, height + 8);
        } else {
            graphics.fill(x - 2, y - 2, x + width + 2, y + height + 2, colors.border() | alphaBits);
            graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0x22000000 | alphaBits);
            graphics.fill(x, y, x + width, y + height, 0x33000000 | alphaBits);
        }

        float t = (reputation - min) / (float) Math.max(1, max - min);
        int fill = Mth.clamp(Math.round(t * width), 0, width);
        if (theme.bar() != null && fill > 0) {
            graphics.blit(theme.bar(), x, y, 0.0F, 0.0F, fill, height, width, height);
        } else if (fill > 0) {
            graphics.fill(x, y, x + fill, y + height, theme.fillFor(reputation, min, max, colors) | alphaBits);
        }
    }
}
