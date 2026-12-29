package com.gabinx.chapters.stage;

import com.gabinx.chapters.api.extension.StageOwnership;
import com.gabinx.chapters.logic.BothSets;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * Single source of truth for "what stages does this player effectively have?". Every lock check and every write goes
 * through here, to the {@link StageOwnership} in place. What the server owns counts for everybody: see {@link ServerStages}.
 */
public final class EffectiveStages {
    private static final StageOwnership OWN_STAGES = new PlayerStageOwnership();
    private static volatile StageOwnership ownership = OWN_STAGES;
    private static volatile BooleanSupplier outOfReach = () -> false;

    private EffectiveStages() {
    }

    /** See {@link com.gabinx.chapters.api.ChaptersExtensions#registerOwnership}. */
    public static synchronized void use(StageOwnership next) {
        Extensions.requireOpen();
        if (ownership != OWN_STAGES) {
            throw new IllegalStateException("Chapters: whose stages count is already decided by " + ownership.getClass().getName());
        }
        ownership = next;
    }

    /** For a mod that keeps the stages of the players and that Chapters may be unable to read. Asked each time. */
    public static void outOfReachWhile(BooleanSupplier unreadable) {
        Extensions.requireOpen();
        outOfReach = unreadable;
    }

    /**
     * Whether the stages are kept in a mod that Chapters cannot read, such as FTB Teams in an unsupported version. Players
     * then seem to have lost them. Locks still refuse, but nothing may take, move or replace an item because of that.
     */
    public static boolean areOutOfReach() {
        return outOfReach.getAsBoolean();
    }

    /** Snapshot of the player's stages. Mutating the returned set has no effect. */
    public static Set<ResourceLocation> of(ServerPlayer player) {
        return new LinkedHashSet<>(view(player));
    }

    /** See {@link StageOwnership#view(ServerPlayer)}: no copy, for lock checks. For a machine, see {@link FakePlayers}. */
    public static Set<ResourceLocation> view(ServerPlayer player) {
        Set<ResourceLocation> behind = FakePlayers.stagesBehind(player);
        return behind != null ? behind : withServer(ownership.view(player));
    }

    /**
     * The stages that count for a lock on what the player does, or {@code null} when no lock applies to them because they
     * are a machine: see {@link LockResolver#isMachine}. Both answers in one, so that a check looks for an owner once.
     */
    @Nullable
    static Set<ResourceLocation> forLocks(ServerPlayer player) {
        return player.isFakePlayer() ? FakePlayers.stagesBehind(player) : withServer(ownership.view(player));
    }

    /** {@code null} stays {@code null}: a player whose stages nobody knows is still not known. */
    private static Set<ResourceLocation> withServer(@Nullable Set<ResourceLocation> own) {
        return BothSets.of(own, ServerStages.view());
    }

    /** See {@link StageOwnership#view(MinecraftServer, UUID)}: for the machines of a player who may be offline. */
    @Nullable
    public static Set<ResourceLocation> view(MinecraftServer server, UUID playerId) {
        return withServer(ownership.view(server, playerId));
    }

    public static boolean has(ServerPlayer player, ResourceLocation stage) {
        Set<ResourceLocation> behind = FakePlayers.stagesBehind(player);
        return behind != null ? behind.contains(stage) : ServerStages.view().contains(stage) || ownership.has(player, stage);
    }

    /** @return {@code true} if the stage was actually added (was not present before) */
    public static boolean add(ServerPlayer player, ResourceLocation stage) {
        return ownership.add(player, stage);
    }

    /** @return {@code true} if the stage was actually removed (was present before) */
    public static boolean remove(ServerPlayer player, ResourceLocation stage) {
        return ownership.remove(player, stage);
    }

    /** @return members of the team with this id, or {@code null} when there is none or stages are not shared */
    @Nullable
    public static Set<UUID> teamMembers(UUID teamId) {
        return ownership.teamMembers(teamId);
    }

    /** Stages of a team found by {@link #teamMembers}, which may have nobody online. */
    public static Set<ResourceLocation> ofTeam(UUID teamId) {
        return withServer(ownership.teamStages(teamId));
    }

    /** See {@link StageOwnership#addToTeam}. */
    public static boolean addToTeam(UUID teamId, ResourceLocation stage) {
        return ownership.addToTeam(teamId, stage);
    }

    /** See {@link StageOwnership#storedAway}. */
    @Nullable
    public static Set<ResourceLocation> storedAway(UUID playerId) {
        return withServer(ownership.storedAway(playerId));
    }

    static void changeAway(UUID playerId, ResourceLocation stage, boolean add) {
        ownership.changeAway(playerId, stage, add);
    }

    /** See {@link StageOwnership#publishesChanges}. */
    public static boolean publishesChanges(ServerPlayer player) {
        return ownership.publishesChanges(player);
    }

    /** See {@link StageOwnership#sharesStages}. */
    public static boolean sharesStages(ServerPlayer player, UUID playerId) {
        return ownership.sharesStages(player, playerId);
    }

    /** Whether the player's stages are those of a party, so a change reaches its other members. */
    public static boolean isSharedWithParty(ServerPlayer player) {
        return ownership.isSharedWithParty(player);
    }
}
