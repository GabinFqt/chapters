package com.gabinx.chapters.command;

import com.gabinx.chapters.stage.EffectiveStages;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The {@code <player>} of a subcommand that also works for players who are away: a selector finds players who are online,
 * a name or a UUID anybody who has been on this server.
 */
record PlayerTargets(List<ServerPlayer> online, List<GameProfile> away) {
    private static final String NAME = "player";

    static RequiredArgumentBuilder<CommandSourceStack, GameProfileArgument.Result> players() {
        return Commands.argument(NAME, GameProfileArgument.gameProfile());
    }

    static PlayerTargets get(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        MinecraftServer server = ctx.getSource().getServer();
        String typed = typed(ctx);
        if (typed.startsWith("@")) {
            List<ServerPlayer> online = new ArrayList<>();
            for (GameProfile profile : GameProfileArgument.getGameProfiles(ctx, NAME)) {
                ServerPlayer player = server.getPlayerList().getPlayer(profile.getId());
                if (player != null) {
                    online.add(player);
                }
            }
            return new PlayerTargets(online, List.of());
        }
        // Before the list of known names, which may ask Mojang about a name that it does not have.
        UUID id = asId(typed);
        ServerPlayer player = id == null
                ? server.getPlayerList().getPlayerByName(typed)
                : server.getPlayerList().getPlayer(id);
        if (player != null) {
            return new PlayerTargets(List.of(player), List.of());
        }
        GameProfileCache known = server.getProfileCache();
        Optional<GameProfile> profile = known == null ? Optional.empty() : id == null ? known.get(typed) : known.get(id);
        GameProfile away = profile.orElse(id == null ? null : new GameProfile(id, typed));
        // A typing mistake in an id, or a name that nobody here has, must not wait for a login that never comes.
        if (away == null || !wasHere(server, away.getId())) {
            throw EntityArgument.NO_PLAYERS_FOUND.create();
        }
        return new PlayerTargets(List.of(), List.of(away));
    }

    private static boolean wasHere(MinecraftServer server, UUID player) {
        return EffectiveStages.storedAway(player) != null
                || Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player + ".dat"));
    }

    /** The argument only says which profile it found, so a UUID has to be read from the command itself. */
    private static String typed(CommandContext<CommandSourceStack> ctx) {
        for (ParsedCommandNode<CommandSourceStack> node : ctx.getNodes()) {
            if (node.getNode().getName().equals(NAME)) {
                return node.getRange().get(ctx.getInput());
            }
        }
        throw new IllegalStateException("no " + NAME + " in " + ctx.getInput());
    }

    @Nullable
    private static UUID asId(String typed) {
        try {
            // Shorter texts such as 1-1-1-1-1 are accepted too, and nobody has a name with a dash.
            return UUID.fromString(typed);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
