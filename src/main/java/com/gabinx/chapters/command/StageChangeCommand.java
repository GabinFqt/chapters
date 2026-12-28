package com.gabinx.chapters.command;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.logic.StageCommandActions;
import com.gabinx.chapters.message.UnknownGrants;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** {@code /chapters add}, {@code remove} and {@code check}. */
final class StageChangeCommand {
    private StageChangeCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> add() {
        return Commands.literal("add").requires(ChaptersCommand.OPERATOR)
                .then(Commands.argument("player", EntityArgument.players())
                        .then(StageArgument.stage().executes(ctx -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "player");
                            ResourceLocation stage = StageArgument.get(ctx);
                            boolean accepted = StageCommandActions.canAdd(StageManager.get().stageIds(), stage);
                            if (!accepted) {
                                // A function or a command block tells nobody that its command failed.
                                UnknownGrants.check("/chapters add, run by " + ctx.getSource().getTextName(), stage);
                            }
                            StageArgument.require(accepted, stage);
                            return change(ctx.getSource(), players, stage, true);
                        })));
    }

    static LiteralArgumentBuilder<CommandSourceStack> remove() {
        return Commands.literal("remove").requires(ChaptersCommand.OPERATOR)
                .then(Commands.argument("player", EntityArgument.players())
                        .then(StageArgument.stage().executes(ctx -> {
                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "player");
                            ResourceLocation stage = StageArgument.get(ctx);
                            // Checked for all before the first change. One of them still having the stage is enough.
                            boolean accepted = false;
                            for (ServerPlayer player : players) {
                                accepted |= StageCommandActions.canRemove(
                                        StageManager.get().stageIds(), ChaptersAPI.getStages(player), stage);
                            }
                            StageArgument.require(accepted, stage);
                            return change(ctx.getSource(), players, stage, false);
                        })));
    }

    static LiteralArgumentBuilder<CommandSourceStack> check() {
        return Commands.literal("check").requires(ChaptersCommand.OPERATOR)
                .then(Commands.argument("player", EntityArgument.player())
                        .then(StageArgument.stage().executes(StageChangeCommand::answerCheck)));
    }

    private static int answerCheck(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        ResourceLocation stage = StageArgument.get(ctx);
        boolean has = ChaptersAPI.hasStage(player, stage);
        ctx.getSource().sendSuccess(
                () -> Component.translatable(
                        has ? "commands.chapters.check.true" : "commands.chapters.check.false",
                        player.getGameProfile().getName(),
                        stage.toString()),
                false);
        return has ? 1 : 0;
    }

    /** Adds or removes the stage for every player, and fails only when that changed nothing for any of them. */
    private static int change(
            CommandSourceStack source, Collection<ServerPlayer> players, ResourceLocation stage, boolean add) {
        // Read before the first change: it reaches a whole party, whose other members would then look unchanged.
        List<ServerPlayer> expected = players.stream()
                .filter(player -> ChaptersAPI.hasStage(player, stage) != add)
                .toList();
        for (ServerPlayer player : players) {
            if (add) {
                ChaptersAPI.addStage(player, stage);
            } else {
                ChaptersAPI.removeStage(player, stage);
            }
        }
        int changed = 0;
        Set<ServerPlayer> waiting = new HashSet<>();
        for (ServerPlayer player : expected) {
            Set<ResourceLocation> missing = add ? ChaptersAPI.getMissingRequirements(player, stage) : Set.of();
            if (ChaptersAPI.hasStage(player, stage) == add) {
                changed++;
                source.sendSuccess(
                        () -> Component.translatable(
                                add ? "commands.chapters.add.success" : "commands.chapters.remove.success",
                                stage.toString(), player.getGameProfile().getName()),
                        true);
            } else if (!missing.isEmpty()) {
                // Also when others got the stage: the player who did not is easy to miss in a long list.
                waiting.add(player);
                source.sendFailure(Component.translatable("commands.chapters.error.requires",
                        player.getGameProfile().getName(), stage.toString(), StageListCommand.listed(missing)));
            }
        }
        if (changed == 0) {
            for (ServerPlayer player : players) {
                if (waiting.contains(player)) {
                    continue;
                }
                // A player who was expected to change did not: a StageEvent listener refused it.
                String key = expected.contains(player) ? "commands.chapters.error.refused"
                        : add ? "commands.chapters.add.already" : "commands.chapters.check.false";
                source.sendFailure(Component.translatable(key, player.getGameProfile().getName(), stage.toString()));
            }
        }
        return changed;
    }
}
