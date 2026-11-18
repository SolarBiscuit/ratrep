package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratlib.entity.TraderMob;
import com.solarbiscuit.ratlib.entity.TraderMobInteractEvent;
import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionLookup;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.network.TradeReputationPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FactionMerchants {
    private FactionMerchants() {}

    @SubscribeEvent
    public static void onTraderInteract(TraderMobInteractEvent event) {
        TraderMob trader = event.getTrader();
        ResourceLocation factionId = FactionLookup.idOf(trader);
        if (factionId == null) {
            return;
        }
        InteractionResult result = interact(trader, event.getPlayer(), factionId);
        if (result != InteractionResult.PASS) {
            event.setInteractionResult(result);
        }
    }

    public static InteractionResult interact(AbstractVillager villager, Player player, ResourceLocation factionId) {
        if (!villager.isAlive() || player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (villager.isTrading()) {
            return InteractionResult.sidedSuccess(villager.level().isClientSide);
        }
        if (!villager.level().isClientSide) {
            Faction faction = FactionRegistry.get(factionId);
            int reputation = ReputationService.get(player, factionId);
            if (ReputationThresholds.refusesTrade(faction, reputation)) {
                villager.playSound(SoundEvents.VILLAGER_NO, 1.0F, 1.0F);
                player.displayClientMessage(Component.translatable(
                        "ratrep.reputation.refuse_trade", ReputationThresholds.factionName(factionId)), true);
                return InteractionResult.sidedSuccess(false);
            }
            villager.getOffers();
            applyReputationPricing(player, factionId, villager.getOffers());
            if (player instanceof ServerPlayer serverPlayer) {
                RatRep.NETWORK.sendTo(serverPlayer, new TradeReputationPacket(
                        factionId, reputation, (float) ReputationThresholds.discount(faction, reputation)));
            }
            villager.setTradingPlayer(player);
            villager.openTradingScreen(player, villager.getDisplayName(), 1);
            player.awardStat(Stats.TALKED_TO_VILLAGER);
        }
        return InteractionResult.sidedSuccess(villager.level().isClientSide);
    }

    public static void applyReputationPricing(Player player, ResourceLocation factionId, MerchantOffers offers) {
        Faction faction = FactionRegistry.get(factionId);
        double percent = ReputationThresholds.discount(faction, ReputationService.get(player, factionId));
        for (MerchantOffer offer : offers) {
            ItemStack base = offer.getBaseCostA();
            int original = base.getCount();
            if (percent <= 0) {
                offer.setSpecialPriceDiff(0);
                continue;
            }
            int discounted = (int) Math.max(1, Math.round(original * (1.0 - percent / 100.0)));
            discounted = Mth.clamp(discounted, 1, base.getMaxStackSize());
            offer.setSpecialPriceDiff(discounted - original);
        }
    }
}
