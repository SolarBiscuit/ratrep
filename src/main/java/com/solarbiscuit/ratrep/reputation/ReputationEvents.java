package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.event.ReputationKillEvent;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionLookup;
import com.solarbiscuit.ratlib.faction.Factioned;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.TradeWithVillagerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ReputationEvents {
    public static final ResourceLocation CAPABILITY_ID = RatRep.id("reputation");
    public static final ResourceLocation LEGACY_CAPABILITY_ID = new ResourceLocation("ratlib", "reputation");

    private ReputationEvents() {}

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (!(event.getObject() instanceof Player)) {
            return;
        }
        PlayerReputationProvider provider = new PlayerReputationProvider();
        // The legacy id only migrates old saves; it shares the same data and writes nothing.
        PlayerReputationProvider legacy = new PlayerReputationProvider(provider.reputation(), true);
        event.addCapability(CAPABILITY_ID, provider);
        event.addCapability(LEGACY_CAPABILITY_ID, legacy);
        // Invalidate the LazyOptionals when the player's caps are invalidated (removal, clone).
        event.addListener(provider::invalidate);
        event.addListener(legacy::invalidate);
    }

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ReputationService.flushDirty(event.getServer());
        }
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        ReputationService.clearDirty();
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        event.getOriginal().getCapability(ModCapabilities.REPUTATION).ifPresent(old ->
                event.getEntity().getCapability(ModCapabilities.REPUTATION).ifPresent(copy -> copy.copyFrom(old)));
        event.getOriginal().invalidateCaps();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ReputationService.sync(player);
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ReputationService.sync(player);
        }
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ReputationService.sync(player);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        Player killer = null;
        if (event.getEntity().getKillCredit() instanceof Player player) {
            killer = player;
        } else if (event.getSource().getEntity() instanceof Player player) {
            killer = player;
        }
        if (killer == null) {
            return;
        }
        ResourceLocation factionId = FactionLookup.idOf(event.getEntity());
        if (factionId == null) {
            return;
        }
        ReputationKillEvent killEvent = new ReputationKillEvent(killer, event.getEntity(), factionId);
        if (MinecraftForge.EVENT_BUS.post(killEvent)) {
            return;
        }
        applyKill(killer, event.getEntity(), factionId);
    }

    @SubscribeEvent
    public static void onTrade(TradeWithVillagerEvent event) {
        if (event.getAbstractVillager() instanceof Factioned factioned) {
            ReputationService.adjust(event.getEntity(), factioned.getFactionId(), 1);
            return;
        }
        ResourceLocation mapped = FactionLookup.idOf(event.getAbstractVillager());
        if (mapped != null) {
            ReputationService.adjust(event.getEntity(), mapped, 1);
        }
    }

    private static void applyKill(Player killer, LivingEntity victim, ResourceLocation factionId) {
        if (KillProfiles.apply(killer, victim)) {
            return;
        }
        Faction faction = com.solarbiscuit.ratrep.faction.FactionRegistry.get(factionId);
        if (faction == null) {
            return;
        }
        if (!faction.onKilled().isEmpty()) {
            for (Faction.KillAdjustment adjustment : faction.onKilled()) {
                ReputationService.adjust(killer, adjustment.faction(), adjustment.delta());
            }
            return;
        }
        ReputationService.adjust(killer, factionId, -2);
        for (ResourceLocation enemy : faction.enemies()) {
            ReputationService.adjust(killer, enemy, faction.killEnemyBonus());
        }
    }
}
