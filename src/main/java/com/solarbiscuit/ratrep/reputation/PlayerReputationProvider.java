package com.solarbiscuit.ratrep.reputation;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class PlayerReputationProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
    private final PlayerReputation reputation;
    private final LazyOptional<PlayerReputation> optional;

    public PlayerReputationProvider() {
        this(new PlayerReputation());
    }

    public PlayerReputationProvider(PlayerReputation reputation) {
        this.reputation = reputation;
        this.optional = LazyOptional.of(() -> this.reputation);
    }

    public PlayerReputation reputation() {
        return this.reputation;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return ModCapabilities.REPUTATION.orEmpty(cap, this.optional);
    }

    public void invalidate() {
        this.optional.invalidate();
    }

    @Override
    public CompoundTag serializeNBT() {
        return this.reputation.save();
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        this.reputation.load(nbt);
    }
}
