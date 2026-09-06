package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.faction.Faction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.OptionalInt;

public final class ReputationThresholds {
    public static final int MILESTONE = 25;

    private ReputationThresholds() {}

    public static int discountPercent(Faction faction, int reputation) {
        if (faction == null) {
            return 0;
        }
        int best = 0;
        for (Faction.TradeDiscount discount : faction.discounts()) {
            if (reputation >= discount.min()) {
                best = Math.max(best, discount.percent());
            }
        }
        return best;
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

    public static boolean crossedMilestone(int oldValue, int newValue) {
        if (oldValue == newValue) {
            return false;
        }
        int lo = Math.min(oldValue, newValue);
        int hi = Math.max(oldValue, newValue);
        int first = ((lo + MILESTONE - 1) / MILESTONE) * MILESTONE;
        if (first == lo) {
            first += MILESTONE;
        }
        for (int mark = first; mark <= hi; mark += MILESTONE) {
            if (mark != oldValue && ((oldValue < mark && newValue >= mark) || (oldValue > mark && newValue <= mark))) {
                return true;
            }
        }
        return oldValue != 0 && newValue == 0;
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
