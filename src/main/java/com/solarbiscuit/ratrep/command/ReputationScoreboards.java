package com.solarbiscuit.ratrep.command;

import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.reputation.PlayerReputation;
import com.solarbiscuit.ratrep.reputation.ReputationService;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.protocol.game.ClientboundSetDisplayObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket;
import net.minecraft.network.protocol.game.ClientboundSetScorePacket;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ReputationScoreboards {
    // Client-only objective. Namespaced so it can't clash with a server objective called "ratrep".
    private static final String OBJECTIVE_ID = "ratrep_view";
    private static final int DISPLAY_TICKS = 260;
    private static final Map<UUID, Integer> REMAINING = new ConcurrentHashMap<>();

    private ReputationScoreboards() {}

    public static Component summary(ServerPlayer target) {
        MutableComponent text = Component.empty();
        for (Faction faction : FactionRegistry.all()) {
            int value = ReputationService.get(target, faction.id());
            text.append(ReputationThresholds.factionName(faction.id()).copy().withStyle(styleFor(value)))
                    .append(Component.literal(": " + value).withStyle(styleFor(value)))
                    .append(Component.literal("\n"));
        }
        return text;
    }

    public static void show(ServerPlayer viewer, ServerPlayer target) {
        if (REMAINING.containsKey(viewer.getUUID())) {
            // Already showing: drop the old objective first. A second ADD throws on the client and
            // would keep the old title and any entries whose color code has changed.
            viewer.connection.send(new ClientboundSetObjectivePacket(
                    objective(Component.literal("Reputation")), ClientboundSetObjectivePacket.METHOD_REMOVE));
        }
        Objective objective = objective(Component.translatable("command.ratrep.reputation.sidebar", target.getName()));
        viewer.connection.send(new ClientboundSetObjectivePacket(objective, ClientboundSetObjectivePacket.METHOD_ADD));
        for (Faction faction : FactionRegistry.all()) {
            int value = ReputationService.get(target, faction.id());
            String name = faction.id().getPath();
            String entry = colorCode(value) + Character.toUpperCase(name.charAt(0)) + name.substring(1).toLowerCase(Locale.ROOT);
            if (entry.length() > 40) {
                entry = entry.substring(0, 40);
            }
            viewer.connection.send(new ClientboundSetScorePacket(
                    ServerScoreboard.Method.CHANGE, OBJECTIVE_ID, entry, value));
        }
        viewer.connection.send(new ClientboundSetDisplayObjectivePacket(Scoreboard.DISPLAY_SLOT_SIDEBAR, objective));
        REMAINING.put(viewer.getUUID(), DISPLAY_TICKS);
    }

    public static void hide(ServerPlayer viewer) {
        // Put back whatever the server itself shows in the sidebar (null if nothing).
        Objective serverSidebar = viewer.getScoreboard().getDisplayObjective(Scoreboard.DISPLAY_SLOT_SIDEBAR);
        viewer.connection.send(new ClientboundSetDisplayObjectivePacket(Scoreboard.DISPLAY_SLOT_SIDEBAR, serverSidebar));
        viewer.connection.send(new ClientboundSetObjectivePacket(
                objective(Component.literal("Reputation")), ClientboundSetObjectivePacket.METHOD_REMOVE));
        REMAINING.remove(viewer.getUUID());
    }

    private static Objective objective(Component title) {
        return new Scoreboard().addObjective(OBJECTIVE_ID, ObjectiveCriteria.DUMMY, title,
                ObjectiveCriteria.RenderType.INTEGER);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = REMAINING.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> entry = it.next();
            int left = entry.getValue() - 1;
            if (left <= 0) {
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                it.remove();
                if (player != null) {
                    hide(player);
                }
            } else {
                entry.setValue(left);
            }
        }
    }

    public static Style styleFor(int value) {
        if (value >= PlayerReputation.DEFAULT_MAX) {
            return Style.EMPTY.withColor(ChatFormatting.GOLD);
        }
        if (value > PlayerReputation.DEFAULT_MAX / 2) {
            return Style.EMPTY.withColor(ChatFormatting.DARK_GREEN);
        }
        if (value > 0) {
            return Style.EMPTY.withColor(ChatFormatting.GREEN);
        }
        if (value == 0) {
            return Style.EMPTY.withColor(ChatFormatting.WHITE);
        }
        if (value <= PlayerReputation.DEFAULT_MIN) {
            return Style.EMPTY.withColor(ChatFormatting.DARK_RED);
        }
        if (value <= PlayerReputation.DEFAULT_MIN / 2) {
            return Style.EMPTY.withColor(TextColor.fromRgb(0xE53935));
        }
        return Style.EMPTY.withColor(TextColor.fromRgb(0xFF8888));
    }

    private static String colorCode(int value) {
        if (value >= PlayerReputation.DEFAULT_MAX) {
            return ChatFormatting.GOLD.toString();
        }
        if (value > PlayerReputation.DEFAULT_MAX / 2) {
            return ChatFormatting.DARK_GREEN.toString();
        }
        if (value > 0) {
            return ChatFormatting.GREEN.toString();
        }
        if (value == 0) {
            return ChatFormatting.WHITE.toString();
        }
        if (value <= PlayerReputation.DEFAULT_MIN) {
            return ChatFormatting.DARK_RED.toString();
        }
        return ChatFormatting.RED.toString();
    }
}
