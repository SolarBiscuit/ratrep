package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import net.minecraft.client.gui.GuiGraphics;

public final class GuiTheme {
    private GuiTheme() {}

    public static boolean dark() {
        return RatRepClientConfig.darkGui();
    }

    public static int text() {
        return dark() ? 0xFFFFFF : 0x202018;
    }

    public static int muted() {
        return dark() ? 0xAAAAAA : 0x5A5648;
    }

    public static int rowPanel() {
        return dark() ? 0xCC101018 : 0xCCE8E0D0;
    }

    public static int dropdownFill() {
        return dark() ? 0x990A0A10 : 0x99F7F1E4;
    }

    public static int positiveHeader() {
        return dark() ? 0x8BC34A : 0x2E7D32;
    }

    public static int negativeHeader() {
        return dark() ? 0xEF9A9A : 0xC62828;
    }

    public static int scrollTrack() {
        return dark() ? 0x66000000 : 0x33000000;
    }

    public static int scrollThumb() {
        return dark() ? 0xFFB0B0B8 : 0xFF5A5648;
    }

    /** Nudges a text color toward white (dark GUI) or black (light GUI) until it reads on the row panel. */
    public static int readable(int color) {
        // Row panels are translucent over a dimmed world, so use the blended shade, not the raw fill.
        int background = dark() ? 0x121219 : 0xC8C0B2;
        int target = dark() ? 0xFFFFFF : 0x000000;
        int out = color & 0xFFFFFF;
        for (int i = 0; i < 24 && contrast(out, background) < 3.5; i++) {
            out = mix(out, target, 0.1F);
        }
        return out;
    }

    private static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double luminance(int rgb) {
        return 0.2126 * linear((rgb >> 16) & 0xFF) + 0.7152 * linear((rgb >> 8) & 0xFF) + 0.0722 * linear(rgb & 0xFF);
    }

    private static double linear(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    public static void fillRounded(GuiGraphics graphics, int x0, int y0, int x1, int y1, int radius, int color) {
        int r = Math.max(0, Math.min(radius, Math.min((x1 - x0) / 2, (y1 - y0) / 2)));
        if (r <= 0 || x1 <= x0 || y1 <= y0) {
            graphics.fill(x0, y0, x1, y1, color);
            return;
        }
        graphics.fill(x0 + r, y0, x1 - r, y1, color);
        graphics.fill(x0, y0 + r, x0 + r, y1 - r, color);
        graphics.fill(x1 - r, y0 + r, x1, y1 - r, color);
        fillCircle(graphics, x0 + r, y0 + r, r, color);
        fillCircle(graphics, x1 - r - 1, y0 + r, r, color);
        fillCircle(graphics, x0 + r, y1 - r - 1, r, color);
        fillCircle(graphics, x1 - r - 1, y1 - r - 1, r, color);
    }

    public static void fillCircle(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int y = -radius; y <= radius; y++) {
            int span = (int) Math.round(Math.sqrt((double) radius * radius - (double) y * y));
            graphics.fill(cx - span, cy + y, cx + span + 1, cy + y + 1, color);
        }
    }
}
