package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.faction.FactionRelations;
import com.solarbiscuit.ratrep.faction.Factions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.Set;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VanillaHostilityEvents {
    private VanillaHostilityEvents() {}

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        LivingEntity attacker = event.getEntity();
        LivingEntity target = event.getNewTarget();
        if (target == null || attacker.level().isClientSide()) {
            return;
        }
        if (target instanceof Player player && shouldPacify(attacker, player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        if ((mob.tickCount + mob.getId()) % 10 != 0) {
            return;
        }
        if (mob.getTarget() instanceof Player player && shouldPacify(mob, player)) {
            mob.setTarget(null);
        }
    }

    private static boolean shouldPacify(LivingEntity mob, Player player) {
        if (!isCoveredVanilla(mob) || mob.getLastHurtByMob() == player) {
            return false;
        }
        return FactionRelations.isMaxAlly(player, Factions.EVIL);
    }

    /**
     * Vanilla zombies (incl. husks, drowned, zombie villagers), creepers, skeletons (incl. strays)
     * and spiders (incl. cave spiders). Zombified piglins and wither skeletons are excluded, as are
     * modded subclasses (they have their own entity types). Identity check, no registry lookup.
     */
    private static final Set<EntityType<?>> COVERED = Set.of(
            EntityType.ZOMBIE, EntityType.HUSK, EntityType.DROWNED, EntityType.ZOMBIE_VILLAGER,
            EntityType.CREEPER,
            EntityType.SKELETON, EntityType.STRAY,
            EntityType.SPIDER, EntityType.CAVE_SPIDER);

    private static boolean isCoveredVanilla(LivingEntity entity) {
        return COVERED.contains(entity.getType());
    }
}
