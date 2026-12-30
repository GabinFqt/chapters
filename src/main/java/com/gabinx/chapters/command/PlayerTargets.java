package com.gabinx.chapters.command;

import com.gabinx.chapters.stage.EffectiveStages;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

//? if <26 {
import com.mojang.authlib.GameProfile;
import net.minecraft.server.players.GameProfileCache;
import java.util.Optional;
//?} else {
/*import net.minecraft.server.players.NameAndId;
*///?}

/**
 * The {@code <player>} of a subcommand that also works for players who are away: a selector finds players who are online,
 * a name or a UUID anybody who has been on this server.
 */
//? if <26 {
record PlayerTargets(List<ServerPlayer> online, List<GameProfile> away) {
//?} else {
/*record PlayerTargets(List<ServerPlayer> online, List<NameAndId> away) {
*///?}
    private static final String NAME = "player";
    private static final String ID = "uuid";

    /**
     * Adds {@code <player> <stage>} and {@code <uuid> <stage>} to a subcommand. Two arguments, because the first one
     * refuses a UUID. The argument of the game for profiles takes all of them, and refuses {@code @s}.
     */
    static LiteralArgumentBuilder<CommandSourceStack> withStage(
            LiteralArgumentBuilder<CommandSourceStack> subcommand, Command<CommandSourceStack> command) {
        return subcommand
                .then(Commands.argument(NAME, EntityArgument.players()).then(StageArgument.stage().executes(command)))
                .then(Commands.argument(ID, UuidArgument.uuid()).then(StageArgument.stage().executes(command)));
    }

    static PlayerTargets get(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        MinecraftServer server = ctx.getSource().getServer();
        String name = typedName(ctx);
        if (name == null) {
            UUID id = UuidArgument.getUuid(ctx, ID);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            return player != null ? online(List.of(player)) : away(server, profileOf(server, id));
        }
        Collection<ServerPlayer> online = EntityArgument.getOptionalPlayers(ctx, NAME);
        // The list of known names comes second: it may ask Mojang about a name that it does not have.
        //? if <26 {
        return !online.isEmpty() || name.startsWith("@") || server.getProfileCache() == null
                ? online(online)
                : away(server, server.getProfileCache().get(name).orElse(null));
        //?} else {
        /*return !online.isEmpty() || name.startsWith("@")
                ? online(online)
                : away(server, server.getProfileCache().get(name).orElse(null));
        *///?}
    }

    private static PlayerTargets online(Collection<ServerPlayer> players) throws CommandSyntaxException {
        if (players.isEmpty()) {
            throw EntityArgument.NO_PLAYERS_FOUND.create();
        }
        return new PlayerTargets(List.copyOf(players), List.of());
    }

    /** A mistake in an id, or a name that nobody here has, must not wait for a login that never comes. */
    //? if <26 {
    private static PlayerTargets away(MinecraftServer server, @Nullable GameProfile player) throws CommandSyntaxException {
        if (player == null || !wasHere(server, player.getId())) {
    //?} else {
    /*private static PlayerTargets away(MinecraftServer server, @Nullable NameAndId player) throws CommandSyntaxException {
        if (player == null || !wasHere(server, player.id())) {
    *///?}
            throw EntityArgument.NO_PLAYERS_FOUND.create();
        }
        return new PlayerTargets(List.of(), List.of(player));
    }

    //? if <26 {
    private static GameProfile profileOf(MinecraftServer server, UUID id) {
        GameProfileCache known = server.getProfileCache();
        return (known == null ? Optional.<GameProfile>empty() : known.get(id)).orElseGet(() -> new GameProfile(id, id.toString()));
    //?} else {
    /*private static NameAndId profileOf(MinecraftServer server, UUID id) {
        return server.getProfileCache().get(id).orElseGet(() -> new NameAndId(id, id.toString()));
    *///?}
    }

    private static boolean wasHere(MinecraftServer server, UUID player) {
        return EffectiveStages.storedAway(player) != null
                || Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player + ".dat"));
    }

    /**
     * The argument only says whom it found online, so the name of somebody else has to be read from the command itself.
     *
     * @return {@code null} when a UUID was typed
     */
    @Nullable
    private static String typedName(CommandContext<CommandSourceStack> ctx) {
        for (ParsedCommandNode<CommandSourceStack> node : ctx.getNodes()) {
            if (node.getNode().getName().equals(NAME)) {
                return node.getRange().get(ctx.getInput());
            }
        }
        return null;
    }
}
