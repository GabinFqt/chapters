package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.stage.PlayerStageOwnership;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * While {@link ChaptersConfig#syncWithFtbTeams()} is on, a player has the stages of their current team (its
 * {@code TEAM_STAGES} property), so all members of a {@code PartyTeam} share unlocks. Falls back to the player's own
 * stages when the option is off or the player has no team yet. {@link FtbCompat} puts it in place when FTB Teams is
 * loaded.
 */
final class TeamStageOwnership extends PlayerStageOwnership {
    /** The config can change while the game runs, so it is read each time. */
    static boolean isOn() {
        return ChaptersConfig.syncWithFtbTeams() && FtbCompat.isTeamsLoaded();
    }

    @Override
    public Set<ResourceLocation> view(ServerPlayer player) {
        if (isOn()) {
            Set<ResourceLocation> teamView = FtbTeamsBridge.cachedStages(player);
            if (teamView != null) {
                return teamView;
            }
        }
        return super.view(player);
    }

    @Override
    @Nullable
    public Set<ResourceLocation> view(MinecraftServer server, UUID playerId) {
        if (!isOn()) {
            return super.view(server, playerId);
        }
        ServerPlayer online = server.getPlayerList().getPlayer(playerId);
        return online != null ? view(online) : FtbTeamsBridge.cachedStages(playerId);
    }

    @Override
    public boolean has(ServerPlayer player, ResourceLocation stage) {
        if (isOn()) {
            Boolean teamHas = FtbTeamsBridge.hasStage(player, stage);
            if (teamHas != null) {
                return teamHas;
            }
        }
        return super.has(player, stage);
    }

    @Override
    public boolean add(ServerPlayer player, ResourceLocation stage) {
        return decidesFor(player) ? FtbTeamsBridge.addStage(player, stage) : super.add(player, stage);
    }

    /** On a team, only the team copy counts: a leftover in the attachment is dropped too, but the player never had it. */
    @Override
    public boolean remove(ServerPlayer player, ResourceLocation stage) {
        // Drops the leftover first, so the next login cannot copy it back onto the team.
        boolean ownCopy = super.remove(player, stage);
        return decidesFor(player) ? FtbTeamsBridge.removeStage(player, stage) : ownCopy;
    }

    @Override
    @Nullable
    public Set<UUID> teamMembers(UUID teamId) {
        return isOn() ? FtbTeamsBridge.members(teamId) : null;
    }

    @Override
    public Set<ResourceLocation> teamStages(UUID teamId) {
        return FtbTeamsBridge.stagesOf(teamId);
    }

    @Override
    public boolean addToTeam(UUID teamId, ResourceLocation stage) {
        return FtbTeamsBridge.addStage(teamId, stage);
    }

    @Override
    @Nullable
    public Set<ResourceLocation> storedAway(UUID playerId) {
        return isOn() ? FtbTeamsBridge.cachedStages(playerId) : null;
    }

    @Override
    public void changeAway(UUID playerId, ResourceLocation stage, boolean add) {
        if (add) {
            FtbTeamsBridge.addStageAway(playerId, stage);
        } else {
            FtbTeamsBridge.removeStageAway(playerId, stage);
        }
    }

    /** Each write fires {@code TeamEvent.PROPERTIES_CHANGED}, which {@link FtbTeamsListeners} publishes. */
    @Override
    public boolean publishesChanges(ServerPlayer player) {
        return decidesFor(player);
    }

    @Override
    public boolean sharesStages(ServerPlayer player, UUID playerId) {
        return super.sharesStages(player, playerId) || isOn() && FtbTeamsBridge.isTeamMate(player, playerId);
    }

    @Override
    public boolean isSharedWithParty(ServerPlayer player) {
        return isOn() && FtbTeamsBridge.isInParty(player);
    }

    private static boolean decidesFor(ServerPlayer player) {
        return isOn() && FtbTeamsBridge.hasTeam(player);
    }
}
