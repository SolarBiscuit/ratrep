package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

public final class FactionPalette {
    public record Colors(int pale, int deep, int negativePale, int negativeDeep, int border) {}

    // Render-thread caches; the results are pure functions of their keys. Cleared on theme reload.
    private static final Map<FactionTheme, Colors> FROM_THEME = new IdentityHashMap<>();
    private static final Map<RatRepClientConfig.ColorVision, Map<String, Optional<Colors>>> NAMED =
            new EnumMap<>(RatRepClientConfig.ColorVision.class);

    private FactionPalette() {}

    public static Colors colors(ResourceLocation factionId, FactionTheme theme) {
        if (theme == null) {
            theme = FactionTheme.fallback(factionId);
        }
        RatRepClientConfig.ColorVision vision = RatRepClientConfig.colorVision();
        if (vision == RatRepClientConfig.ColorVision.DEFAULT || factionId == null) {
            return fromTheme(theme);
        }
        Colors named = namedCached(factionId.getPath(), vision);
        return named != null ? named : fromTheme(theme);
    }

    static void clearCaches() {
        FROM_THEME.clear();
        NAMED.clear();
    }

    private static Colors namedCached(String path, RatRepClientConfig.ColorVision vision) {
        return NAMED.computeIfAbsent(vision, v -> new HashMap<>())
                .computeIfAbsent(path, p -> Optional.ofNullable(named(p, vision)))
                .orElse(null);
    }

    public static int deep(ResourceLocation factionId, FactionTheme theme) {
        return colors(factionId, theme).deep();
    }

    /** Faction-name text color, adjusted to read on the current GUI theme. */
    public static int nameColor(ResourceLocation factionId, FactionTheme theme) {
        if (theme == null) {
            theme = FactionTheme.fallback(factionId);
        }
        int base = theme.name();
        RatRepClientConfig.ColorVision vision = RatRepClientConfig.colorVision();
        if (vision != RatRepClientConfig.ColorVision.DEFAULT && factionId != null) {
            Colors named = namedCached(factionId.getPath(), vision);
            if (named != null) {
                base = named.deep();
            }
        }
        return GuiTheme.readable(base);
    }

    private static Colors fromTheme(FactionTheme theme) {
        return FROM_THEME.computeIfAbsent(theme, t ->
                new Colors(t.pale(), t.deep(), t.negativePale(), t.negativeDeep(), t.border()));
    }

    private static Colors named(String path, RatRepClientConfig.ColorVision vision) {
        return switch (vision) {
            case DEFAULT -> null;
            case PROTANOPIA -> switch (path) {
                case "virtue" -> ramp(0xE8D9A8, 0x8A7A58, 0xF3E6C0);
                case "aether" -> ramp(0xFFD54F, 0x8A6A10, 0xFFE082);
                case "nature" -> ramp(0x0288D1, 0x015079, 0x4FC3F7);
                case "neutral" -> ramp(0xCFD8DC, 0x607D8B, 0xECEFF1);
                case "magic" -> ramp(0x81D4FA, 0x0277BD, 0xB3E5FC);
                case "ender" -> ramp(0x7E57C2, 0x311B92, 0xB39DDB);
                case "nether" -> ramp(0xEF6C00, 0xBF360C, 0xFFB74D);
                case "evil" -> ramp(0x424242, 0x000000, 0x757575);
                default -> null;
            };
            case DEUTERANOPIA -> switch (path) {
                case "virtue" -> ramp(0xFFF8E1, 0x8D6E63, 0xFFFDE7);
                case "aether" -> ramp(0xF9A825, 0xE65100, 0xFFD54F);
                case "nature" -> ramp(0x0277BD, 0x01579B, 0x4FC3F7);
                case "neutral" -> ramp(0xCFD8DC, 0x607D8B, 0xECEFF1);
                case "magic" -> ramp(0x4FC3F7, 0x0277BD, 0xB3E5FC);
                case "ender" -> ramp(0x8E24AA, 0x4A148C, 0xCE93D8);
                case "nether" -> ramp(0xF57C00, 0xE65100, 0xFFB74D);
                case "evil" -> ramp(0x424242, 0x000000, 0x757575);
                default -> null;
            };
            case TRITANOPIA -> switch (path) {
                case "virtue" -> ramp(0xE0E0E0, 0x757575, 0xF5F5F5);
                case "aether" -> ramp(0xFB8C00, 0xE65100, 0xFFB74D);
                case "nature" -> ramp(0x43A047, 0x1B5E20, 0x81C784);
                case "neutral" -> ramp(0xB0BEC5, 0x546E7A, 0xECEFF1);
                case "magic" -> ramp(0xE91E63, 0x880E4F, 0xF48FB1);
                case "ender" -> ramp(0xAD1457, 0x4A148C, 0xF8BBD0);
                case "nether" -> ramp(0xC62828, 0x7F0000, 0xEF9A9A);
                case "evil" -> ramp(0x212121, 0x000000, 0x616161);
                default -> null;
            };
        };
    }

    private static Colors ramp(int deep, int negativeDeep, int border) {
        return new Colors(lighten(deep, 0.55F), deep, lighten(negativeDeep, 0.40F), negativeDeep, border);
    }

    private static int lighten(int color, float amount) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        r = Math.round(r + (255 - r) * amount);
        g = Math.round(g + (255 - g) * amount);
        b = Math.round(b + (255 - b) * amount);
        return (r << 16) | (g << 8) | b;
    }
}
