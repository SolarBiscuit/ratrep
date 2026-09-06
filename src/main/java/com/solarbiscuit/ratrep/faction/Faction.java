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
        ResourceLocation theme
) {
    public boolean is(ResourceLocation other) {
        return this.id.equals(other);
    }

    public record KillAdjustment(ResourceLocation faction, int delta) {}

    public record TradeDiscount(int min, int percent) {}

    public record Benefit(int threshold, String type, Component label) {}
}
