package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.event.RegisterReputationBenefitTypeEvent;
import com.solarbiscuit.ratrep.event.ReputationBenefitEvent;
import com.solarbiscuit.ratrep.event.ReputationChangedEvent;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.faction.Factions;
import com.solarbiscuit.ratrep.network.ReputationPopupPacket;
import com.solarbiscuit.ratrep.network.SyncReputationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;

public final class ReputationService {
    private static final Map<String, RegisterReputationBenefitTypeEvent.Handler> BENEFIT_HANDLERS = new HashMap<>();
    private static final ThreadLocal<Boolean> APPLYING_OPPOSITE = ThreadLocal.withInitial(() -> false);
    private static final int OPPOSITE_PENALTY = 10;
    private static boolean benefitTypesRegistered;

    private ReputationService() {}

    public static void ensureBenefitTypes() {
        if (benefitTypesRegistered) {
            return;
        }
        benefitTypesRegistered = true;
        MinecraftForge.EVENT_BUS.post(new RegisterReputationBenefitTypeEvent(BENEFIT_HANDLERS));
    }

    public static PlayerReputation get(Player player) {
        return player.getCapability(ModCapabilities.REPUTATION).orElseGet(PlayerReputation::new);
    }

    public static int get(Player player, ResourceLocation factionId) {
        return get(player).get(factionId);
    }

    public static int set(Player player, ResourceLocation factionId, int value) {
        Faction faction = FactionRegistry.get(factionId);
        int min = faction == null ? PlayerReputation.DEFAULT_MIN : faction.min();
        int max = faction == null ? PlayerReputation.DEFAULT_MAX : faction.max();
        int old = get(player, factionId);
        int neu = get(player).set(factionId, value, min, max);
        onChanged(player, factionId, faction, old, neu);
        return neu;
    }

    public static int adjust(Player player, ResourceLocation factionId, int delta) {
        if (delta == 0) {
            return get(player, factionId);
        }
        return set(player, factionId, get(player, factionId) + delta);
    }

    public static void sync(ServerPlayer player) {
        RatRep.NETWORK.sendTo(player, SyncReputationPacket.of(get(player).snapshot()));
    }

    public static void resetAll(Player player) {
        PlayerReputation reputation = get(player);
        for (Faction faction : FactionRegistry.all()) {
            reputation.set(faction.id(), 0, faction.min(), faction.max());
        }
        if (player instanceof ServerPlayer serverPlayer) {
            sync(serverPlayer);
        }
    }

    private static void onChanged(Player player, ResourceLocation factionId, Faction faction,
                                  int oldValue, int newValue) {
        if (oldValue == newValue || player.level().isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        sync(serverPlayer);
        MinecraftForge.EVENT_BUS.post(new ReputationChangedEvent(serverPlayer, factionId, faction, oldValue, newValue));
        fireBenefits(serverPlayer, faction, oldValue, newValue);
        if (ReputationThresholds.crossedMilestone(oldValue, newValue)) {
            OptionalInt benefit = ReputationThresholds.newestBenefitThreshold(faction, oldValue, newValue);
            RatRep.NETWORK.sendTo(serverPlayer, new ReputationPopupPacket(
                    factionId, oldValue, newValue, benefit.orElse(0)));
        }
        applyOppositePenalty(player, factionId, faction, oldValue, newValue);
    }

    private static void applyOppositePenalty(Player player, ResourceLocation factionId, Faction faction,
                                             int oldValue, int newValue) {
        if (APPLYING_OPPOSITE.get() || faction == null || oldValue >= faction.max() || newValue < faction.max()) {
            return;
        }
        ResourceLocation sister = Factions.opposite(factionId);
        if (sister == null) {
            return;
        }
        APPLYING_OPPOSITE.set(true);
        try {
            adjust(player, sister, -OPPOSITE_PENALTY);
        } finally {
            APPLYING_OPPOSITE.set(false);
        }
    }

    private static void fireBenefits(ServerPlayer player, Faction faction, int oldValue, int newValue) {
        if (faction == null) {
            return;
        }
        ensureBenefitTypes();
        boolean gained = newValue > oldValue;
        for (Faction.Benefit benefit : faction.benefits()) {
            boolean crossed = gained
                    ? oldValue < benefit.threshold() && newValue >= benefit.threshold()
                    : oldValue > benefit.threshold() && newValue <= benefit.threshold();
            if (!crossed) {
                continue;
            }
            MinecraftForge.EVENT_BUS.post(new ReputationBenefitEvent(
                    player, faction, benefit, oldValue, newValue, gained));
            RegisterReputationBenefitTypeEvent.Handler handler = BENEFIT_HANDLERS.get(benefit.type());
            if (handler != null) {
                handler.onCrossed(player, faction, benefit, oldValue, newValue, gained);
            }
        }
    }
}
