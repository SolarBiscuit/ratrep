package com.solarbiscuit.ratrep.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class RatRepClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue REPUTATION_POPUPS;
    public static final ForgeConfigSpec.EnumValue<GuiMode> GUI_THEME;
    public static final ForgeConfigSpec.EnumValue<ColorVision> COLOR_VISION;

    public enum GuiMode {
        DARK,
        LIGHT
    }

    public enum ColorVision {
        DEFAULT,
        PROTANOPIA,
        DEUTERANOPIA,
        TRITANOPIA
    }

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("client");
        REPUTATION_POPUPS = builder
                .comment("Show the animated reputation bar when standing changes by a milestone.")
                .define("reputationPopups", true);
        GUI_THEME = builder
                .comment("Reputation screen appearance. DARK is the default.")
                .defineEnum("guiTheme", GuiMode.DARK);
        COLOR_VISION = builder
                .comment("Remap faction colors for color-vision deficiency.",
                        "DEFAULT uses each faction's theme colors.",
                        "PROTANOPIA, DEUTERANOPIA, and TRITANOPIA use distinct palettes for bars, HUD, the reputation screen, and Jade.")
                .defineEnum("colorVision", ColorVision.DEFAULT);
        builder.pop();
        SPEC = builder.build();
    }

    private RatRepClientConfig() {}

    public static boolean darkGui() {
        return GUI_THEME.get() != GuiMode.LIGHT;
    }

    public static ColorVision colorVision() {
        return COLOR_VISION.get();
    }
}
