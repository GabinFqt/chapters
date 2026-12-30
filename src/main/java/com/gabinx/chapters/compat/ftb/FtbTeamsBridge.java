package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.logic.BroughtStages;
import com.gabinx.chapters.logic.ParsedStageCache;
import com.gabinx.chapters.stage.ServerState;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.event.TeamPropertiesChangedEvent;
import dev.ftb.mods.ftbteams.api.property.TeamProperties;
import dev.ftb.mods.ftbteams.api.property.TeamPropertyCollection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

//? if <26 {
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
//?} else {
/*import dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent;
import net.neoforged.neoforge.common.NeoForge;
*///?}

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
    private static final ServerState.Part<ParsedStageCache<UUID>> PARSED_STAGES = ServerState.part(ParsedStageCache::new);

    /** The team whose stages this class is writing, until {@link #isOwnWrite} has been asked. */
    private static final ServerState.Part<AtomicReference<Team>> WRITING = ServerState.part(AtomicReference::new);

    /**
     * What each team had when it was last looked at: at the start of the server, then after each change. When another mod
     * writes into a team, only this tells which stages are new.
     */
    private static final ServerState.Part<Map<UUID, Set<ResourceLocation>>> LAST_KNOWN = ServerState.part(HashMap::new);

    //? if <26 {
    private static final String BROUGHT_KEY = "chapters:brought_stages";
    //?}

    private FtbTeamsBridge() {
    }

    /**
     * Whether the change that is being announced was made here, where the rules for stages have been followed. A party
     * also gets what its new member already had. Asked once: a listener that hears of the same change may write too.
     */
    static boolean isOwnWrite(Team team) {
        return WRITING.get().compareAndSet(team, null);
    }

    static void rememberAll() {
        if (FTBTeamsAPI.api().isManagerLoaded()) {
            FTBTeamsAPI.api().getManager().getTeams().forEach(FtbTeamsBridge::remember);
        }
    }

    static void remember(Team team) {
        LAST_KNOWN.get().put(team.getId(), PARSED_STAGES.get().get(team.getId(), safeReadStages(team)));
    }

    static void forget(Team team) {
        LAST_KNOWN.get().remove(team.getId());
        forgetParsed(team);
    }

    /** Empty for a team that is new. */
    static Set<ResourceLocation> lastKnown(Team team) {
        return LAST_KNOWN.get().getOrDefault(team.getId(), Set.of());
    }

    /** The stages of this team may have changed in a way that its set does not show. */
    static void forgetParsed(Team team) {
        PARSED_STAGES.get().invalidate(team.getId());
    }

    static boolean hasTeam(ServerPlayer player) {
        return FTBTeamsAPI.api().isManagerLoaded()
                && FTBTeamsAPI.api().getManager().getTeamForPlayer(player).isPresent();
    }

    static boolean isInParty(ServerPlayer player) {
        Team team = teamOf(player);
        return team != null && team.isPartyTeam();
    }

    static boolean isTeamMate(ServerPlayer player, UUID other) {
        Team team = teamOf(player);
        return team != null && team.getMembers().contains(other);
    }

    @Nullable
    static Team teamOf(ServerPlayer player) {
        if (!FTBTeamsAPI.api().isManagerLoaded()) {
            return null;
        }
        return FTBTeamsAPI.api().getManager().getTeamForPlayer(player).orElse(null);
    }

    /**
     * @return the team's stage set as {@link ResourceLocation}s, unmodifiable and shared between calls, for per-event
     *         lock checks, or {@code null} when the team manager is not loaded yet (caller should fall back).
     */
    @Nullable
    static Set<ResourceLocation> cachedStages(ServerPlayer player) {
        Team team = teamOf(player);
        if (team == null) {
            return null;
        }
        return PARSED_STAGES.get().get(team.getId(), safeReadStages(team));
    }

    /** Same as {@link #cachedStages(ServerPlayer)} for a player who may be offline. */
    @Nullable
    static Set<ResourceLocation> cachedStages(UUID playerId) {
        Team team = teamOfAway(playerId);
        return team == null ? null : PARSED_STAGES.get().get(team.getId(), safeReadStages(team));
    }

    /**
     * @return {@code null} when no team manager / no team (caller should fall back),
     *         {@link Boolean#TRUE}/{@link Boolean#FALSE} otherwise.
     */
    @Nullable
    static Boolean hasStage(ServerPlayer player, ResourceLocation stage) {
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

    /** In a party, the stage also goes to the player's own team: see {@link #addToOwnTeam}. */
    static boolean addStage(ServerPlayer player, ResourceLocation stage) {
        return addStage(teamOf(player), player.getUUID(), stage);
    }

    static void addStageAway(UUID playerId, ResourceLocation stage) {
        addStage(teamOfAway(playerId), playerId, stage);
    }

    private static boolean addStage(@Nullable Team team, UUID playerId, ResourceLocation stage) {
        if (team != null && team.isPartyTeam()) {
            addToOwnTeam(playerId, Set.of(stage.toString()));
        }
        return addStage(team, stage);
    }

    /** The team of a player who may be offline. */
    @Nullable
    private static Team teamOfAway(UUID playerId) {
        return FTBTeamsAPI.api().isManagerLoaded()
                ? FTBTeamsAPI.api().getManager().getTeamForPlayerID(playerId).orElse(null)
                : null;
    }

    /**
     * Records stages that a party member had before the party or earned in it. Nobody reads the personal team while its
     * player is in a party, so no event is fired. It tells what the player leaves with when the party keeps the rest
     * ({@code keepPartyStagesOnLeave = false}). Written in both modes, so the option works for parties that exist.
     */
    static void addToOwnTeam(UUID playerId, Set<String> stages) {
        Team own = teamById(playerId);
        if (own == null || !own.isPlayerTeam() || safeReadStages(own).containsAll(stages)) {
            return;
        }
        Set<String> next = isolatedCopy(own);
        next.addAll(stages);
        own.setProperty(TeamProperties.TEAM_STAGES, next);
        remember(own);
    }

    static boolean addStage(UUID teamId, ResourceLocation stage) {
        return addStage(teamById(teamId), stage);
    }

    static Set<ResourceLocation> stagesOf(UUID teamId) {
        Team team = teamById(teamId);
        return team == null ? Set.of() : PARSED_STAGES.get().get(team.getId(), safeReadStages(team));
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

    private static boolean addStage(@Nullable Team team, ResourceLocation stage) {
        if (team == null || team.isClientTeam()) {
            return false;
        }
        // Also when a member brought it: from now on it is the party's own.
        updateBrought(team, brought -> brought.earn(stage));
        Set<String> next = isolatedCopy(team);
        if (!next.add(stage.toString())) {
            return false;
        }
        commitStages(team, next);
        return true;
    }

    /** Which stages of a party its members brought. Kept with the team, in the data that FTB Teams leaves to other mods. */
    static BroughtStages broughtTo(Team party) {
        //? if <26 {
        return BroughtStages.load(party.getExtraData().getCompound(BROUGHT_KEY));
        //?} else {
        /*BroughtStages brought = savedBrought().of(party.getId());
        return brought == null ? new BroughtStages() : brought;
        *///?}
    }

    static void saveBrought(Team party, BroughtStages brought) {
        //? if <26 {
        if (brought.isEmpty()) {
            party.getExtraData().remove(BROUGHT_KEY);
        } else {
            party.getExtraData().put(BROUGHT_KEY, brought.save());
        }
        party.markDirty();
        //?} else {
        /*savedBrought().put(party.getId(), brought);
        *///?}
    }

    /** Costs one lookup for a team to which nobody brought anything. */
    static void updateBrought(Team team, Predicate<BroughtStages> change) {
        //? if <26 {
        if (!team.getExtraData().contains(BROUGHT_KEY)) {
            return;
        }
        BroughtStages brought = broughtTo(team);
        if (change.test(brought)) {
        //?} else {
        /*BroughtStages brought = savedBrought().of(team.getId());
        if (brought != null && change.test(brought)) {
        *///?}
            saveBrought(team, brought);
        }
    //? if >=26 {
    /*}

    /^* Teams only change while a server runs. ^/
    private static BroughtToParties savedBrought() {
        return BroughtToParties.get(ServerLifecycleHooks.getCurrentServer());
    *///?}
    }

    static boolean removeStage(ServerPlayer player, ResourceLocation stage) {
        return removeStage(teamOf(player), stage);
    }

    static void removeStageAway(UUID playerId, ResourceLocation stage) {
        removeStage(teamOfAway(playerId), stage);
    }

    private static boolean removeStage(@Nullable Team team, ResourceLocation stage) {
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
        sendLater(team);
    }

    /** Takes stages out that another mod has just written. Call it while that change is being announced. */
    static void takeOut(Team team, Set<ResourceLocation> stages) {
        Set<String> next = isolatedCopy(team);
        stages.forEach(stage -> next.remove(stage.toString()));
        team.setProperty(TeamProperties.TEAM_STAGES, next);
        forgetParsed(team);
        sendLater(team);
    }

    /** {@code TeamStagesHelper} still sends the set it wrote to the clients after its event: this sends the right one. */
    private static void sendLater(Team team) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            server.tell(new TickTask(server.getTickCount(), () -> team.syncOnePropertyToTeam(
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
        WRITING.get().set(team);
        //? if <26 {
        TeamEvent.PROPERTIES_CHANGED.invoker().accept(new TeamPropertiesChangedEvent(team, old));
        //?} else {
        /*NeoForge.EVENT_BUS.post(new FTBTeamsEvent.TeamPropertiesChanged(
                new TeamPropertiesChangedEvent.Data(team, old, false)
        ));
        *///?}
        team.syncOnePropertyToTeam(TeamProperties.TEAM_STAGES, next);
    }
}
