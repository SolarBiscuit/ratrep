package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

public final class ClientReputation {
    private static final Map<ResourceLocation, Integer> SCORES = new HashMap<>();
    private static ResourceLocation tradeFaction;
    private static int tradeReputation;
    private static float tradeDiscount;

    private ClientReputation() {}

    public static boolean popupsEnabled() {
        return RatRepClientConfig.REPUTATION_POPUPS.get();
    }

    public static void replace(Map<ResourceLocation, Integer> scores) {
        SCORES.clear();
        SCORES.putAll(scores);
    }

    public static int get(ResourceLocation faction) {
        return SCORES.getOrDefault(faction, 0);
    }

    public static Map<ResourceLocation, Integer> scores() {
        return Map.copyOf(SCORES);
    }

    public static void setTradeOverlay(ResourceLocation faction, int reputation, float discountPercent) {
        tradeFaction = faction;
        tradeReputation = reputation;
        tradeDiscount = discountPercent;
    }

    public static void clearTradeOverlay() {
        tradeFaction = null;
        tradeReputation = 0;
        tradeDiscount = 0;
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
}
