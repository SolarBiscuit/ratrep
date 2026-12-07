package com.solarbiscuit.ratrep.reputation;

import com.solarbiscuit.ratrep.faction.Faction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Regression pins for discount math (unchanged in 1.1.1; IEEE double math is deterministic on every JDK). */
class DiscountTest {
    private static Faction faction(List<Faction.TradeDiscount> ladder, Faction.LinearDiscount linear) {
        ResourceLocation id = new ResourceLocation("test", "faction");
        return new Faction(id, Component.literal("Test"), true, -1000, 1000, List.of(), true, List.of(), 2,
                -1000, ladder, List.of(), id, linear);
    }

    @Test
    void linearDiscount() {
        Faction f = faction(List.of(), new Faction.LinearDiscount(50.0, 25));
        assertEquals(0.0, ReputationThresholds.discount(f, 24));
        assertEquals(1.25, ReputationThresholds.discount(f, 25));
        assertEquals(1.25, ReputationThresholds.discount(f, 49));
        assertEquals(12.5, ReputationThresholds.discount(f, 250));
        assertEquals(25.0, ReputationThresholds.discount(f, 500));
        assertEquals(37.5, ReputationThresholds.discount(f, 750));
        assertEquals(50.0, ReputationThresholds.discount(f, 1000));
        assertEquals(0.0, ReputationThresholds.discount(f, -500));
    }

    @Test
    void ladderAndLinearTakeTheBest() {
        Faction f = faction(List.of(new Faction.TradeDiscount(100, 20)), new Faction.LinearDiscount(50.0, 25));
        assertEquals(20.0, ReputationThresholds.discount(f, 100));
        assertEquals(25.0, ReputationThresholds.discount(f, 500));
    }

    @Test
    void formatting() {
        assertEquals("12.5", ReputationThresholds.formatPercent(12.5));
        assertEquals("25", ReputationThresholds.formatPercent(25.0));
        assertEquals("1.25", ReputationThresholds.formatPercent(1.25));
        assertEquals("0", ReputationThresholds.formatPercent(0.0));
    }
}
