package com.gabinx.chapters.command;

import com.gabinx.chapters.message.UnknownGrants;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** The {@code <stage>} of a subcommand, completed with the defined stages. */
final class StageArgument {
    private static final String NAME = "stage";

    private StageArgument() {
    }

    static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> stage() {
        return Commands.argument(NAME, ResourceLocationArgument.id())
                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(StageManager.get().stageIds(), builder));
    }

    static ResourceLocation get(CommandContext<CommandSourceStack> ctx) {
        return ResourceLocationArgument.getId(ctx, NAME);
    }

    /** Fails the command unless the stage is accepted, with the id that was probably meant. */
    static void require(boolean accepted, ResourceLocation stage) throws CommandSyntaxException {
        if (!accepted) {
            Component message = UnknownGrants.meant(stage)
                    .map(meant -> Component.translatable(
                            "commands.chapters.error.unknown_stage_meant", stage.toString(), meant.toString()))
                    .orElseGet(() -> Component.translatable("commands.chapters.error.unknown_stage", stage.toString()));
            throw new SimpleCommandExceptionType(message).create();
        }
    }
}
