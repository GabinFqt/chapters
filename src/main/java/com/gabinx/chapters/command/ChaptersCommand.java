package com.gabinx.chapters.command;

import com.gabinx.chapters.ChaptersConfig;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

import java.util.function.Predicate;

/** {@code /chapters}. Each subcommand is in a class of this package. */
public final class ChaptersCommand {
    //? if <26 {
    static final Predicate<CommandSourceStack> OPERATOR = source -> source.hasPermission(2);
    //?} else {
    /*static final Predicate<CommandSourceStack> OPERATOR = Commands.hasPermission(Commands.LEVEL_GAMEMASTERS);
    *///?}

    private ChaptersCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("chapters")
                .requires(source -> OPERATOR.test(source) || ChaptersConfig.playersCanAskWhy())
                .then(StageChangeCommand.add())
                .then(StageChangeCommand.remove())
                .then(StageChangeCommand.check())
                .then(StageListCommand.list())
                .then(StageListCommand.info())
                .then(WhyCommand.why())
                .then(ProblemsCommand.problems())
                .then(StageEditCommand.stage())
                .then(ImportCommand.imports())
                .then(ReloadCommand.reload()));
    }
}
