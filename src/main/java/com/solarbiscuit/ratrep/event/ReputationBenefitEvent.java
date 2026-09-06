package com.solarbiscuit.ratrep.event;

import com.solarbiscuit.ratrep.faction.Faction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

public class ReputationBenefitEvent extends Event {
    private final ServerPlayer player;
    private final Faction faction;
    private final Faction.Benefit benefit;
    private final int oldValue;
    private final int newValue;
    private final boolean gained;

    public ReputationBenefitEvent(ServerPlayer player, Faction faction, Faction.Benefit benefit,
                                  int oldValue, int newValue, boolean gained) {
        this.player = player;
        this.faction = faction;
        this.benefit = benefit;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.gained = gained;
    }

    public ServerPlayer getPlayer() {
        return this.player;
    }

    public Faction getFaction() {
        return this.faction;
    }

    public Faction.Benefit getBenefit() {
        return this.benefit;
    }

    public int getOldValue() {
        return this.oldValue;
    }

    public int getNewValue() {
        return this.newValue;
    }

    public boolean gained() {
        return this.gained;
    }
}
