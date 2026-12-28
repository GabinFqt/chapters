package com.gabinx.chapters.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.gabinx.chapters.Chapters;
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
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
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
                                            return change(ctx.getSource(), players, stage, true);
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
                                            return change(ctx.getSource(), players, stage, false);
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
                        .executes(ctx -> reload(ctx.getSource()))));
    }

    private static int reload(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        source.sendSuccess(() -> Component.translatable("commands.chapters.reload.started"), true);
        CompletableFuture<Void> reload = server.reloadResources(server.getPackRepository().getSelectedIds());
        reload.whenCompleteAsync((done, error) -> reportReload(source, error), server);
        // On the server thread the game waits for the reload, so the answer is known here.
        return reload.isCompletedExceptionally() ? 0 : 1;
    }

    private static void reportReload(CommandSourceStack source, @Nullable Throwable error) {
        if (error != null) {
            Chapters.LOGGER.error("/chapters reload failed", error);
            source.sendFailure(Component.translatable("commands.chapters.reload.failed"));
            return;
        }
        StageManager stages = StageManager.get();
        for (StageManager.SkippedFile skipped : stages.skippedFiles()) {
            source.sendFailure(Component.translatable(
                    skipped.keptStage() ? "commands.chapters.reload.kept" : "commands.chapters.reload.skipped",
                    skipped.file()));
        }
        int count = stages.stageIds().size();
        int problems = stages.problemCount() + stages.skippedFiles().size();
        source.sendSuccess(
                () -> problems == 0
                        ? Component.translatable("commands.chapters.reload.success", count)
                        : Component.translatable("commands.chapters.reload.problems", count, problems),
                true
        );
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
        for (ServerPlayer player : expected) {
            if (ChaptersAPI.hasStage(player, stage) == add) {
                changed++;
                source.sendSuccess(
                        () -> Component.translatable(
                                add ? "commands.chapters.add.success" : "commands.chapters.remove.success",
                                stage.toString(), player.getGameProfile().getName()),
                        true
                );
            }
        }
        if (changed == 0) {
            for (ServerPlayer player : players) {
                // A player who was expected to change did not: a StageEvent listener refused it.
                String key = expected.contains(player) ? "commands.chapters.error.refused"
                        : add ? "commands.chapters.add.already" : "commands.chapters.check.false";
                source.sendFailure(Component.translatable(key, player.getGameProfile().getName(), stage.toString()));
            }
        }
        return changed;
    }

    private static void requireStage(boolean accepted, ResourceLocation stage) throws CommandSyntaxException {
        if (!accepted) {
            throw new SimpleCommandExceptionType(
                    Component.translatable("commands.chapters.error.unknown_stage", stage.toString())
            ).create();
        }
    }
}
