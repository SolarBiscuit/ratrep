package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.reputation.PlayerReputation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class ReputationSounds {
    private ReputationSounds() {}

    public static void play(ResourceLocation factionId, int oldValue, int newValue) {
        Faction faction = FactionRegistry.get(factionId);
        FactionTheme theme = FactionTheme.of(factionId);
        ResourceLocation sound = null;
        int cap = faction == null ? PlayerReputation.DEFAULT_MAX : faction.max();
        int floor = faction == null ? PlayerReputation.DEFAULT_MIN : faction.min();
        if (newValue >= cap && oldValue < cap) {
            sound = theme.maxSound();
        } else if (newValue <= floor && oldValue > floor) {
            sound = theme.minSound();
        } else {
            sound = theme.milestoneSound();
        }
        if (sound == null) {
            return;
        }
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(sound), 1.0F));
    }
}
