package com.gabinx.chapters.api.extension;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * Whose stages count for a player, and who else a change of them reaches. Without any other mod, each player has their
 * own. The bridge to FTB Teams is one of these, and a mod with other teams can register another one.
 * <p>
 * {@link #view(ServerPlayer)} runs on every lock check of content that some stage lists: it must neither copy nor parse.
 */
public interface StageOwnership {
    /** Read-only stages of the player. The set may be shared or reflect later changes, so callers must not keep it. */
    Set<ResourceLocation> view(ServerPlayer player);

    /**
     * Same for a player who may be offline.
     *
     * @return {@code null} when their stages are not known, which must never lock anything
     */
    @Nullable
    Set<ResourceLocation> view(MinecraftServer server, UUID playerId);

    default boolean has(ServerPlayer player, ResourceLocation stage) {
        return view(player).contains(stage);
    }

    /** @return {@code true} if the stage was not there before */
    boolean add(ServerPlayer player, ResourceLocation stage);

    /** @return {@code true} if the player had the stage */
    boolean remove(ServerPlayer player, ResourceLocation stage);

    /** @return members of the team with this id, or {@code null} when there is none */
    @Nullable
    Set<UUID> teamMembers(UUID teamId);

    /** Read-only stages of the team with this id, empty when there is none. */
    default Set<ResourceLocation> teamStages(UUID teamId) {
        return Set.of();
    }

    /**
     * Call it only when {@link #teamMembers} found the team.
     *
     * @return {@code true} if the stage was not there before
     */
    boolean addToTeam(UUID teamId, ResourceLocation stage);

    /**
     * Read-only stages of a player who is away, when they are kept where {@link #changeAway} can reach them.
     *
     * @return {@code null} when only the file of the player has them
     */
    @Nullable
    default Set<ResourceLocation> storedAway(UUID playerId) {
        return null;
    }

    /** Call it only when {@link #storedAway} found the stages. {@link #add} or {@link #remove} for a player who is away. */
    default void changeAway(UUID playerId, ResourceLocation stage, boolean add) {
        throw new UnsupportedOperationException();
    }

    /**
     * Whether {@link #add} and {@link #remove} already bring the change to every player concerned, through
     * {@link com.gabinx.chapters.api.ChaptersExtensions#publishChanges}. Telling this player again would refresh their client twice.
     */
    boolean publishesChanges(ServerPlayer player);

    /** Whether {@code playerId}, who may be offline, has the same stages as this player: themselves or a team mate. */
    boolean sharesStages(ServerPlayer player, UUID playerId);

    /** Whether the player's stages are those of a party, so a change reaches its other members. */
    boolean isSharedWithParty(ServerPlayer player);
}
