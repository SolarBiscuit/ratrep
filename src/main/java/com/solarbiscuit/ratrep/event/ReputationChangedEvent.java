package com.solarbiscuit.ratrep.event;

import com.solarbiscuit.ratrep.faction.Faction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

public class ReputationChangedEvent extends Event {
    private final ServerPlayer player;
    private final ResourceLocation factionId;
    private final Faction faction;
    private final int oldValue;
    private final int newValue;

    public ReputationChangedEvent(ServerPlayer player, ResourceLocation factionId, Faction faction,
                                  int oldValue, int newValue) {
        this.player = player;
        this.factionId = factionId;
        this.faction = faction;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    public ServerPlayer getPlayer() {
        return this.player;
    }

    public ResourceLocation getFactionId() {
        return this.factionId;
    }

    public Faction getFaction() {
        return this.faction;
    }

    public int getOldValue() {
        return this.oldValue;
    }

    public int getNewValue() {
        return this.newValue;
    }
}
