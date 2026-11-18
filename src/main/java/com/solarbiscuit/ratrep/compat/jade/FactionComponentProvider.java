package com.solarbiscuit.ratrep.compat.jade;

import com.solarbiscuit.ratrep.client.FactionPalette;
import com.solarbiscuit.ratrep.client.FactionTheme;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionLookup;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum FactionComponentProvider implements IEntityComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        if (!(accessor.getEntity() instanceof LivingEntity living)) {
            return;
        }
        ResourceLocation factionId = FactionLookup.idOf(living);
        if (factionId == null) {
            return;
        }
        Faction faction = FactionRegistry.get(factionId);
        Component name = faction != null ? faction.displayName() : ReputationThresholds.factionName(factionId);
        int color = FactionPalette.deep(factionId, FactionTheme.of(factionId));
        tooltip.add(Component.translatable("jade.ratrep.faction",
                name.copy().withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color)))));
    }

    @Override
    public ResourceLocation getUid() {
        return RatRepJadePlugin.FACTION;
    }
}
