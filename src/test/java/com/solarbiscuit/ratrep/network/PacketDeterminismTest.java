package com.solarbiscuit.ratrep.network;

import com.solarbiscuit.ratrep.faction.FactionLookup;
import com.solarbiscuit.ratrep.reputation.PlayerReputation;
import io.netty.buffer.Unpooled;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Sync packets must encode to the same bytes no matter what order their source maps were filled in. */
/*
 * Tag keys need the vanilla registries, which can't be bootstrapped outside Forge's launcher, so
 * the faction-table test uses entities and removals only. Tag rule order (kept, not sorted) is
 * plain map-iteration code and is checked in game.
 */
class PacketDeterminismTest {
    private static List<ResourceLocation> ids(String prefix, int count) {
        List<ResourceLocation> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(new ResourceLocation("pack" + (i % 3), prefix + "_" + i));
        }
        return out;
    }

    private static <T> byte[] encode(T packet, BiConsumer<T, FriendlyByteBuf> encoder) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        encoder.accept(packet, buf);
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        return bytes;
    }

    @Test
    void reputationSyncIsOrderIndependent() {
        List<ResourceLocation> factions = ids("faction", 40);
        byte[] first = null;
        for (long seed = 0; seed < 10; seed++) {
            List<ResourceLocation> shuffled = new ArrayList<>(factions);
            Collections.shuffle(shuffled, new Random(seed));
            Map<ResourceLocation, Integer> scores = new HashMap<>();
            PlayerReputation reputation = new PlayerReputation();
            for (ResourceLocation id : shuffled) {
                int value = id.getPath().hashCode() % 1000;
                scores.put(id, value);
                reputation.set(id, value, -1000, 1000);
            }
            byte[] fromMap = encode(SyncReputationPacket.of(scores), SyncReputationPacket::encode);
            byte[] fromCapability = encode(SyncReputationPacket.of(reputation.snapshot()), SyncReputationPacket::encode);
            assertArrayEquals(fromMap, fromCapability);
            if (first == null) {
                first = fromMap;
            }
            assertArrayEquals(first, fromMap, "seed " + seed);

            // decode -> re-encode round trip is stable too
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(fromMap));
            SyncReputationPacket decoded = SyncReputationPacket.decode(buf);
            assertArrayEquals(fromMap, encode(SyncReputationPacket.of(decoded.scores()), SyncReputationPacket::encode));
        }
    }

    @Test
    void factionTablesAreOrderIndependent() {
        List<ResourceLocation> entities = ids("mob", 50);
        List<ResourceLocation> removed = ids("gone", 10);
        ResourceLocation faction = new ResourceLocation("ratrep", "evil");
        byte[] first = null;
        for (long seed = 0; seed < 10; seed++) {
            List<ResourceLocation> e = new ArrayList<>(entities);
            Collections.shuffle(e, new Random(seed));
            Map<ResourceLocation, ResourceLocation> entityMap = new HashMap<>();
            e.forEach(id -> entityMap.put(id, faction));
            List<ResourceLocation> r = new ArrayList<>(removed);
            Collections.shuffle(r, new Random(seed + 100));
            Set<ResourceLocation> removedSet = new HashSet<>(r);
            Map<TagKey<EntityType<?>>, ResourceLocation> tags = new LinkedHashMap<>();
            FactionLookup.replace(entityMap, tags, removedSet);

            SyncFactionsPacket packet = new SyncFactionsPacket(Map.of(), FactionLookup.entitySnapshot(),
                    FactionLookup.tagSnapshot(), FactionLookup.blockedSnapshot());
            byte[] bytes = encode(packet, SyncFactionsPacket::encode);
            if (first == null) {
                first = bytes;
            }
            assertArrayEquals(first, bytes, "seed " + seed);

            SyncFactionsPacket decoded = SyncFactionsPacket.decode(new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes)));
            assertArrayEquals(bytes, encode(decoded, SyncFactionsPacket::encode), "round trip, seed " + seed);
        }
    }

    @Test
    void canonicalKeysWinOverLegacyKeys() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("HOLY", 111);
        tag.putInt("ratrep:aether", 222);
        tag.putInt("ratrep:demonic", 333);
        tag.putInt("VIRTUE", 444);
        PlayerReputation reputation = new PlayerReputation();
        reputation.load(tag);
        assertEquals(222, reputation.get(new ResourceLocation("ratrep", "aether")));
        assertEquals(333, reputation.get(new ResourceLocation("ratrep", "nether")));
        assertEquals(444, reputation.get(new ResourceLocation("ratrep", "virtue")));
        // Saved form is canonical and sorted.
        assertEquals(List.of("ratrep:aether", "ratrep:nether", "ratrep:virtue"),
                new ArrayList<>(reputation.snapshot().keySet()).stream().map(ResourceLocation::toString).toList());
    }
}
