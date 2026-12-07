package com.solarbiscuit.ratrep.faction;

import com.solarbiscuit.ratlib.entity.EntityRelations;
import com.solarbiscuit.ratrep.reputation.ReputationService;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

import java.util.List;

public final class FactionRelations {
    private FactionRelations() {}

    public static List<ResourceLocation> enemiesOf(ResourceLocation factionId) {
        Faction faction = FactionRegistry.get(factionId);
        return faction == null ? List.of() : faction.enemies();
    }

    public static boolean isMaxAlly(Player player, ResourceLocation factionId) {
        Faction faction = FactionRegistry.get(factionId);
        return faction != null && ReputationThresholds.isMaxAlly(faction, ReputationService.get(player, factionId));
    }

    public static boolean isMortalEnemy(Player player, ResourceLocation factionId) {
        Faction faction = FactionRegistry.get(factionId);
        return faction != null && ReputationThresholds.isMortalEnemy(faction, ReputationService.get(player, factionId));
    }

    public static boolean cannotAttackPlayer(com.solarbiscuit.ratlib.faction.Factioned mob, LivingEntity target) {
        return target instanceof Player player && isMaxAlly(player, mob.getFactionId());
    }

    public static boolean shouldHuntPlayer(com.solarbiscuit.ratlib.faction.Factioned mob, Player player) {
        // Called from mob targeting predicates: one faction lookup and one standing read.
        ResourceLocation factionId = mob.getFactionId();
        Faction faction = FactionRegistry.get(factionId);
        if (faction == null || !faction.huntsPlayer()) {
            return false;
        }
        int standing = ReputationService.get(player, factionId);
        return !ReputationThresholds.isMaxAlly(faction, standing)
                && ReputationThresholds.isMortalEnemy(faction, standing);
    }

    public static boolean mayTargetPlayer(com.solarbiscuit.ratlib.faction.Factioned mob, Player player) {
        return !cannotAttackPlayer(mob, player);
    }

    public static boolean isFoeOf(ResourceLocation factionId, LivingEntity target) {
        ResourceLocation targetId = FactionLookup.idOf(target);
        return targetId != null && enemiesOf(factionId).contains(targetId);
    }

    public static boolean isFaction(LivingEntity target, ResourceLocation... ids) {
        ResourceLocation id = FactionLookup.idOf(target);
        if (id == null) {
            return false;
        }
        for (ResourceLocation candidate : ids) {
            if (id.equals(candidate)) {
                return true;
            }
        }
        return false;
    }

    public static boolean sameOwner(LivingEntity a, LivingEntity b) {
        return EntityRelations.sameOwner(a, b);
    }

    public static boolean isHolding(LivingEntity entity, Item item) {
        return EntityRelations.isHolding(entity, item);
    }
}
