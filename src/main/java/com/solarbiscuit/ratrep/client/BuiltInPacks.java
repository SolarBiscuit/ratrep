package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.RatRep;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.forgespi.locating.IModFile;

import java.nio.file.Path;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BuiltInPacks {
    private BuiltInPacks() {}

    @SubscribeEvent
    public static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) {
            return;
        }
        IModFile file = ModList.get().getModFileById(RatRep.MOD_ID).getFile();
        Path path = file.findResource("resourcepacks/faction_themes");
        event.addRepositorySource((consumer) -> {
            Pack pack = Pack.readMetaAndCreate(
                    "ratrep_faction_themes",
                    Component.translatable("pack.ratrep.faction_themes"),
                    true,
                    (id) -> new PathPackResources(id, path, true),
                    PackType.CLIENT_RESOURCES,
                    Pack.Position.TOP,
                    PackSource.BUILT_IN);
            if (pack != null) {
                consumer.accept(pack);
            }
        });
    }
}
