package com.gabinx.chapters.command;

import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.logic.StageCommandActions;
import com.gabinx.chapters.message.UnknownGrants;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.PendingChanges;
import com.gabinx.chapters.stage.ServerStages;
import com.gabinx.chapters.stage.StageChanges;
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

//? if <26 {
import com.mojang.authlib.GameProfile;
//?} else {
/*import net.minecraft.server.players.NameAndId;
*///?}

/** {@code /chapters add}, {@code remove} and {@code check}. */
final class StageChangeCommand {
    /** In place of a player: the stages that belong to everybody. No selector has this name. */
    static final String SERVER = "@server";

    private StageChangeCommand() {
    }

    private static int addToServer(CommandSourceStack source, ResourceLocation stage) throws CommandSyntaxException {
        StageArgument.require(StageCommandActions.canAdd(StageManager.get().stageIds(), stage), stage);
        if (!ServerStages.isGlobal(stage)) {
            throw StageEditCommand.error("commands.chapters.error.not_global", stage.toString());
        }
        switch (StageChanges.addToServer(source.getServer(), stage)) {
            case ADDED -> source.sendSuccess(
                    () -> Component.translatable("commands.chapters.add.server", stage.toString()), true);
            case ALREADY_PRESENT -> throw StageEditCommand.error("commands.chapters.add.server_already", stage.toString());
            case UNAVAILABLE -> {
                Set<ResourceLocation> missing = StageChanges.missingRequirements(stage, ServerStages.view());
                throw missing.isEmpty()
                        ? StageEditCommand.error("commands.chapters.error.server_refused", stage.toString())
                        : StageEditCommand.error(
                                "commands.chapters.error.server_requires", stage.toString(), StageListCommand.listed(missing));
            }
        }
        return 1;
    }

    /** Also a stage that is no longer global, or no longer defined. */
    private static int removeFromServer(CommandSourceStack source, ResourceLocation stage) throws CommandSyntaxException {
        if (!StageChanges.removeFromServer(source.getServer(), stage)) {
            throw StageEditCommand.error("commands.chapters.remove.server_missing", stage.toString());
        }
        source.sendSuccess(() -> Component.translatable("commands.chapters.remove.server", stage.toString()), true);
        return 1;
    }

    static LiteralArgumentBuilder<CommandSourceStack> add() {
        return PlayerTargets.withStage(Commands.literal("add").requires(ChaptersCommand.OPERATOR)
                .then(Commands.literal(SERVER).then(StageArgument.stage()
                        .executes(ctx -> addToServer(ctx.getSource(), StageArgument.get(ctx))))), ctx -> {
            PlayerTargets players = PlayerTargets.get(ctx);
            ResourceLocation stage = StageArgument.get(ctx);
            boolean accepted = StageCommandActions.canAdd(StageManager.get().stageIds(), stage);
            if (!accepted) {
                // A function or a command block tells nobody that its command failed.
                UnknownGrants.check("/chapters add, run by " + ctx.getSource().getTextName(), stage);
            }
            StageArgument.require(accepted, stage);
            return change(ctx.getSource(), players, stage, true);
        });
    }

    static LiteralArgumentBuilder<CommandSourceStack> remove() {
        return PlayerTargets.withStage(Commands.literal("remove").requires(ChaptersCommand.OPERATOR)
                .then(Commands.literal(SERVER).then(StageArgument.stage()
                        .executes(ctx -> removeFromServer(ctx.getSource(), StageArgument.get(ctx))))), ctx -> {
            PlayerTargets players = PlayerTargets.get(ctx);
            ResourceLocation stage = StageArgument.get(ctx);
            // Checked for all before the first change. One of them still having the stage is enough.
            boolean accepted = false;
            for (ServerPlayer player : players.online()) {
                accepted |= canRemove(ChaptersAPI.getStages(player), stage);
            }
            //? if <26 {
            for (GameProfile player : players.away()) {
                Set<ResourceLocation> stored = EffectiveStages.storedAway(player.getId());
            //?} else {
            /*for (NameAndId player : players.away()) {
                Set<ResourceLocation> stored = EffectiveStages.storedAway(player.id());
            *///?}
                accepted |= canRemove(stored == null ? Set.of() : stored, stage);
            }
            StageArgument.require(accepted, stage);
            return change(ctx.getSource(), players, stage, false);
        });
    }

    private static boolean canRemove(Set<ResourceLocation> owned, ResourceLocation stage) {
        return StageCommandActions.canRemove(StageManager.get().stageIds(), owned, stage);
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

    private static int change(CommandSourceStack source, PlayerTargets players, ResourceLocation stage, boolean add) {
        int changed = 0;
        //? if <26 {
        for (GameProfile player : players.away()) {
        //?} else {
        /*for (NameAndId player : players.away()) {
        *///?}
            changed += changeAway(source, player, stage, add) ? 1 : 0;
        }
        return players.online().isEmpty() ? changed : changed + change(source, players.online(), stage, add);
    }

    //? if <26 {
    private static boolean changeAway(CommandSourceStack source, GameProfile player, ResourceLocation stage, boolean add) {
        String name = player.getName();
        switch (StageChanges.changeAway(source.getServer(), player.getId(), stage, add)) {
    //?} else {
    /*private static boolean changeAway(CommandSourceStack source, NameAndId player, ResourceLocation stage, boolean add) {
        String name = player.name();
        switch (StageChanges.changeAway(source.getServer(), player.id(), stage, add)) {
    *///?}
            case CHANGED -> source.sendSuccess(() -> Component.translatable(
                    add ? "commands.chapters.add.success" : "commands.chapters.remove.success", stage.toString(), name), true);
            case AT_LOGIN -> source.sendSuccess(() -> Component.translatable(
                    add ? "commands.chapters.add.at_login" : "commands.chapters.remove.at_login", stage.toString(), name), true);
            case REFUSED -> {
                //? if <26 {
                Set<ResourceLocation> stored = EffectiveStages.storedAway(player.getId());
                //?} else {
                /*Set<ResourceLocation> stored = EffectiveStages.storedAway(player.id());
                *///?}
                Set<ResourceLocation> missing =
                        StageChanges.missingRequirements(stage, stored == null ? ServerStages.view() : stored);
                source.sendFailure(missing.isEmpty()
                        ? Component.translatable("commands.chapters.error.refused", name, stage.toString())
                        : Component.translatable("commands.chapters.error.requires", name, stage.toString(),
                                StageListCommand.listed(missing)));
                return false;
            }
            case UNCHANGED -> {
                source.sendFailure(Component.translatable(
                        add ? "commands.chapters.add.already" : "commands.chapters.check.false", name, stage.toString()));
                return false;
            }
        }
        return true;
    }

    /** Adds or removes the stage for every player, and fails only when that changed nothing for any of them. */
    private static int change(
            CommandSourceStack source, Collection<ServerPlayer> players, ResourceLocation stage, boolean add) {
        // Read before the first change: it reaches a whole party, whose other members would then look unchanged.
        List<ServerPlayer> expected = players.stream()
                .filter(player -> ChaptersAPI.hasStage(player, stage) != add)
                .toList();
        int changed = 0;
        for (ServerPlayer player : players) {
            if (add) {
                ChaptersAPI.addStage(player, stage);
            } else if (!expected.contains(player) && PendingChanges.forget(player, stage)) {
                changed++;
                source.sendSuccess(() -> Component.translatable(
                        "commands.chapters.remove.not_waiting", stage.toString(), player.getGameProfile().getName()), true);
            } else {
                ChaptersAPI.removeStage(player, stage);
            }
        }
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
