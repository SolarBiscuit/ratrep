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
    private final boolean legacyReadOnly;

    public PlayerReputationProvider() {
        this(new PlayerReputation());
    }

    public PlayerReputationProvider(PlayerReputation reputation) {
        this(reputation, false);
    }

    /**
     * @param legacyReadOnly when true this provider only migrates data saved under an old capability
     *                       id: it loads that data if nothing newer was loaded, and saves nothing, so
     *                       standings are not written twice per player.
     */
    public PlayerReputationProvider(PlayerReputation reputation, boolean legacyReadOnly) {
        this.reputation = reputation;
        this.optional = LazyOptional.of(() -> this.reputation);
        this.legacyReadOnly = legacyReadOnly;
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
        return this.legacyReadOnly ? new CompoundTag() : this.reputation.save();
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        if (this.legacyReadOnly) {
            if (nbt != null && !nbt.isEmpty() && this.reputation.isEmpty()) {
                this.reputation.load(nbt);
            }
            return;
        }
        this.reputation.load(nbt);
    }
}
