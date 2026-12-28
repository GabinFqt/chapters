package com.gabinx.chapters.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.logic.StageCommandActions;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

public final class ChaptersCommand {
    private static final SuggestionProvider<CommandSourceStack> STAGE_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggestResource(
                    StageManager.get().stageIds(), builder
            );

    private ChaptersCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("chapters")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("add")
                        .then(Commands.argument("player", EntityArgument.players())
                                .then(Commands.argument("stage", ResourceLocationArgument.id())
                                        .suggests(STAGE_SUGGESTIONS)
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "player");
                                            ResourceLocation stage = ResourceLocationArgument.getId(ctx, "stage");
                                            requireStage(StageCommandActions.canAdd(StageManager.get().stageIds(), stage), stage);
                                            for (ServerPlayer player : players) {
                                                ChaptersAPI.addStage(player, stage);
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.translatable("commands.chapters.add.success", stage.toString(), player.getGameProfile().getName()),
                                                        true
                                                );
                                            }
                                            return players.size();
                                        }))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("player", EntityArgument.players())
                                .then(Commands.argument("stage", ResourceLocationArgument.id())
                                        .suggests(STAGE_SUGGESTIONS)
                                        .executes(ctx -> {
                                            Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "player");
                                            ResourceLocation stage = ResourceLocationArgument.getId(ctx, "stage");
                                            // Checked for all before the first change. One of them still having the stage is enough.
                                            boolean accepted = false;
                                            for (ServerPlayer player : players) {
                                                accepted |= StageCommandActions.canRemove(StageManager.get().stageIds(), ChaptersAPI.getStages(player), stage);
                                            }
                                            requireStage(accepted, stage);
                                            for (ServerPlayer player : players) {
                                                ChaptersAPI.removeStage(player, stage);
                                                ctx.getSource().sendSuccess(
                                                        () -> Component.translatable("commands.chapters.remove.success", stage.toString(), player.getGameProfile().getName()),
                                                        true
                                                );
                                            }
                                            return players.size();
                                        }))))
                .then(Commands.literal("list")
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> {
                                    ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
                                    Set<ResourceLocation> values = ChaptersAPI.getStages(player);
                                    String joined = values.isEmpty()
                                            ? "-"
                                            : values.stream().map(ResourceLocation::toString).collect(Collectors.joining(", "));
                                    ctx.getSource().sendSuccess(
                                            () -> Component.translatable("commands.chapters.list.header", player.getGameProfile().getName(), joined),
                                            false
                                    );
                                    return values.size();
                                })))
                .then(Commands.literal("check")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("stage", ResourceLocationArgument.id())
                                        .suggests(STAGE_SUGGESTIONS)
                                        .executes(ctx -> {
                                            ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
                                            ResourceLocation stage = ResourceLocationArgument.getId(ctx, "stage");
                                            boolean has = ChaptersAPI.hasStage(player, stage);
                                            ctx.getSource().sendSuccess(
                                                    () -> Component.translatable(
                                                            has ? "commands.chapters.check.true" : "commands.chapters.check.false",
                                                            player.getGameProfile().getName(),
                                                            stage.toString()
                                                    ),
                                                    false
                                            );
                                            return has ? 1 : 0;
                                        }))))
                .then(Commands.literal("reload")
                        .executes(ctx -> {
                            ctx.getSource().getServer().reloadResources(ctx.getSource().getServer().getPackRepository().getSelectedIds());
                            ctx.getSource().sendSuccess(
                                    () -> Component.translatable("commands.chapters.reload.success"),
                                    true
                            );
                            return 1;
                        })));
    }

    private static void requireStage(boolean accepted, ResourceLocation stage) throws CommandSyntaxException {
        if (!accepted) {
            throw new SimpleCommandExceptionType(
                    Component.translatable("commands.chapters.error.unknown_stage", stage.toString())
            ).create();
        }
    }
}
