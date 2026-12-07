package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

public final class ClientReputation {
    // Swapped as a whole (never mutated in place), so readers always see a complete map.
    private static volatile Map<ResourceLocation, Integer> scores = Map.of();
    private static ResourceLocation tradeFaction;
    private static int tradeReputation;
    private static float tradeDiscount;
    private static Component tradeLabel;

    private ClientReputation() {}

    public static boolean popupsEnabled() {
        return RatRepClientConfig.REPUTATION_POPUPS.get();
    }

    public static void replace(Map<ResourceLocation, Integer> next) {
        scores = Map.copyOf(next);
    }

    public static int get(ResourceLocation faction) {
        Integer value = scores.get(faction);
        return value == null ? 0 : value;
    }

    public static Map<ResourceLocation, Integer> scores() {
        return scores;
    }

    public static void setTradeOverlay(ResourceLocation faction, int reputation, float discountPercent) {
        tradeFaction = faction;
        tradeReputation = reputation;
        tradeDiscount = discountPercent;
        tradeLabel = Component.translatable("ratrep.reputation.trade_label",
                ReputationThresholds.factionName(faction), reputation,
                ReputationThresholds.formatPercent(discountPercent));
    }

    public static void clearTradeOverlay() {
        tradeFaction = null;
        tradeReputation = 0;
        tradeDiscount = 0;
        tradeLabel = null;
    }

    /** Forget everything from the last server. Called on logout. */
    public static void clear() {
        scores = Map.of();
        clearTradeOverlay();
    }

    public static boolean hasTradeOverlay() {
        return tradeFaction != null;
    }

    public static ResourceLocation tradeFaction() {
        return tradeFaction;
    }

    public static int tradeReputation() {
        return tradeReputation;
    }

    public static float tradeDiscount() {
        return tradeDiscount;
    }

    /** The merchant-screen line, built once when the trade opens. */
    public static Component tradeLabel() {
        return tradeLabel;
    }
}
