package com.gabinx.chapters.command;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.authoring.GeneratedPack;
import com.gabinx.chapters.authoring.StageDrafts;
import com.gabinx.chapters.logic.ContentEntry;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.EntryOptions;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageGrants;
import com.gabinx.chapters.logic.StageGrants.Trigger;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.Reader;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * {@code /chapters stage}: writes a stage file from inside the game. {@code create} or {@code open} chooses the stage,
 * the others change it, and nothing is locked before {@code save}.
 */
final class StageEditCommand {
    /** In place of an entry: the whole stage. */
    private static final String WHOLE_STAGE = "*";
    /** The chat keeps 100 lines. */
    private static final int MAX_ENTRIES = 60;

    private StageEditCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> stage() {
        return Commands.literal("stage").requires(ChaptersCommand.OPERATOR)
                .then(Commands.literal("create")
                        .then(Commands.argument("id", ResourceLocationArgument.id())
                                .executes(ctx -> create(ctx, false))
                                .then(Commands.literal("force").executes(ctx -> create(ctx, true)))))
                .then(Commands.literal("open")
                        .then(StageArgument.stage().executes(StageEditCommand::open)))
                .then(StageAddCommand.add())
                .then(Commands.literal("remove")
                        .then(Commands.argument("entry", StringArgumentType.greedyString())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(entriesOf(ctx.getSource()), builder))
                                .executes(StageEditCommand::remove)))
                .then(Commands.literal("flag")
                        .then(Commands.argument("entry flag on|off", StringArgumentType.greedyString())
                                .suggests(StageEditCommand::suggestFlag)
                                .executes(StageEditCommand::flag)))
                .then(Commands.literal("requires")
                        .then(Commands.literal("add").then(StageArgument.stage().executes(ctx -> require(ctx, true))))
                        .then(Commands.literal("remove").then(StageArgument.stage().executes(ctx -> require(ctx, false)))))
                .then(grantedBy())
                .then(Commands.literal("global")
                        .then(Commands.literal("on").executes(ctx -> global(ctx.getSource(), true)))
                        .then(Commands.literal("off").executes(ctx -> global(ctx.getSource(), false))))
                .then(Commands.literal("name")
                        .then(Commands.argument("name", StringArgumentType.greedyString()).executes(StageEditCommand::name)))
                .then(Commands.literal("show").executes(ctx -> show(ctx.getSource())))
                .then(Commands.literal("save")
                        .executes(ctx -> save(ctx.getSource(), false))
                        .then(Commands.literal("force").executes(ctx -> save(ctx.getSource(), true))))
                .then(Commands.literal("discard").executes(ctx -> discard(ctx.getSource())));
    }

    /** {@code granted-by add|remove advancements|kills|dimensions|items <entry>}. */
    private static LiteralArgumentBuilder<CommandSourceStack> grantedBy() {
        LiteralArgumentBuilder<CommandSourceStack> grantedBy = Commands.literal("granted-by");
        for (boolean gives : new boolean[] {true, false}) {
            LiteralArgumentBuilder<CommandSourceStack> change = Commands.literal(gives ? "add" : "remove");
            for (Trigger trigger : Trigger.values()) {
                change.then(Commands.literal(trigger.key()).then(EntryArgument.of(trigger)
                        .executes(ctx -> grant(ctx, trigger, EntryArgument.get(ctx), gives))));
            }
            grantedBy.then(change);
        }
        return grantedBy;
    }

    static CommandSyntaxException error(String key, Object... args) {
        return new SimpleCommandExceptionType(Component.translatable(key, args)).create();
    }

    /** The file that the commands of this operator change. */
    static StageFile openedBy(CommandSourceStack source) throws CommandSyntaxException {
        return StageDrafts.get().get(opened(source)).orElseThrow();
    }

    private static ResourceLocation opened(CommandSourceStack source) throws CommandSyntaxException {
        ResourceLocation stage = StageDrafts.get().openedBy(nameOf(source));
        if (stage == null) {
            throw error("commands.chapters.edit.none_open");
        }
        return stage;
    }

    private static String nameOf(CommandSourceStack source) {
        return source.getEntity() == null ? source.getTextName() : source.getEntity().getStringUUID();
    }

    private static int create(CommandContext<CommandSourceStack> ctx, boolean force) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ResourceLocation stage = ResourceLocationArgument.getId(ctx, "id");
        if (stage.getNamespace().equals("minecraft")) {
            throw error("commands.chapters.edit.namespace", stage.getPath());
        }
        StageDrafts drafts = StageDrafts.get();
        if (drafts.get(stage).isPresent() || inPack(source, stage)) {
            throw error("commands.chapters.edit.exists", stage.toString());
        }
        StageBook book = StageManager.get().book();
        refuseScripted(book, stage);
        StageFile file = new StageFile();
        boolean copied = book.getDatapack(stage).isPresent();
        if (copied) {
            if (!force) {
                throw error("commands.chapters.edit.other_file", stage.toString());
            }
            file = copyOf(source, stage);
        }
        drafts.open(nameOf(source), stage, file);
        source.sendSuccess(() -> Component.translatable(
                copied ? "commands.chapters.edit.copied" : "commands.chapters.edit.created", stage.toString()), false);
        return 1;
    }

    /** A script wins over a file with the same id, so the file would do nothing. */
    private static void refuseScripted(StageBook book, ResourceLocation stage) throws CommandSyntaxException {
        if (book.get(stage).isPresent() && !book.get(stage).equals(book.getDatapack(stage))) {
            throw error("commands.chapters.edit.scripted", stage.toString());
        }
    }

    private static boolean inPack(CommandSourceStack source, ResourceLocation stage) throws CommandSyntaxException {
        try {
            return GeneratedPack.of(source.getServer()).has(stage);
        } catch (IllegalArgumentException e) {
            throw error("commands.chapters.edit.bad_id", stage.toString());
        }
    }

    /** The file of another datapack, to continue from. */
    private static StageFile copyOf(CommandSourceStack source, ResourceLocation stage) throws CommandSyntaxException {
        Optional<Resource> file = source.getServer().getResourceManager()
                .getResource(stage.withPath(path -> "chapters/stages/" + path + ".json"));
        if (file.isPresent()) {
            try (Reader reader = file.get().openAsReader()) {
                if (JsonParser.parseReader(reader) instanceof JsonObject json) {
                    return StageFile.of(json);
                }
            } catch (IOException | JsonParseException e) {
                throw unreadable(stage, e);
            }
        }
        throw error("commands.chapters.edit.unreadable", stage.toString());
    }

    private static CommandSyntaxException unreadable(ResourceLocation stage, Exception e) {
        Chapters.LOGGER.error("Could not read the file of stage {}", stage, e);
        return error("commands.chapters.edit.unreadable", stage.toString());
    }

    private static int open(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ResourceLocation stage = StageArgument.get(ctx);
        StageDrafts drafts = StageDrafts.get();
        // Without changes to lose, the file on the disk counts: somebody may have edited it.
        Optional<StageFile> file = drafts.isUnsaved(stage) ? drafts.get(stage) : Optional.empty();
        boolean read = file.isEmpty() && inPack(source, stage);
        if (read) {
            try {
                file = GeneratedPack.of(source.getServer()).read(stage);
            } catch (IOException | JsonParseException e) {
                throw unreadable(stage, e);
            }
        }
        if (file.isEmpty()) {
            StageArgument.require(StageManager.get().get(stage).isPresent(), stage);
            refuseScripted(StageManager.get().book(), stage);
            throw error("commands.chapters.edit.other_file", stage.toString());
        }
        drafts.open(nameOf(source), stage, file.get());
        if (read) {
            drafts.markSaved(stage);
        }
        source.sendSuccess(() -> Component.translatable("commands.chapters.edit.opened", stage.toString()), false);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String entry = StringArgumentType.getString(ctx, "entry").trim();
        int removed = openedBy(ctx.getSource()).remove(entry);
        if (removed == 0) {
            throw error("commands.chapters.edit.no_entry", entry);
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.chapters.edit.removed", entry), false);
        return removed;
    }

    private static int flag(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        StageFile file = openedBy(ctx.getSource());
        String[] words = StringArgumentType.getString(ctx, "entry flag on|off").trim().split("\\s+");
        if (words.length == 3 && words[1].equals(EntryOptions.LOOT_REPLACEMENT)) {
            return replaceLoot(ctx.getSource(), file, words[0], words[2]);
        }
        if (words.length != 3 || !words[2].equals("on") && !words[2].equals("off")) {
            throw error("commands.chapters.edit.flag_usage");
        }
        Restriction flag = Arrays.stream(Restriction.values())
                .filter(restriction -> restriction.keys().contains(words[1]))
                .findFirst().orElseThrow(() -> error("commands.chapters.edit.no_flag", words[1]));
        boolean on = words[2].equals("on");
        if (words[0].equals(WHOLE_STAGE)) {
            file.flagStage(flag, on);
        } else if (file.flag(words[0], flag, on) == 0) {
            throw error("commands.chapters.edit.no_entry", words[0]);
        }
        ctx.getSource().sendSuccess(
                () -> Component.translatable("commands.chapters.edit.flagged", words[0], flag.key(), words[2]), false);
        return 1;
    }

    private static int replaceLoot(CommandSourceStack source, StageFile file, String entry, String written)
            throws CommandSyntaxException {
        ResourceLocation item = written.equals("off") ? null : ResourceLocation.tryParse(written);
        if (item == null ? !written.equals("off") : !BuiltInRegistries.ITEM.containsKey(item)) {
            throw error("commands.chapters.edit.replacement_usage");
        }
        if (entry.equals(WHOLE_STAGE)) {
            file.lootReplacementOfStage(item);
        } else if (file.lootReplacement(entry, item) == 0) {
            throw error("commands.chapters.edit.no_entry", entry);
        }
        source.sendSuccess(() -> item == null
                ? Component.translatable("commands.chapters.edit.no_replacement", entry)
                : Component.translatable("commands.chapters.edit.replacement", entry, item.toString()), false);
        return 1;
    }

    /** The three words of one text argument, one after the other. */
    private static CompletableFuture<Suggestions> suggestFlag(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        String typed = builder.getRemaining();
        String[] typedWords = typed.split(" ", -1);
        int words = typedWords.length;
        SuggestionsBuilder word = builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1);
        if (words == 3 && typedWords[1].equals(EntryOptions.LOOT_REPLACEMENT)) {
            word.suggest("off");
            return EntryArgument.suggestIds(ContentKind.ITEM, word);
        }
        return SharedSuggestionProvider.suggest(switch (words) {
            case 1 -> Stream.concat(Stream.of(WHOLE_STAGE), entriesOf(ctx.getSource()));
            case 2 -> Stream.concat(
                    Arrays.stream(Restriction.values()).map(Restriction::key), Stream.of(EntryOptions.LOOT_REPLACEMENT));
            case 3 -> Stream.of("on", "off");
            default -> Stream.<String>empty();
        }, word);
    }

    private static Stream<String> entriesOf(CommandSourceStack source) {
        ResourceLocation stage = StageDrafts.get().openedBy(nameOf(source));
        return stage == null ? Stream.empty() : StageDrafts.get().get(stage).stream()
                .flatMap(file -> file.entries().stream()).map(StageFile.Entry::script).distinct();
    }

    private static int require(CommandContext<CommandSourceStack> ctx, boolean required) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        StageFile file = openedBy(source);
        ResourceLocation other = StageArgument.get(ctx);
        if (other.equals(opened(source))) {
            throw error("commands.chapters.edit.requires_itself");
        }
        if (required) {
            StageArgument.require(
                    StageManager.get().stageIds().contains(other) || StageDrafts.get().get(other).isPresent(), other);
        }
        if (!file.require(other, required)) {
            throw error(required ? "commands.chapters.edit.already" : "commands.chapters.edit.no_entry", other.toString());
        }
        source.sendSuccess(() -> Component.translatable(
                required ? "commands.chapters.edit.added" : "commands.chapters.edit.removed", other.toString()), false);
        return 1;
    }

    private static int grant(CommandContext<CommandSourceStack> ctx, Trigger trigger, String text, boolean gives)
            throws CommandSyntaxException {
        StageFile file = openedBy(ctx.getSource());
        ContentEntry entry = trigger.entry(text);
        if (entry == null) {
            throw error("commands.chapters.edit.bad_grant", text);
        }
        String shown = trigger.key() + " " + entry.text();
        if (!file.grant(trigger, text, gives)) {
            throw error(gives ? "commands.chapters.edit.already" : "commands.chapters.edit.no_entry", shown);
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                gives ? "commands.chapters.edit.added" : "commands.chapters.edit.removed", shown), false);
        return 1;
    }

    private static int global(CommandSourceStack source, boolean global) throws CommandSyntaxException {
        openedBy(source).global(global);
        source.sendSuccess(() -> Component.translatable(
                global ? "commands.chapters.edit.global" : "commands.chapters.edit.not_global"), false);
        return 1;
    }

    private static int name(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "name").trim();
        openedBy(ctx.getSource()).name(name);
        ctx.getSource().sendSuccess(() -> Component.translatable("commands.chapters.edit.named", name), false);
        return 1;
    }

    private static int show(CommandSourceStack source) throws CommandSyntaxException {
        StageFile file = openedBy(source);
        String stage = opened(source).toString();
        List<StageFile.Entry> entries = file.entries();
        String title = StageDrafts.get().isUnsaved(opened(source))
                ? "commands.chapters.edit.show_unsaved" : "commands.chapters.edit.show";
        source.sendSuccess(() -> Component.translatable(title, stage, entries.size())
                .withStyle(style -> style.withClickEvent(
                        new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, file.text()))), false);
        JsonObject json = file.json();
        json.keySet().stream()
                .filter(key -> List.of("name", "hidden", StageDefinition.GLOBAL, StageDefinition.REQUIRES, StageGrants.KEY, "restrictions")
                        .contains(key))
                .forEach(key -> source.sendSuccess(() -> Component.literal("  " + key + ": " + json.get(key)), false));
        for (StageFile.Entry entry : entries.subList(0, Math.min(entries.size(), MAX_ENTRIES))) {
            String options = entry.options().isEmpty() ? "" : " " + entry.options();
            source.sendSuccess(() -> Component.literal("- " + entry.script() + options).withStyle(style -> style.withClickEvent(
                    new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/chapters stage remove " + entry.script()))), false);
        }
        if (entries.size() > MAX_ENTRIES) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.chapters.problems.more", entries.size() - MAX_ENTRIES), false);
        }
        return entries.size();
    }

    private static int save(CommandSourceStack source, boolean force) throws CommandSyntaxException {
        ResourceLocation stage = opened(source);
        StageFile file = openedBy(source);
        GeneratedPack pack = GeneratedPack.of(source.getServer());
        refuseScripted(StageManager.get().book(), stage);
        try {
            if (!force && pack.isEditedByHand(stage)) {
                throw error("commands.chapters.edit.edited_by_hand", stage.toString());
            }
            String path = pack.shown(pack.write(stage, file));
            GeneratedPack.enable(source.getServer());
            StageProblems problems = StageManager.get().updateFiles(Map.of(stage, file.json()));
            StageDrafts.get().markSaved(stage);
            source.sendSuccess(() -> Component.translatable("commands.chapters.edit.saved", stage.toString(), path), true);
            problems.lines().forEach(line -> source.sendFailure(Component.literal(line)));
            return 1;
        } catch (IOException | JsonParseException e) {
            Chapters.LOGGER.error("Could not write the file of stage {}", stage, e);
            throw error("commands.chapters.edit.not_written", stage.toString());
        }
    }

    private static int discard(CommandSourceStack source) throws CommandSyntaxException {
        ResourceLocation stage = opened(source);
        StageDrafts.get().drop(stage);
        source.sendSuccess(() -> Component.translatable("commands.chapters.edit.discarded", stage.toString()), false);
        return 1;
    }
}
