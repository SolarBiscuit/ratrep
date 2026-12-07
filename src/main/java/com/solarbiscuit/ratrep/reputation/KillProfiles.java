package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.Faction.KillAdjustment;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.List;
import java.util.Map;

public final class KillProfiles {
    private static volatile Map<ResourceLocation, List<KillAdjustment>> byEntity = Map.of();

    private KillProfiles() {}

    public static void replace(Map<ResourceLocation, List<KillAdjustment>> next) {
        byEntity = Map.copyOf(next);
    }

    public static boolean apply(Player killer, LivingEntity victim) {
        List<KillAdjustment> adjustments = byEntity.get(EntityType.getKey(victim.getType()));
        if (adjustments == null || adjustments.isEmpty()) {
            return false;
        }
        for (KillAdjustment adjustment : adjustments) {
            ReputationService.adjust(killer, adjustment.faction(), adjustment.delta());
        }
        return true;
    }

    public static Map<ResourceLocation, List<KillAdjustment>> snapshot() {
        return byEntity;
    }
}
