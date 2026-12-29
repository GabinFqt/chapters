package com.gabinx.chapters.command;

import com.gabinx.chapters.event.UnenforcedRecipes;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/** {@code /chapters problems}: {@link ProblemReport} in chat. A click on a line copies it, on the title everything. */
final class ProblemsCommand {
    /** Of each section. The copied report has all of them. */
    private static final int MAX_LINES = 8;

    private ProblemsCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> problems() {
        return Commands.literal("problems").requires(ChaptersCommand.OPERATOR).executes(ctx -> show(ctx.getSource()));
    }

    private static int show(CommandSourceStack source) {
        ProblemReport report = ProblemReport.read(source.getServer());
        if (report.count() == 0) {
            source.sendSuccess(() -> Component.translatable("commands.chapters.problems.none"), false);
            showUncounted(source);
            return 0;
        }
        source.sendSuccess(() -> copying(
                Component.translatable("commands.chapters.problems.header", report.count()).withStyle(ChatFormatting.RED),
                report.asText()), false);
        for (ProblemReport.Section section : report.sections()) {
            List<String> lines = section.lines();
            source.sendSuccess(
                    () -> Component.translatable("commands.chapters.problems." + section.key(), section.count())
                            .withStyle(ChatFormatting.GOLD),
                    false);
            for (String line : lines.subList(0, Math.min(lines.size(), MAX_LINES))) {
                source.sendSuccess(() -> copying(Component.literal("- " + line), line), false);
            }
            if (lines.size() > MAX_LINES) {
                source.sendSuccess(
                        () -> Component.translatable("commands.chapters.problems.more", lines.size() - MAX_LINES), false);
            }
        }
        showUncounted(source);
        return report.count();
    }

    /** Last and in gray: nothing is known to be wrong with them. */
    private static void showUncounted(CommandSourceStack source) {
        showInGray(source, "commands.chapters.problems.seen", UnenforcedRecipes.linesOfSeenMachines());
        showInGray(source, "commands.chapters.problems.open", OpenChoices.lines());
    }

    private static void showInGray(CommandSourceStack source, String title, List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        source.sendSuccess(() -> copying(Component.translatable(title).withStyle(ChatFormatting.GRAY), String.join("\n", lines)), false);
        for (String line : lines) {
            source.sendSuccess(() -> copying(Component.literal("- " + line).withStyle(ChatFormatting.GRAY), line), false);
        }
    }

    private static Component copying(MutableComponent line, String text) {
        return line.withStyle(style -> style
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, text))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.copy.click"))));
    }
}
