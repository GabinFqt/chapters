package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.stage.OwnerStages;
import com.gabinx.chapters.stage.PlayerStages;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Single source of truth for "what stages does this player effectively have?".
 * <p>
 * When FTB Teams is loaded <em>and</em> {@link ChaptersConfig#syncWithFtbTeams()} is true, the
 * effective set is the player's current team's {@code TEAM_STAGES} property — so all members of a
 * {@code PartyTeam} share unlocks. Otherwise the per-player {@code PLAYER_STAGES} attachment is used.
 * <p>
 * Writes follow the same routing. The class never touches FTB classes directly — it delegates to
 * {@link FtbTeamsBridge} which is only loaded when FTB Teams is present.
 */
public final class EffectiveStages {
    private EffectiveStages() {
    }

    public static boolean useTeamStages() {
        return ChaptersConfig.syncWithFtbTeams() && FtbCompat.isTeamsLoaded();
    }

    /**
     * Snapshot of effective stage ids for this player. Mutating the returned
     * set has no effect.
     */
    public static Set<ResourceLocation> of(ServerPlayer player) {
        if (useTeamStages()) {
            Set<ResourceLocation> teamView = FtbTeamsBridge.viewStages(player);
            if (teamView != null) {
                return teamView;
            }
        }
        return new LinkedHashSet<>(player.getData(ChaptersRegistries.PLAYER_STAGES.get()).view());
    }

    /**
     * Read-only effective stages for lock checks. Unlike {@link #of(ServerPlayer)} it does not copy: the set may be
     * shared or reflect later changes, so callers must not keep it.
     */
    public static Set<ResourceLocation> view(ServerPlayer player) {
        if (useTeamStages()) {
            Set<ResourceLocation> teamView = FtbTeamsBridge.cachedStages(player);
            if (teamView != null) {
                return teamView;
            }
        }
        return player.getData(ChaptersRegistries.PLAYER_STAGES.get()).view();
    }

    /**
     * Read-only effective stages of a player who may be offline, for the machines they placed.
     *
     * @return {@code null} when their stages are not known, which must never lock anything
     */
    @Nullable
    public static Set<ResourceLocation> view(MinecraftServer server, UUID playerId) {
        ServerPlayer online = server.getPlayerList().getPlayer(playerId);
        if (online != null) {
            return view(online);
        }
        return useTeamStages() ? FtbTeamsBridge.cachedStages(playerId) : OwnerStages.get(server).stagesOf(playerId);
    }

    /**
     * @return {@code true} if the stage was actually added (was not present before).
     */
    public static boolean add(ServerPlayer player, ResourceLocation stage) {
        if (useTeamStages() && FtbTeamsBridge.hasTeam(player)) {
            return FtbTeamsBridge.addStage(player, stage);
        }
        PlayerStages stages = player.getData(ChaptersRegistries.PLAYER_STAGES.get());
        boolean changed = stages.add(stage);
        if (changed) {
            player.setData(ChaptersRegistries.PLAYER_STAGES.get(), stages);
        }
        return changed;
    }

    /** @return members of the team with this id, or {@code null} when there is none or team stages are off */
    @Nullable
    public static Set<UUID> teamMembers(UUID teamId) {
        return useTeamStages() ? FtbTeamsBridge.members(teamId) : null;
    }

    /**
     * Call it only when {@link #teamMembers} found the team.
     *
     * @return {@code true} if the stage was actually added (was not present before)
     */
    public static boolean addToTeam(UUID teamId, ResourceLocation stage) {
        return FtbTeamsBridge.addStage(teamId, stage);
    }

    /**
     * @return {@code true} if the stage was actually removed (was present before). On a team, only the
     * team copy counts: a leftover in the attachment is dropped too, but the player never had it.
     */
    public static boolean remove(ServerPlayer player, ResourceLocation stage) {
        if (useTeamStages() && FtbTeamsBridge.hasTeam(player)) {
            removeFromAttachment(player, stage);
            return FtbTeamsBridge.removeStage(player, stage);
        }
        return removeFromAttachment(player, stage);
    }

    /** Drops a leftover copy so the next login cannot copy it back onto the team. */
    private static boolean removeFromAttachment(ServerPlayer player, ResourceLocation stage) {
        PlayerStages stages = player.getData(ChaptersRegistries.PLAYER_STAGES.get());
        boolean changed = stages.remove(stage);
        if (changed) {
            player.setData(ChaptersRegistries.PLAYER_STAGES.get(), stages);
        }
        return changed;
    }

    public static boolean has(ServerPlayer player, ResourceLocation stage) {
        if (useTeamStages()) {
            Boolean teamHas = FtbTeamsBridge.hasStage(player, stage);
            if (teamHas != null) {
                return teamHas;
            }
        }
        return player.getData(ChaptersRegistries.PLAYER_STAGES.get()).has(stage);
    }

    /**
     * When FTB Teams handles broadcasting via {@code TeamEvent.PROPERTIES_CHANGED},
     * the per-player delta packet is redundant and would cause double client refreshes.
     */
    public static boolean shouldEmitPerPlayerDelta(ServerPlayer player) {
        return !(useTeamStages() && FtbTeamsBridge.hasTeam(player));
    }

    /** Whether the player's stages are those of a party, so a change reaches its other members. */
    public static boolean isSharedWithParty(ServerPlayer player) {
        return useTeamStages() && FtbTeamsBridge.isInParty(player);
    }
}
