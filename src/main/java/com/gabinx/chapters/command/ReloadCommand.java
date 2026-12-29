package com.gabinx.chapters.command;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.CompletableFuture;

/** {@code /chapters reload}. */
final class ReloadCommand {
    private ReloadCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> reload() {
        return Commands.literal("reload").requires(ChaptersCommand.OPERATOR).executes(ctx -> start(ctx.getSource()));
    }

    private static int start(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        source.sendSuccess(() -> Component.translatable("commands.chapters.reload.started"), true);
        CompletableFuture<Void> reload = server.reloadResources(server.getPackRepository().getSelectedIds());
        reload.whenCompleteAsync((done, error) -> report(source, error), server);
        // On the server thread the game waits for the reload, so the answer is known here.
        return reload.isCompletedExceptionally() ? 0 : 1;
    }

    private static void report(CommandSourceStack source, @Nullable Throwable error) {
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
        int problems = stages.problemCount() + stages.skippedFiles().size() + stages.scriptErrors().size()
                + stages.unreadableStages().size();
        source.sendSuccess(
                () -> problems == 0
                        ? Component.translatable("commands.chapters.reload.success", count)
                        : Component.translatable("commands.chapters.reload.problems", count, problems)
                                .withStyle(style -> style.withClickEvent(
                                        new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/chapters problems"))),
                true);
    }
}
