package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.reputation.PlayerReputation;
import net.minecraft.resources.ResourceLocation;

public record FactionTheme(
        ResourceLocation icon,
        ResourceLocation bar,
        ResourceLocation frame,
        int pale,
        int deep,
        int negativePale,
        int negativeDeep,
        int border,
        int name,
        ResourceLocation milestoneSound,
        ResourceLocation maxSound,
        ResourceLocation minSound,
        Marker marker250,
        Marker marker500
) {
    public record Marker(ResourceLocation overlay, int frames, int frameSize, int frametime) {
        public boolean present() {
            return overlay != null;
        }

        public int frameCount() {
            return Math.max(1, frames);
        }

        public int size() {
            return Math.max(1, frameSize);
        }

        public int tickTime() {
            return Math.max(1, frametime);
        }
    }

    // Render thread only; cleared on theme reload. Avoids a new record + ResourceLocation per frame.
    private static final java.util.Map<ResourceLocation, FactionTheme> FALLBACKS = new java.util.HashMap<>();

    public static FactionTheme fallback(ResourceLocation factionId) {
        return FALLBACKS.computeIfAbsent(factionId, FactionTheme::createFallback);
    }

    static void clearCaches() {
        FALLBACKS.clear();
    }

    private static FactionTheme createFallback(ResourceLocation factionId) {
        String path = factionId == null ? "neutral" : factionId.getPath();
        ResourceLocation icon = new ResourceLocation(factionId == null ? RatRep.MOD_ID : factionId.getNamespace(),
                "textures/gui/reputation/" + path + ".png");
        Colors colors = Colors.of(path);
        return new FactionTheme(icon, null, null, colors.pale, colors.deep, colors.negativePale,
                colors.negativeDeep, colors.border, colors.name, null, null, null, null, null);
    }

    public static FactionTheme of(ResourceLocation factionId) {
        Faction faction = FactionRegistry.get(factionId);
        ResourceLocation themeId = faction == null ? factionId : faction.theme();
        FactionTheme loaded = FactionThemeManager.get(themeId);
        return loaded != null ? loaded : fallback(factionId);
    }

    public Marker markerForCap() {
        return marker500;
    }

    public Marker markerForAlly() {
        return marker250;
    }

    public int fillFor(int reputation) {
        return fillFor(reputation, new FactionPalette.Colors(this.pale, this.deep, this.negativePale,
                this.negativeDeep, this.border));
    }

    public int fillFor(int reputation, FactionPalette.Colors colors) {
        return fillFor(reputation, PlayerReputation.DEFAULT_MIN, PlayerReputation.DEFAULT_MAX, colors);
    }

    /** Shades from pale to deep in 25-point steps, reaching full depth at the faction's min/max. */
    public int fillFor(int reputation, int min, int max, FactionPalette.Colors colors) {
        int bound = Math.max(25, reputation >= 0 ? max : -min);
        int totalSteps = Math.max(1, bound / 25);
        int steps = Math.min(totalSteps, Math.abs(reputation) / 25);
        float t = steps / (float) totalSteps;
        if (reputation >= 0) {
            return lerpColor(colors.pale(), colors.deep(), t);
        }
        return lerpColor(colors.negativePale(), colors.negativeDeep(), t);
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private record Colors(int pale, int deep, int negativePale, int negativeDeep, int border, int name) {
        static Colors of(String path) {
            return switch (path) {
                case "aether" -> new Colors(0xFFF3C4, 0xD4AF37, 0x8A7A40, 0x5C4A12, 0xE8D48A, 0xFFD54F);
                case "nature" -> new Colors(0xC8F0C0, 0x2E7D32, 0x4E6B48, 0x1B3D1C, 0x81C784, 0x66BB6A);
                case "ender" -> new Colors(0xE0C0F8, 0x9C27B0, 0x5E3A78, 0x2A1040, 0xCE93D8, 0xBA68C8);
                case "nether" -> new Colors(0xFFCDD2, 0xC62828, 0x7A2020, 0x3E0A0A, 0xEF9A9A, 0xEF5350);
                case "evil" -> new Colors(0x9E9E9E, 0x212121, 0x424242, 0x000000, 0x616161, 0x8C8C8C);
                case "virtue" -> new Colors(0xFFFDE7, 0xF5F0DC, 0xB0A990, 0x6D6758, 0xFFF8E1, 0xFFF1B8);
                case "magic" -> new Colors(0xBBDEFB, 0x1565C0, 0x3A4A7A, 0x0D1B3A, 0x90CAF9, 0x42A5F5);
                case "neutral" -> new Colors(0xF5F7F8, 0xB0BEC5, 0x90A4AE, 0x546E7A, 0xECEFF1, 0xCFD8DC);
                default -> new Colors(0xE0E0E0, 0x757575, 0x616161, 0x212121, 0xBDBDBD, 0xE0E0E0);
            };
        }
    }
}
