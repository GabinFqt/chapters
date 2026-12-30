package com.gabinx.chapters.api;

import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerStages;
import com.gabinx.chapters.stage.StageChanges;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import java.util.Collections;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Entry point for other mods. This package and those in it, {@code api.event} and {@code api.extension}, are stable:
 * they keep their signatures and meaning until the next major version. Any other package is internal and can change in every
 * release.
 * <p>
 * <b>Stages.</b> With FTB Teams and {@code syncWithFtbTeams}, a player's stages are those of their team, so adding one
 * to a party member adds it for the party. Call these methods on the server thread. They sync the clients and check
 * inventories and dimensions themselves. To react to changes, listen to
 * {@link com.gabinx.chapters.api.event.StageEvent}.
 * <p>
 * <b>Locks.</b> Content is locked for a player who owns none of the stages that list it. The {@code getStagesUnlocking*}
 * methods return those stages, any <i>one</i> of which unlocks the content, or an empty set when it is not locked for
 * this player. When a stage opens the content only {@code withStages}, they return the stages of these groups that the
 * player still lacks. A restriction flag can still allow some uses of locked content. Each call is a hash lookup.
 * <p>
 * <b>More.</b> {@link LockKind} asks about any kind of content by id and adds new kinds, and {@link MachineGate} is for
 * machines that craft. {@link ChaptersExtensions} takes teams, slots and stages from another mod.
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
     * @return {@code false} when the player already had it, when it {@code requires} a stage that the player lacks (see
     *         {@link #getMissingRequirements}), or when a {@code StageEvent.Adding} listener refused it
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
     * Every online member whose stages change gets a {@code StageEvent.Added}. {@code StageEvent.Adding} is posted for
     * each online member first, and {@code OfflineStageAddingEvent} when there is none.
     *
     * @return {@link TeamStageResult#UNAVAILABLE} when nothing could be stored, so the caller can try again later. Also
     *         when the stage {@code requires} one that the team lacks, or a listener refused it
     */
    public static TeamStageResult addTeamStage(MinecraftServer server, UUID teamId, ResourceLocation stageId) {
        return StageChanges.addToTeam(server, teamId, stageId);
    }

    /**
     * Gives a stage marked {@code global} to the server, so that every player has it, and those who come later.
     * {@link #addStage} does the same for such a stage, with the stages of that player for what it {@code requires}. Here
     * only stages of the server count for that. {@code OfflineStageAddingEvent} is posted first, without an owner, because
     * the request names no player.
     *
     * @return {@link TeamStageResult#UNAVAILABLE} when the stage is not {@code global}, {@code requires} one that the
     *         server lacks, or a listener refused it
     */
    public static TeamStageResult addServerStage(MinecraftServer server, ResourceLocation stageId) {
        return StageChanges.addToServer(server, stageId);
    }

    /** @return {@code false} when the server did not have it */
    public static boolean removeServerStage(MinecraftServer server, ResourceLocation stageId) {
        return StageChanges.removeFromServer(server, stageId);
    }

    /** The stages that the server has, and every player with it. */
    public static Set<ResourceLocation> getServerStages() {
        return ServerStages.view();
    }

    /**
     * Removes a stage. One of the server goes for everybody.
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

    /** The ids of every stage that a file or a script defines. */
    public static Set<ResourceLocation> getStageIds() {
        return Collections.unmodifiableSet(StageManager.get().allDefinitions().keySet());
    }

    /** What a file or a script says about this stage, or empty when none defines it. Server only. */
    public static Optional<StageInfo> getStage(ResourceLocation stageId) {
        return StageManager.get().get(stageId).map(StageInfo::of);
    }

    /**
     * The stages that this one {@code requires} and the player lacks. Until this is empty, {@link #addStage} refuses the
     * stage.
     */
    public static Set<ResourceLocation> getMissingRequirements(ServerPlayer player, ResourceLocation stageId) {
        return StageChanges.missingRequirements(stageId, EffectiveStages.view(player));
    }

    /** Whether the item is locked. A filled bucket is also locked while its fluid is. */
    public static boolean isItemLocked(Player player, Item item) {
        return !getStagesUnlockingItem(player, item).isEmpty();
    }

    /** Same for a stack, whose components can be locked while other stacks of the item are free. */
    public static boolean isItemLocked(Player player, ItemStack stack) {
        return !getStagesUnlockingItem(player, stack).isEmpty();
    }

    /** Same as {@link #getStagesUnlockingItem(Player, Item)}, and for a lock on such stacks only, its stages. */
    public static Set<ResourceLocation> getStagesUnlockingItem(Player player, ItemStack stack) {
        return LockResolver.stagesUnlockingItem(player, stack);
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
}
