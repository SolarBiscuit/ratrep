package com.solarbiscuit.ratrep.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The StrictMath lookup table must give the same readable() colors as 1.1.0's Math.pow version. */
class ColorMathTest {
    /** 1.1.0 GuiTheme.readable, verbatim apart from taking the theme as a parameter. */
    private static int legacyReadable(int color, boolean dark) {
        int background = dark ? 0x121219 : 0xC8C0B2;
        int target = dark ? 0xFFFFFF : 0x000000;
        int out = color & 0xFFFFFF;
        for (int i = 0; i < 24 && legacyContrast(out, background) < 3.5; i++) {
            out = legacyMix(out, target, 0.1F);
        }
        return out;
    }

    private static double legacyContrast(int a, int b) {
        double la = legacyLuminance(a);
        double lb = legacyLuminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static double legacyLuminance(int rgb) {
        return 0.2126 * legacyLinear((rgb >> 16) & 0xFF) + 0.7152 * legacyLinear((rgb >> 8) & 0xFF)
                + 0.0722 * legacyLinear(rgb & 0xFF);
    }

    private static double legacyLinear(int channel) {
        double c = channel / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int legacyMix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    @Test
    void readableMatchesLegacy() {
        // Every 3rd color of the 24-bit cube in both GUI themes (about 11 million checks).
        for (int i = 0; i <= 0xFFFFFF; i += 3) {
            int rgb = i;
            assertEquals(legacyReadable(rgb, true), GuiTheme.readable(rgb, true), () -> "dark " + Integer.toHexString(rgb));
            assertEquals(legacyReadable(rgb, false), GuiTheme.readable(rgb, false), () -> "light " + Integer.toHexString(rgb));
        }
    }

    @Test
    void lutMatchesPowPerChannel() {
        for (int c = 0; c < 256; c++) {
            int rgb = (c << 16) | (c << 8) | c;
            assertEquals(legacyLuminance(rgb), GuiTheme.luminance(rgb), 1e-15, "channel " + c);
        }
    }

    @Test
    void scaleAlphaKeepsOpaqueColorsIdentical() {
        // For an opaque base color, fading must equal the old "alpha bits | rgb" exactly.
        for (int a = 0; a < 256; a++) {
            assertEquals((a << 24) | 0x123456, GuiTheme.scaleAlpha(0xFF123456, a));
        }
        assertEquals(0x80000000, GuiTheme.scaleAlpha(0xFF000000, 0x80));
    }

    @Test
    void textAlphaThreshold() {
        assertEquals(false, GuiTheme.visibleText(0x03FFFFFF));
        assertEquals(true, GuiTheme.visibleText(0x04FFFFFF));
    }
}
