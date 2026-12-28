package com.gabinx.chapters.command;

import com.gabinx.chapters.logic.ContentCatalog;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * One entry of a stage as an argument: an id, {@code #tag}, {@code @mod}, or one of them after a {@code !}. It is a text
 * that takes the rest of the command, because an argument type of our own would have to be known to every client.
 */
final class EntryArgument {
    private static final String NAME = "entry";
    /** The chat shows ten. All the items of a large pack would be sent again with each letter. */
    private static final int MAX_SUGGESTIONS = 200;

    private EntryArgument() {
    }

    static RequiredArgumentBuilder<CommandSourceStack, String> of(ContentKind kind) {
        return Commands.argument(NAME, StringArgumentType.greedyString())
                .suggests((ctx, builder) -> suggest(kind, builder));
    }

    static String get(CommandContext<CommandSourceStack> ctx) {
        return StringArgumentType.getString(ctx, NAME).trim();
    }

    private static CompletableFuture<Suggestions> suggest(ContentKind kind, SuggestionsBuilder builder) {
        String typed = builder.getRemaining();
        String not = typed.startsWith("!") ? "!" : "";
        String entry = typed.substring(not.length());
        ContentCatalog catalog = StageManager.get().book().catalog();
        if (!kind.hasGroups()) {
            offer(builder, "", typed, catalog.ids(kind));
        } else if (entry.startsWith("#")) {
            offer(builder, not + "#", entry.substring(1), catalog.tags(kind));
        } else if (entry.startsWith("@")) {
            String mod = entry.substring(1).toLowerCase(Locale.ROOT);
            catalog.ids(kind).map(ResourceLocation::getNamespace).distinct().filter(name -> name.startsWith(mod))
                    .sorted().limit(MAX_SUGGESTIONS).forEach(name -> builder.suggest(not + "@" + name));
        } else {
            offer(builder, not, entry, catalog.ids(kind));
            if (entry.isEmpty()) {
                builder.suggest(not + "#").suggest(not + "@");
            }
        }
        return builder.buildFuture();
    }

    /** As the game does for its own ids: the namespace {@code minecraft} can be left out. */
    private static void offer(SuggestionsBuilder builder, String before, String typed, Stream<ResourceLocation> ids) {
        String start = typed.toLowerCase(Locale.ROOT);
        ids.filter(id -> id.toString().startsWith(start)
                        || start.indexOf(':') < 0 && id.getNamespace().equals("minecraft") && id.getPath().startsWith(start))
                .sorted().limit(MAX_SUGGESTIONS).forEach(id -> builder.suggest(before + id));
    }
}
