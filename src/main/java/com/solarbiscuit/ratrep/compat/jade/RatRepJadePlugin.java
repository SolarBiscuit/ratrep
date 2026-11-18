package com.solarbiscuit.ratrep.compat.jade;

import com.solarbiscuit.ratrep.RatRep;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class RatRepJadePlugin implements IWailaPlugin {
    @SuppressWarnings("removal")
    public static final ResourceLocation FACTION = new ResourceLocation(RatRep.MOD_ID, "faction");

    @Override
    public void register(IWailaCommonRegistration registration) {
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(FactionComponentProvider.INSTANCE, LivingEntity.class);
    }
}
