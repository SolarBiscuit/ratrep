package com.solarbiscuit.ratrep.event;

import com.solarbiscuit.ratrep.faction.Faction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

import java.util.HashMap;
import java.util.Map;

public class RegisterReputationBenefitTypeEvent extends Event {
    private final Map<String, Handler> handlers;

    public RegisterReputationBenefitTypeEvent(Map<String, Handler> handlers) {
        this.handlers = handlers;
    }

    public void register(String type, Handler handler) {
        this.handlers.put(type, handler);
    }

    public Map<String, Handler> handlers() {
        return new HashMap<>(this.handlers);
    }

    @FunctionalInterface
    public interface Handler {
        void onCrossed(ServerPlayer player, Faction faction, Faction.Benefit benefit,
                       int oldValue, int newValue, boolean gained);
    }
}
