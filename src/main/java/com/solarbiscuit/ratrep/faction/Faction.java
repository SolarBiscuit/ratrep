package com.solarbiscuit.ratrep.faction;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public record Faction(
        ResourceLocation id,
        Component displayName,
        boolean enabled,
        int min,
        int max,
        List<ResourceLocation> enemies,
        boolean huntsPlayer,
        List<KillAdjustment> onKilled,
        int killEnemyBonus,
        Integer refuseAt,
        List<TradeDiscount> discounts,
        List<Benefit> benefits,
        ResourceLocation theme,
        LinearDiscount linearDiscount
) {
    /** Pre-1.1 constructor (no linear discount). Kept so older addon jars do not NoSuchMethodError. */
    public Faction(ResourceLocation id, Component displayName, boolean enabled, int min, int max,
                   List<ResourceLocation> enemies, boolean huntsPlayer, List<KillAdjustment> onKilled,
                   int killEnemyBonus, Integer refuseAt, List<TradeDiscount> discounts, List<Benefit> benefits,
                   ResourceLocation theme) {
        this(id, displayName, enabled, min, max, enemies, huntsPlayer, onKilled, killEnemyBonus, refuseAt,
                discounts, benefits, theme, null);
    }

    public boolean is(ResourceLocation other) {
        return this.id.equals(other);
    }

    public record KillAdjustment(ResourceLocation faction, int delta) {}

    public record TradeDiscount(int min, int percent) {}

    /**
     * Discount that grows by one notch every {@code step} reputation, reaching {@code maxPercent} at the
     * faction's max. With max 1000, step 25 and 50%: +1.25% per 25 reputation, 25% at 500.
     */
    public record LinearDiscount(double maxPercent, int step) {
        public double percentAt(int reputation, int factionMax) {
            if (reputation <= 0 || factionMax <= 0 || this.maxPercent <= 0) {
                return 0.0;
            }
            if (reputation >= factionMax) {
                return this.maxPercent;
            }
            int notch = Math.max(1, this.step);
            int reached = (Math.min(reputation, factionMax) / notch) * notch;
            return this.maxPercent * reached / factionMax;
        }
    }

    public record Benefit(int threshold, String type, Component label) {}
}
