package com.gabinx.chapters.api;

import com.gabinx.chapters.compat.ftb.EffectiveStages;
import com.gabinx.chapters.network.StageSync;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageChanges;
import com.gabinx.chapters.stage.StageDefinition;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Entry point for other mods. Everything here that is not deprecated, and {@code com.gabinx.chapters.api.event}, is
 * stable: it keeps its signature and meaning for the whole 1.x line. Any other package is internal and can change in
 * every release.
 * <p>
 * <b>Stages.</b> With FTB Teams and {@code syncWithFtbTeams}, a player's stages are those of their team, so adding one
 * to a party member adds it for the party. Call these methods on the server thread. They sync the clients and check
 * inventories and dimensions themselves. To react to changes, listen to
 * {@link com.gabinx.chapters.api.event.StageEvent}.
 * <p>
 * <b>Locks.</b> Content is locked for a player who owns none of the stages that list it. The {@code getStagesUnlocking*}
 * methods return those stages, any <i>one</i> of which unlocks the content, or an empty set when it is not locked for
 * this player. A restriction flag can still allow some uses of locked content. Each call is a hash lookup.
 * <p>
 * Lock queries that take a {@link Player} also work on the client, from the data the server sent. There they answer
 * for the local player, whichever player is passed. Dimension locks are not sent to clients. {@link ChaptersClientAPI}
 * asks the same without a player.
 */
public final class ChaptersAPI {
    private ChaptersAPI() {
    }

    /**
     * Adds a stage. The id does not have to be defined.
     *
     * @return {@code false} when the player already had it or a {@code StageEvent.Adding} listener refused it
     */
    public static boolean addStage(ServerPlayer player, ResourceLocation stageId) {
        return StageChanges.add(player, stageId);
    }

    /**
     * Adds a stage to an FTB team, even when none of its members is online.
     * <p>
     * {@code teamId} is the id of any FTB team. The personal team of a player has the id of that player, and keeps it
     * while they are in a party: to reach the party, pass the id of the party. Without FTB Teams, or with
     * {@code syncWithFtbTeams} off, {@code teamId} is the id of a player, who must be online.
     * <p>
     * Every online member whose stages change gets a {@code StageEvent.Added}. {@code StageEvent.Adding} is not posted
     * for a team, because the request names no player.
     *
     * @return {@link TeamStageResult#UNAVAILABLE} when nothing could be stored, so the caller can try again later
     */
    public static TeamStageResult addTeamStage(MinecraftServer server, UUID teamId, ResourceLocation stageId) {
        return StageChanges.addToTeam(server, teamId, stageId);
    }

    /**
     * Removes a stage.
     *
     * @return {@code false} when the player did not have it or a {@code StageEvent.Removing} listener refused it
     */
    public static boolean removeStage(ServerPlayer player, ResourceLocation stageId) {
        return StageChanges.remove(player, stageId);
    }

    public static boolean hasStage(ServerPlayer player, ResourceLocation stageId) {
        return EffectiveStages.has(player, stageId);
    }

    /** A copy of the player's stages. */
    public static Set<ResourceLocation> getStages(ServerPlayer player) {
        return EffectiveStages.of(player);
    }

    /** The definition from a datapack or KubeJS. {@link StageDefinition} itself is internal and may change. */
    public static Optional<StageDefinition> getDefinition(ResourceLocation stageId) {
        return StageManager.get().get(stageId);
    }

    /** Whether the item is locked. A filled bucket is also locked while its fluid is. */
    public static boolean isItemLocked(Player player, Item item) {
        return !getStagesUnlockingItem(player, item).isEmpty();
    }

    /**
     * Stages of which any one unlocks the item. For a filled bucket whose item and fluid are both locked, these are the
     * item's; once the player has one of them, the fluid's.
     */
    public static Set<ResourceLocation> getStagesUnlockingItem(Player player, Item item) {
        return LockResolver.stagesUnlockingItem(player, item);
    }

    public static boolean isFluidLocked(Player player, Fluid fluid) {
        return !getStagesUnlockingFluid(player, fluid).isEmpty();
    }

    /** Stages of which any one unlocks the fluid. The flowing and still forms count as the same fluid. */
    public static Set<ResourceLocation> getStagesUnlockingFluid(Player player, Fluid fluid) {
        return LockResolver.stagesUnlockingFluid(player, fluid);
    }

    /** Whether the recipe id itself is locked. Its output item is a separate question: {@link #isItemLocked}. */
    public static boolean isRecipeLocked(Player player, ResourceLocation recipeId) {
        return !getStagesUnlockingRecipe(player, recipeId).isEmpty();
    }

    /** Stages of which any one unlocks the recipe id. */
    public static Set<ResourceLocation> getStagesUnlockingRecipe(Player player, ResourceLocation recipeId) {
        return LockResolver.stagesUnlockingRecipe(player, recipeId);
    }

    /** Whether the dimension is locked. Server only. */
    public static boolean isDimensionLocked(ServerPlayer player, ResourceLocation dimensionId) {
        return !getStagesUnlockingDimension(player, dimensionId).isEmpty();
    }

    /** Stages of which any one unlocks the dimension. Server only. */
    public static Set<ResourceLocation> getStagesUnlockingDimension(ServerPlayer player, ResourceLocation dimensionId) {
        return LockResolver.stagesUnlockingDimension(player, dimensionId);
    }

    /** @deprecated internal; every change made through this class syncs itself */
    @Deprecated
    public static void syncAll(ServerPlayer player) {
        StageSync.sendAll(player);
    }

    /** @deprecated internal; every change made through this class syncs itself */
    @Deprecated
    public static void syncStages(ServerPlayer player) {
        StageSync.sendStages(player);
    }

    /** @deprecated internal; lock indices are sent at login and after each reload */
    @Deprecated
    public static void syncStageIndicesToPlayer(ServerPlayer player) {
        StageSync.sendIndices(player);
    }

    /** @deprecated internal; lock indices are sent at login and after each reload */
    @Deprecated
    public static void broadcastStageIndices() {
        StageSync.broadcastIndices();
    }
}
