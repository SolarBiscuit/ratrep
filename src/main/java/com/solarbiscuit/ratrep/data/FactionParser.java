package com.solarbiscuit.ratrep.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.solarbiscuit.ratrep.faction.Faction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.List;

public final class FactionParser {
    private FactionParser() {}

    public static Faction fromJson(ResourceLocation id, JsonObject json) {
        Component name = json.has("display_name")
                ? Component.Serializer.fromJson(json.get("display_name"))
                : Component.translatable("faction." + id.getNamespace() + "." + id.getPath());
        boolean enabled = GsonHelper.getAsBoolean(json, "enabled", true);
        int min = GsonHelper.getAsInt(json, "min", -500);
        int max = GsonHelper.getAsInt(json, "max", 500);
        List<ResourceLocation> enemies = readIds(json, "enemies");
        boolean hunts = GsonHelper.getAsBoolean(json, "hunts_player", true);
        List<Faction.KillAdjustment> onKilled = new ArrayList<>();
        if (json.has("on_killed")) {
            for (JsonElement element : json.getAsJsonArray("on_killed")) {
                JsonObject row = element.getAsJsonObject();
                ResourceLocation faction = new ResourceLocation(GsonHelper.getAsString(row, "faction"));
                onKilled.add(new Faction.KillAdjustment(faction, GsonHelper.getAsInt(row, "delta")));
            }
        }
        int enemyBonus = GsonHelper.getAsInt(json, "kill_enemy_bonus", 2);
        Integer refuseAt = json.has("trade") && json.getAsJsonObject("trade").has("refuse_at")
                ? GsonHelper.getAsInt(json.getAsJsonObject("trade"), "refuse_at")
                : (json.has("refuse_at") ? GsonHelper.getAsInt(json, "refuse_at") : min);
        List<Faction.TradeDiscount> discounts = new ArrayList<>();
        JsonObject trade = json.has("trade") ? json.getAsJsonObject("trade") : json;
        if (trade.has("discounts")) {
            for (JsonElement element : trade.getAsJsonArray("discounts")) {
                JsonObject row = element.getAsJsonObject();
                discounts.add(new Faction.TradeDiscount(
                        GsonHelper.getAsInt(row, "min"),
                        GsonHelper.getAsInt(row, "percent")));
            }
        }
        List<Faction.Benefit> benefits = new ArrayList<>();
        if (json.has("benefits")) {
            for (JsonElement element : json.getAsJsonArray("benefits")) {
                JsonObject row = element.getAsJsonObject();
                Component label = row.has("label")
                        ? Component.Serializer.fromJson(row.get("label"))
                        : Component.empty();
                benefits.add(new Faction.Benefit(
                        GsonHelper.getAsInt(row, "threshold"),
                        GsonHelper.getAsString(row, "type", "custom"),
                        label));
            }
        }
        ResourceLocation theme = json.has("theme")
                ? new ResourceLocation(GsonHelper.getAsString(json, "theme"))
                : id;
        return new Faction(id, name, enabled, min, max, List.copyOf(enemies), hunts,
                List.copyOf(onKilled), enemyBonus, refuseAt, List.copyOf(discounts), List.copyOf(benefits), theme);
    }

    public static void encode(FriendlyByteBuf buf, Faction faction) {
        buf.writeResourceLocation(faction.id());
        buf.writeComponent(faction.displayName());
        buf.writeBoolean(faction.enabled());
        buf.writeVarInt(faction.min());
        buf.writeVarInt(faction.max());
        buf.writeCollection(faction.enemies(), FriendlyByteBuf::writeResourceLocation);
        buf.writeBoolean(faction.huntsPlayer());
        buf.writeVarInt(faction.onKilled().size());
        for (Faction.KillAdjustment adjustment : faction.onKilled()) {
            buf.writeResourceLocation(adjustment.faction());
            buf.writeVarInt(adjustment.delta());
        }
        buf.writeVarInt(faction.killEnemyBonus());
        buf.writeBoolean(faction.refuseAt() != null);
        if (faction.refuseAt() != null) {
            buf.writeVarInt(faction.refuseAt());
        }
        buf.writeVarInt(faction.discounts().size());
        for (Faction.TradeDiscount discount : faction.discounts()) {
            buf.writeVarInt(discount.min());
            buf.writeVarInt(discount.percent());
        }
        buf.writeVarInt(faction.benefits().size());
        for (Faction.Benefit benefit : faction.benefits()) {
            buf.writeVarInt(benefit.threshold());
            buf.writeUtf(benefit.type());
            buf.writeComponent(benefit.label());
        }
        buf.writeResourceLocation(faction.theme());
    }

    public static Faction decode(FriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        Component name = buf.readComponent();
        boolean enabled = buf.readBoolean();
        int min = buf.readVarInt();
        int max = buf.readVarInt();
        List<ResourceLocation> enemies = buf.readList(FriendlyByteBuf::readResourceLocation);
        boolean hunts = buf.readBoolean();
        int killedCount = buf.readVarInt();
        List<Faction.KillAdjustment> onKilled = new ArrayList<>();
        for (int i = 0; i < killedCount; i++) {
            onKilled.add(new Faction.KillAdjustment(buf.readResourceLocation(), buf.readVarInt()));
        }
        int enemyBonus = buf.readVarInt();
        Integer refuseAt = buf.readBoolean() ? buf.readVarInt() : null;
        int discountCount = buf.readVarInt();
        List<Faction.TradeDiscount> discounts = new ArrayList<>();
        for (int i = 0; i < discountCount; i++) {
            discounts.add(new Faction.TradeDiscount(buf.readVarInt(), buf.readVarInt()));
        }
        int benefitCount = buf.readVarInt();
        List<Faction.Benefit> benefits = new ArrayList<>();
        for (int i = 0; i < benefitCount; i++) {
            benefits.add(new Faction.Benefit(buf.readVarInt(), buf.readUtf(), buf.readComponent()));
        }
        ResourceLocation theme = buf.readResourceLocation();
        return new Faction(id, name, enabled, min, max, List.copyOf(enemies), hunts,
                List.copyOf(onKilled), enemyBonus, refuseAt, List.copyOf(discounts), List.copyOf(benefits), theme);
    }

    private static List<ResourceLocation> readIds(JsonObject json, String key) {
        List<ResourceLocation> ids = new ArrayList<>();
        if (!json.has(key)) {
            return ids;
        }
        JsonArray array = json.getAsJsonArray(key);
        for (JsonElement element : array) {
            ids.add(new ResourceLocation(element.getAsString()));
        }
        return ids;
    }
}
