package com.solarbiscuit.ratrep.command;

import com.solarbiscuit.ratrep.RatRep;
import com.solarbiscuit.ratrep.faction.Faction;
import com.solarbiscuit.ratrep.faction.FactionRegistry;
import com.solarbiscuit.ratrep.faction.Factions;
import com.solarbiscuit.ratrep.network.TogglePopupsPacket;
import com.solarbiscuit.ratrep.reputation.ReputationService;
import com.solarbiscuit.ratrep.reputation.ReputationThresholds;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collection;

@Mod.EventBusSubscriber(modid = RatRep.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RatRepCommands {
    private static final DynamicCommandExceptionType UNKNOWN_FACTION =
            new DynamicCommandExceptionType(name -> Component.translatable("command.ratrep.unknown_faction", name));

    private static final SuggestionProvider<CommandSourceStack> FACTIONS = (ctx, builder) ->
            SharedSuggestionProvider.suggest(
                    FactionRegistry.all().stream().map(faction -> faction.id().toString()), builder);

    private RatRepCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(reputationTree("ratrep"));
    }

    // /ratrep <targets> [add|subtract|set <faction> <amount> | reset]
    private static LiteralArgumentBuilder<CommandSourceStack> reputationTree(String root) {
        return Commands.literal(root)
                .then(Commands.literal("help").executes(RatRepCommands::help))
                .then(Commands.literal("popups")
                        .executes(ctx -> popups(ctx, TogglePopupsPacket.TOGGLE))
                        .then(Commands.literal("on").executes(ctx -> popups(ctx, TogglePopupsPacket.ON)))
                        .then(Commands.literal("off").executes(ctx -> popups(ctx, TogglePopupsPacket.OFF)))
                        .then(Commands.literal("toggle").executes(ctx -> popups(ctx, TogglePopupsPacket.TOGGLE))))
                .then(Commands.argument("targets", EntityArgument.players())
                        .executes(RatRepCommands::showReputation)
                        .then(mutation("add", Mutate.ADD))
                        .then(mutation("subtract", Mutate.SUBTRACT))
                        .then(mutation("set", Mutate.SET))
                        .then(Commands.literal("reset")
                                .requires(source -> source.hasPermission(2))
                                .executes(RatRepCommands::reset)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> mutation(String name, Mutate mode) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("faction", ResourceLocationArgument.id()).suggests(FACTIONS)
                        .then(Commands.argument("amount", IntegerArgumentType.integer())
                                .executes(ctx -> mutate(ctx, mode))));
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> Component.translatable("command.ratrep.help"), false);
        return 1;
    }

    private static int popups(CommandContext<CommandSourceStack> ctx, byte mode) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        RatRep.NETWORK.sendTo(player, new TogglePopupsPacket(mode));
        ctx.getSource().sendSuccess(() -> Component.translatable("command.ratrep.popups.sent"), false);
        return 1;
    }

    private static int showReputation(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        CommandSourceStack source = ctx.getSource();
        if (targets.size() == 1 && source.getEntity() instanceof ServerPlayer viewer) {
            ReputationScoreboards.show(viewer, targets.iterator().next());
            return 1;
        }
        for (ServerPlayer target : targets) {
            Component summary = ReputationScoreboards.summary(target);
            source.sendSuccess(() -> Component.translatable("command.ratrep.reputation.header", target.getName())
                    .append(Component.literal("\n")).append(summary), false);
        }
        return targets.size();
    }

    private static int reset(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        for (ServerPlayer target : targets) {
            ReputationService.resetAll(target);
        }
        int count = targets.size();
        if (count == 1) {
            ServerPlayer target = targets.iterator().next();
            ctx.getSource().sendSuccess(
                    () -> Component.translatable("command.ratrep.reputation.reset", target.getName()), true);
        } else {
            ctx.getSource().sendSuccess(
                    () -> Component.translatable("command.ratrep.reputation.reset_all", count), true);
        }
        return count;
    }

    private static int mutate(CommandContext<CommandSourceStack> ctx, Mutate mode) throws CommandSyntaxException {
        ResourceLocation factionId = parseFaction(ResourceLocationArgument.getId(ctx, "faction"));
        int amount = IntegerArgumentType.getInteger(ctx, "amount");
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        for (ServerPlayer target : targets) {
            int result = switch (mode) {
                case ADD -> ReputationService.adjust(target, factionId, amount);
                // -Integer.MIN_VALUE overflows; adjust() itself saturates.
                case SUBTRACT -> ReputationService.adjust(target, factionId,
                        amount == Integer.MIN_VALUE ? Integer.MAX_VALUE : -amount);
                case SET -> ReputationService.set(target, factionId, amount);
            };
            ctx.getSource().sendSuccess(() -> Component.translatable("command.ratrep.reputation.set",
                    target.getName(), ReputationThresholds.factionName(factionId), result), true);
        }
        return targets.size();
    }

    private static ResourceLocation parseFaction(ResourceLocation id) throws CommandSyntaxException {
        ResourceLocation canonical = Factions.canonicalize(id);
        Faction faction = FactionRegistry.get(canonical);
        if (faction == null && canonical.getNamespace().equals("minecraft")) {
            faction = FactionRegistry.get(RatRep.id(canonical.getPath()));
        }
        if (faction == null && id.getNamespace().equals("minecraft")) {
            faction = FactionRegistry.get(RatRep.id(id.getPath()));
        }
        if (faction == null) {
            throw UNKNOWN_FACTION.create(id.toString());
        }
        return faction.id();
    }

    private enum Mutate {
        ADD, SUBTRACT, SET
    }
}
