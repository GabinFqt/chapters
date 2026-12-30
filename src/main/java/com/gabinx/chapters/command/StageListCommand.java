package com.gabinx.chapters.command;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.logic.ContentEntry;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageGrants;
import com.gabinx.chapters.logic.StageGroups;
import com.gabinx.chapters.logic.VariantLock;
import com.gabinx.chapters.message.StageNames;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.ServerStages;
import com.gabinx.chapters.stage.StageManager;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** {@code /chapters list}, {@code list <player>} and {@code info <stage>}. */
final class StageListCommand {
    /** The chat keeps 100 lines. */
    private static final int MAX_STAGES = 50;
    private static final int MAX_PLAYERS = 20;
    private static final int MAX_WAYS = 10;

    private StageListCommand() {
    }

    static LiteralArgumentBuilder<CommandSourceStack> list() {
        return Commands.literal("list").requires(ChaptersCommand.OPERATOR)
                .executes(ctx -> listStages(ctx.getSource()))
                .then(Commands.literal(StageChangeCommand.SERVER).executes(ctx -> listOfServer(ctx.getSource())))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(ctx -> listOf(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))));
    }

    static LiteralArgumentBuilder<CommandSourceStack> info() {
        return Commands.literal("info").requires(ChaptersCommand.OPERATOR)
                .then(StageArgument.stage().executes(ctx -> describe(ctx.getSource(), StageArgument.get(ctx))));
    }

    private static int listOf(CommandSourceStack source, ServerPlayer player) {
        Set<ResourceLocation> values = ChaptersAPI.getStages(player);
        String joined = joined(values);
        source.sendSuccess(
                () -> Component.translatable("commands.chapters.list.header", player.getGameProfile().getName(), joined),
                false);
        return values.size();
    }

    private static int listOfServer(CommandSourceStack source) {
        String joined = joined(ServerStages.view());
        source.sendSuccess(() -> Component.translatable("commands.chapters.list.server", joined), false);
        return ServerStages.view().size();
    }

    private static String joined(Set<ResourceLocation> stages) {
        return stages.isEmpty() ? "-" : stages.stream().map(ResourceLocation::toString).collect(Collectors.joining(", "));
    }

    private static int listStages(CommandSourceStack source) {
        List<ResourceLocation> stages = StageManager.get().stageIds().stream().sorted().toList();
        Map<ResourceLocation, Integer> owners = new HashMap<>();
        for (ServerPlayer player : source.getServer().getPlayerList().getPlayers()) {
            EffectiveStages.view(player).forEach(stage -> owners.merge(stage, 1, Integer::sum));
        }
        source.sendSuccess(() -> Component.translatable("commands.chapters.list.stages", stages.size()), false);
        for (ResourceLocation stage : stages.subList(0, Math.min(stages.size(), MAX_STAGES))) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.chapters.list.stage", named(stage), owners.getOrDefault(stage, 0)), false);
        }
        if (stages.size() > MAX_STAGES) {
            source.sendSuccess(
                    () -> Component.translatable("commands.chapters.list.more", stages.size() - MAX_STAGES), false);
        }
        return stages.size();
    }

    /** Name and id. A click asks for more. */
    static MutableComponent named(ResourceLocation stage) {
        //? if <26 {
        return Component.translatable("commands.chapters.stage", StageNames.of(stage), stage.toString())
                .withStyle(style -> style
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/chapters info " + stage))
                        .withHoverEvent(new HoverEvent(
                                HoverEvent.Action.SHOW_TEXT, Component.translatable("commands.chapters.stage.click"))));
        //?} else {
        /*return Component.translatable("commands.chapters.stage", StageNames.of(stage), stage.toString())
                .withStyle(style -> style
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/chapters info " + stage))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("commands.chapters.stage.click"))));
        *///?}
    }

    private static int describe(CommandSourceStack source, ResourceLocation stage) throws CommandSyntaxException {
        StageBook book = StageManager.get().book();
        StageDefinition definition = book.get(stage).orElse(null);
        StageArgument.require(definition != null, stage);
        boolean fromFile = book.getDatapack(stage).orElse(null) == definition;
        source.sendSuccess(() -> Component.translatable(
                definition.display().hidden() ? "commands.chapters.info.header_hidden" : "commands.chapters.info.header",
                StageNames.of(stage), stage.toString()), false);
        source.sendSuccess(() -> fromFile
                ? Component.translatable("commands.chapters.info.file",
                        "data/" + stage.getNamespace() + "/chapters/stages/" + stage.getPath() + ".json")
                : Component.translatable("commands.chapters.info.script"), false);
        if (!definition.requires().isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.chapters.info.requires", listed(definition.requires())), false);
        }
        if (!definition.grants().isEmpty()) {
            String ways = ways(definition.grants());
            source.sendSuccess(() -> Component.translatable("commands.chapters.info.granted_by", ways), false);
        }
        if (definition.global()) {
            source.sendSuccess(() -> Component.translatable(ServerStages.view().contains(stage)
                    ? "commands.chapters.info.global_owned" : "commands.chapters.info.global"), false);
        }
        String counts = countsByKind(book, stage);
        source.sendSuccess(() -> counts.isEmpty()
                ? Component.translatable("commands.chapters.info.empty")
                : Component.translatable("commands.chapters.info.locks", counts), false);
        long together = countTogether(book, stage);
        if (together > 0) {
            source.sendSuccess(() -> Component.translatable("commands.chapters.info.together", together), false);
        }
        List<ServerPlayer> owners = source.getServer().getPlayerList().getPlayers().stream()
                .filter(player -> ChaptersAPI.hasStage(player, stage))
                .toList();
        source.sendSuccess(() -> owners.isEmpty()
                ? Component.translatable("commands.chapters.info.nobody")
                : Component.translatable("commands.chapters.info.owners", owners.size(), names(owners)), false);
        return owners.size();
    }

    /** As written, such as {@code kills minecraft:wither, #c:bosses; items minecraft:nether_star}. */
    static String ways(StageGrants grants) {
        return grants.entries().entrySet().stream()
                .map(way -> way.getKey().key() + " " + way.getValue().stream()
                        .limit(MAX_WAYS).map(ContentEntry::text).collect(Collectors.joining(", "))
                        + (way.getValue().size() > MAX_WAYS ? ", ..." : ""))
                .collect(Collectors.joining("; "));
    }

    /** What the stage locks once its tags and mods are resolved, such as {@code items: 340, fluids: 2}. */
    private static String countsByKind(StageBook book, ResourceLocation stage) {
        List<String> counts = new ArrayList<>();
        for (ContentKind kind : ContentKind.values()) {
            long count = book.index().stages(kind).values().stream().filter(stages -> stages.contains(stage)).count();
            if (count > 0) {
                counts.add(kind.listKey() + ": " + count);
            }
        }
        long ofStacks = variantLocks(book, stage).count();
        if (ofStacks > 0) {
            counts.add("items by their components: " + ofStacks);
        }
        return String.join(", ", counts);
    }

    /** How much of it the stage opens only next to others. */
    private static long countTogether(StageBook book, ResourceLocation stage) {
        Stream<Set<ResourceLocation>> ofIds = Arrays.stream(ContentKind.values())
                .flatMap(kind -> book.index().groups(kind).values().stream());
        return Stream.concat(ofIds, variantLocks(book, stage).map(VariantLock::stages))
                .filter(stages -> stages instanceof StageGroups groups && !groups.with(stage).isEmpty())
                .count();
    }

    private static Stream<VariantLock> variantLocks(StageBook book, ResourceLocation stage) {
        return book.index().variants().values().stream()
                .flatMap(List::stream)
                .filter(lock -> lock.stages().contains(stage));
    }

    static Component listed(Set<ResourceLocation> stages) {
        return ComponentUtils.formatList(stages, StageListCommand::named);
    }

    private static Component names(List<ServerPlayer> players) {
        MutableComponent names = Component.empty();
        for (ServerPlayer player : players.subList(0, Math.min(players.size(), MAX_PLAYERS))) {
            String name = player.getGameProfile().getName();
            names.append(names.getSiblings().isEmpty() ? "" : ", ").append(EffectiveStages.isSharedWithParty(player)
                    ? Component.translatable("commands.chapters.info.through_party", name)
                    : Component.literal(name));
        }
        return players.size() > MAX_PLAYERS ? names.append(", ...") : names;
    }
}
