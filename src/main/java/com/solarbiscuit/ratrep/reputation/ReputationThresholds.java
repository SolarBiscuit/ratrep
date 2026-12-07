package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.faction.Faction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.OptionalInt;

public final class ReputationThresholds {
    public static final int MILESTONE = 25;

    private ReputationThresholds() {}

    public static double discount(Faction faction, int reputation) {
        if (faction == null) {
            return 0.0;
        }
        double best = 0.0;
        for (Faction.TradeDiscount discount : faction.discounts()) {
            if (reputation >= discount.min()) {
                best = Math.max(best, discount.percent());
            }
        }
        if (faction.linearDiscount() != null) {
            best = Math.max(best, faction.linearDiscount().percentAt(reputation, faction.max()));
        }
        return best;
    }

    /** Whole-percent view of {@link #discount}; kept for callers built against 1.0.x. */
    public static int discountPercent(Faction faction, int reputation) {
        return (int) Math.floor(discount(faction, reputation));
    }

    /** "12.5", "25", "1.25" — no trailing zeros. */
    public static String formatPercent(double percent) {
        return BigDecimal.valueOf(percent).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    /** One-line description of where the player stands, scaled to the faction's min/max. */
    public static Component standing(Faction faction, int reputation) {
        if (Math.abs(reputation) <= MILESTONE) {
            return Component.translatable("screen.ratrep.reputation.standing_neutral");
        }
        boolean positive = reputation > 0;
        int bound = positive
                ? (faction == null ? PlayerReputation.DEFAULT_MAX : faction.max())
                : -(faction == null ? PlayerReputation.DEFAULT_MIN : faction.min());
        bound = Math.max(1, bound);
        int abs = Math.abs(reputation);
        String key = "screen.ratrep.reputation.standing.";
        if (abs >= bound) {
            Component name = faction == null ? Component.empty() : faction.displayName();
            return Component.translatable(key + (positive ? "revered" : "menace"), name);
        }
        String tier;
        if (abs < bound / 10) {
            tier = positive ? "slightly_positive" : "slightly_negative";
        } else if (abs < bound / 4) {
            tier = positive ? "positive" : "negative";
        } else if (abs < bound / 2) {
            tier = positive ? "strong" : "poor";
        } else if (abs < bound * 3 / 4) {
            tier = positive ? "very_strong" : "very_poor";
        } else {
            tier = positive ? "excellent" : "terrible";
        }
        return Component.translatable(key + tier);
    }

    public static boolean refusesTrade(Faction faction, int reputation) {
        return faction != null && faction.refuseAt() != null && reputation <= faction.refuseAt();
    }

    public static boolean isMaxAlly(Faction faction, int reputation) {
        return faction != null && reputation >= faction.max();
    }

    public static boolean isMortalEnemy(Faction faction, int reputation) {
        return faction != null && reputation <= faction.min();
    }

    /**
     * True when the change reaches or passes a multiple of {@link #MILESTONE} it was not already on:
     * a mark in {@code (old, new]} going up, or in {@code [new, old)} going down. 0 is a mark, so
     * returning to 0 counts. O(1) and symmetric for negative standings.
     */
    public static boolean crossedMilestone(int oldValue, int newValue) {
        if (newValue > oldValue) {
            // Highest mark <= newValue must lie above oldValue.
            return Math.floorDiv((long) newValue, MILESTONE) * MILESTONE > oldValue;
        }
        if (newValue < oldValue) {
            // Highest mark < oldValue must lie at or above newValue.
            return Math.floorDiv((long) oldValue - 1L, MILESTONE) * MILESTONE >= newValue;
        }
        return false;
    }

    public static OptionalInt newestBenefitThreshold(Faction faction, int oldValue, int newValue) {
        if (faction == null || oldValue == newValue) {
            return OptionalInt.empty();
        }
        int found = newValue > oldValue ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        boolean any = false;
        for (Faction.Benefit benefit : faction.benefits()) {
            int threshold = benefit.threshold();
            boolean crossed = newValue > oldValue
                    ? oldValue < threshold && newValue >= threshold
                    : oldValue > threshold && newValue <= threshold;
            if (!crossed) {
                continue;
            }
            any = true;
            if (newValue > oldValue) {
                found = Math.max(found, threshold);
            } else {
                found = Math.min(found, threshold);
            }
        }
        return any ? OptionalInt.of(found) : OptionalInt.empty();
    }

    public static Component benefitLabel(Faction faction, int threshold) {
        if (faction == null || threshold == 0) {
            return Component.empty();
        }
        for (Faction.Benefit benefit : faction.benefits()) {
            if (benefit.threshold() == threshold) {
                return benefit.label();
            }
        }
        if (threshold > 0) {
            return Component.translatable("ratrep.benefit.gained");
        }
        if (threshold < 0) {
            return Component.translatable("ratrep.benefit.lost");
        }
        return Component.empty();
    }

    public static Component factionName(ResourceLocation factionId) {
        Faction faction = com.solarbiscuit.ratrep.faction.FactionRegistry.get(factionId);
        if (faction != null) {
            return faction.displayName();
        }
        return Component.translatable("faction." + factionId.getNamespace() + "." + factionId.getPath());
    }
}
