package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.faction.FactionRelations;
import com.solarbiscuit.ratrep.faction.Factions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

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

    private static boolean isCoveredVanilla(LivingEntity entity) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
        if (key == null || !"minecraft".equals(key.getNamespace())) {
            return false;
        }
        if (entity instanceof ZombifiedPiglin || entity instanceof WitherSkeleton) {
            return false;
        }
        return entity instanceof Zombie
                || entity instanceof Creeper
                || entity instanceof AbstractSkeleton
                || entity instanceof Spider;
    }
}
