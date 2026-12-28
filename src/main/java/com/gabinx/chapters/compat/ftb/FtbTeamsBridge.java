package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.logic.ParsedStageCache;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.event.TeamPropertiesChangedEvent;
import dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent;
import dev.ftb.mods.ftbteams.api.property.TeamProperties;
import dev.ftb.mods.ftbteams.api.property.TeamPropertyCollection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Direct FTB Teams interactions. This class only loads when {@code ftbteams}
 * is on the classpath; callers must guard with {@link FtbCompat#isTeamsLoaded()}.
 * <p>
 * <b>Why we don't use {@code TeamStagesHelper}:</b> {@link TeamProperties#TEAM_STAGES} is declared with a single
 * {@code new HashSet<>()} as its default value. {@code StringSetProperty}'s constructor wraps that instance in a
 * {@code Supplier} that always returns the very same instance, so every team that has not explicitly set
 * {@code TEAM_STAGES} reads back the same shared {@code HashSet}. {@code TeamStagesHelper.updateStages} mutates that
 * set in place before calling {@code setProperty(...)} — meaning a write on team A leaks into the shared default that
 * team B will read for the first time. We avoid the issue by always copying the current value into a fresh
 * {@code HashSet} before mutating, and by detecting reads that hit the shared default via identity comparison.
 */
final class FtbTeamsBridge {
    private static final ParsedStageCache<UUID> PARSED_STAGES = new ParsedStageCache<>();

    private FtbTeamsBridge() {
    }

    static boolean hasTeam(ServerPlayer player) {
        return FTBTeamsAPI.api().isManagerLoaded()
                && FTBTeamsAPI.api().getManager().getTeamForPlayer(player).isPresent();
    }

    static boolean isInParty(ServerPlayer player) {
        Team team = teamOf(player);
        return team != null && team.isPartyTeam();
    }

    @Nullable
    static Team teamOf(ServerPlayer player) {
        if (!FTBTeamsAPI.api().isManagerLoaded()) {
            return null;
        }
        return FTBTeamsAPI.api().getManager().getTeamForPlayer(player).orElse(null);
    }

    /**
     * @return the team's stage set as {@link Identifier}s, or {@code null}
     *         when the team manager is not loaded yet (caller should fall back).
     */
    @Nullable
    static Set<Identifier> viewStages(ServerPlayer player) {
        Set<Identifier> parsed = cachedStages(player);
        return parsed == null ? null : new LinkedHashSet<>(parsed);
    }

    /**
     * Same as {@link #viewStages} but unmodifiable and shared between calls, for per-event lock checks.
     */
    @Nullable
    static Set<Identifier> cachedStages(ServerPlayer player) {
        Team team = teamOf(player);
        if (team == null) {
            return null;
        }
        return PARSED_STAGES.get(team.getId(), safeReadStages(team));
    }

    /** Same as {@link #cachedStages(ServerPlayer)} for a player who may be offline. */
    @Nullable
    static Set<Identifier> cachedStages(UUID playerId) {
        if (!FTBTeamsAPI.api().isManagerLoaded()) {
            return null;
        }
        Team team = FTBTeamsAPI.api().getManager().getTeamForPlayerID(playerId).orElse(null);
        return team == null ? null : PARSED_STAGES.get(team.getId(), safeReadStages(team));
    }

    /**
     * @return {@code null} when no team manager / no team (caller should fall back),
     *         {@link Boolean#TRUE}/{@link Boolean#FALSE} otherwise.
     */
    @Nullable
    static Boolean hasStage(ServerPlayer player, Identifier stage) {
        Team team = teamOf(player);
        if (team == null) {
            return null;
        }
        return safeReadStages(team).contains(stage.toString());
    }

    /**
     * Snapshot of a team's TEAM_STAGES as mutable strings (empty when unset / shared default).
     */
    static Set<String> readStageStrings(Team team) {
        return new HashSet<>(safeReadStages(team));
    }

    /**
     * Replace the team's TEAM_STAGES with {@code stages} (copied) and notify listeners.
     */
    static void writeStageStrings(Team team, Set<String> stages) {
        if (team == null || team.isClientTeam()) {
            return;
        }
        commitStages(team, new HashSet<>(stages));
    }

    static boolean addStage(ServerPlayer player, Identifier stage) {
        return addStage(teamOf(player), stage);
    }

    static boolean addStage(UUID teamId, Identifier stage) {
        return addStage(teamById(teamId), stage);
    }

    @Nullable
    static Set<UUID> members(UUID teamId) {
        Team team = teamById(teamId);
        return team == null ? null : team.getMembers();
    }

    /** Any team, including those with nobody online. A personal team has the id of its player. */
    @Nullable
    private static Team teamById(UUID teamId) {
        if (!FTBTeamsAPI.api().isManagerLoaded()) {
            return null;
        }
        return FTBTeamsAPI.api().getManager().getTeamByID(teamId).filter(team -> !team.isClientTeam()).orElse(null);
    }

    private static boolean addStage(@Nullable Team team, Identifier stage) {
        if (team == null || team.isClientTeam()) {
            return false;
        }
        Set<String> next = isolatedCopy(team);
        if (!next.add(stage.toString())) {
            return false;
        }
        commitStages(team, next);
        return true;
    }

    static boolean removeStage(ServerPlayer player, Identifier stage) {
        Team team = teamOf(player);
        if (team == null || team.isClientTeam()) {
            return false;
        }
        Set<String> next = isolatedCopy(team);
        if (!next.remove(stage.toString())) {
            return false;
        }
        commitStages(team, next);
        return true;
    }

    /**
     * Gives {@code team} its own copy of stages that {@code TeamStagesHelper} (an FTB Quests stage reward set as a team
     * reward) has just written into the shared default, then empties the default. Without this the first such reward
     * of a team is lost, because reads ignore the default. Call it while that change is being announced: until then
     * nothing else tells which team it was for.
     */
    static void adoptSharedDefault(Team team) {
        Set<String> shared = TeamProperties.TEAM_STAGES.getDefaultValue();
        if (team.getProperty(TeamProperties.TEAM_STAGES) != shared || shared.isEmpty()) {
            return;
        }
        team.setProperty(TeamProperties.TEAM_STAGES, new HashSet<>(shared));
        shared.clear();
        // TeamStagesHelper still sends the shared set to the clients after this event, so send the right one later.
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.schedule(new TickTask(server.getTickCount(), () -> team.syncOnePropertyToTeam(
                    TeamProperties.TEAM_STAGES, readStageStrings(team))));
        }
    }

    /**
     * Read TEAM_STAGES, treating the shared FTB default instance as empty. Any value the team has explicitly set
     * (including ones we wrote ourselves) is returned as-is.
     */
    private static Set<String> safeReadStages(Team team) {
        Set<String> raw = team.getProperty(TeamProperties.TEAM_STAGES);
        return raw == TeamProperties.TEAM_STAGES.getDefaultValue() ? Set.of() : raw;
    }

    /**
     * Build a fresh, mutable {@code HashSet} from the team's current stages without touching the shared default.
     */
    private static Set<String> isolatedCopy(Team team) {
        return new HashSet<>(safeReadStages(team));
    }

    /**
     * Commit a freshly built stage set on the team and fire the same listeners {@code TeamStagesHelper.updateStages}
     * would, so {@link FtbTeamsListeners} and any third-party listeners react identically.
     */
    private static void commitStages(Team team, Set<String> next) {
        TeamPropertyCollection old = team.getProperties().copy();
        team.setProperty(TeamProperties.TEAM_STAGES, next);
        NeoForge.EVENT_BUS.post(new FTBTeamsEvent.TeamPropertiesChanged(
                new TeamPropertiesChangedEvent.Data(team, old, false)
        ));
        team.syncOnePropertyToTeam(TeamProperties.TEAM_STAGES, next);
    }
}
