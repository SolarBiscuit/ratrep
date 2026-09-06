package com.solarbiscuit.ratrep.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.Cancelable;
import net.minecraftforge.eventbus.api.Event;

@Cancelable
public class ReputationKillEvent extends Event {
    private final Player killer;
    private final LivingEntity victim;
    private final ResourceLocation factionId;

    public ReputationKillEvent(Player killer, LivingEntity victim, ResourceLocation factionId) {
        this.killer = killer;
        this.victim = victim;
        this.factionId = factionId;
    }

    public Player getKiller() {
        return this.killer;
    }

    public LivingEntity getVictim() {
        return this.victim;
    }

    public ResourceLocation getFactionId() {
        return this.factionId;
    }
}
