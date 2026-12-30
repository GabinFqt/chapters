package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.api.TeamStageResult;
import com.gabinx.chapters.api.event.OfflineStageAddingEvent;
import com.gabinx.chapters.api.event.StageEvent;
import com.gabinx.chapters.logic.StageAccounts;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDiff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * The one place where a stage change reaches a player: client sync, lock audits, then {@link StageEvent}.
 * <p>
 * A player's own stages change one at a time through {@link #add} and {@link #remove}. Team stages can change for
 * several members at once and in ways that name no stage (party join and leave, another mod writing the team
 * property), so {@link #publish} compares them with the set each online player was last known to have.
 * Server thread only; nothing here runs on a tick.
 */
public final class StageChanges {
    /** Stages each online player had when they were last told about them. */
    private static final ServerState.Part<Map<UUID, Set<ResourceLocation>>> KNOWN = ServerState.part(HashMap::new);

    private StageChanges() {
    }

    /**
     * A stage whose {@code requires} are not all there is refused, not kept for later: a player who reads "not yet" can
     * act on it, and nothing has to be remembered. Taking a required stage away later leaves the stages after it.
     *
     * @return {@code true} if the stage was added; {@code false} if it was already there, it requires a stage that the
     *         player lacks, or a listener refused it
     */
    public static boolean add(ServerPlayer player, ResourceLocation stage) {
        if (ServerStages.isGlobal(stage)) {
            return addToServer(player.level().getServer(), EffectiveStages.view(player), stage,
                    () -> isRefused(player, stage, false)) == TeamStageResult.ADDED;
        }
        if (EffectiveStages.has(player, stage)) {
            // Changes nothing now, but in a party it records that this member earned the stage too.
            return EffectiveStages.add(player, stage);
        }
        Set<ResourceLocation> missing = missingRequirements(stage, EffectiveStages.view(player));
        if (!missing.isEmpty()) {
            refuse(stage, player.getGameProfile().getName(), missing);
            return false;
        }
        boolean fromTeam = EffectiveStages.isSharedWithParty(player);
        if (isRefused(player, stage, fromTeam)) {
            return false;
        }
        rememberIfUnknown(player);
        if (!EffectiveStages.add(player, stage)) {
            return false;
        }
        // On a team, the write above already went through publish() for every member.
        if (!EffectiveStages.publishesChanges(player)) {
            remember(player);
            Extensions.effects().sendStageChange(player, stage, true);
            NeoForge.EVENT_BUS.post(new StageEvent.Added(player, stage, false));
        }
        return true;
    }

    /**
     * Gives a stage marked {@code global} to the server, which is to everybody.
     *
     * @param owned   the stages that count for what it requires
     * @param refused asks the listeners, for whoever it is given
     */
    private static TeamStageResult addToServer(
            MinecraftServer server, Set<ResourceLocation> owned, ResourceLocation stage, BooleanSupplier refused) {
        if (ServerStages.view().contains(stage)) {
            return TeamStageResult.ALREADY_PRESENT;
        }
        Set<ResourceLocation> missing = missingRequirements(stage, owned);
        if (!missing.isEmpty()) {
            refuse(stage, "the server", missing);
            return TeamStageResult.UNAVAILABLE;
        }
        if (refused.getAsBoolean()) {
            return TeamStageResult.UNAVAILABLE;
        }
        List<ServerPlayer> online = List.copyOf(server.getPlayerList().getPlayers());
        online.forEach(StageChanges::rememberIfUnknown);
        ServerStages.add(server, stage);
        publish(online, true);
        return TeamStageResult.ADDED;
    }

    /** {@link #addToServer} without a player: only the stages of the server count for what the stage requires. */
    public static TeamStageResult addToServer(MinecraftServer server, ResourceLocation stage) {
        return ServerStages.isGlobal(stage)
                ? addToServer(server, ServerStages.view(), stage, () -> isRefusedAway(server, null, stage))
                : TeamStageResult.UNAVAILABLE;
    }

    private static boolean isRefused(ServerPlayer player, ResourceLocation stage, boolean fromTeam) {
        return NeoForge.EVENT_BUS.post(new StageEvent.Adding(player, stage, fromTeam)).isCanceled();
    }

    /** @param owner the player or the team, {@code null} for the server */
    private static boolean isRefusedAway(MinecraftServer server, @Nullable UUID owner, ResourceLocation stage) {
        return NeoForge.EVENT_BUS.post(new OfflineStageAddingEvent(server, owner, stage)).isCanceled();
    }

    /** Asks for each member who is online. One listener that refuses is enough: the team shares its stages. */
    private static boolean isRefusedByTeam(MinecraftServer server, UUID teamId, Set<UUID> members, ResourceLocation stage) {
        List<ServerPlayer> online = members.stream().map(server.getPlayerList()::getPlayer).filter(Objects::nonNull).toList();
        if (online.isEmpty()) {
            return isRefusedAway(server, teamId, stage);
        }
        for (ServerPlayer member : online) {
            if (isRefused(member, stage, EffectiveStages.isSharedWithParty(member))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Also for a stage that is not {@code global} any more. A player who had it before it was global keeps it.
     *
     * @return {@code true} if the server had the stage
     */
    public static boolean removeFromServer(MinecraftServer server, ResourceLocation stage) {
        List<ServerPlayer> online = List.copyOf(server.getPlayerList().getPlayers());
        online.forEach(StageChanges::rememberIfUnknown);
        if (!ServerStages.remove(server, stage)) {
            return false;
        }
        publish(online, true);
        return true;
    }

    /**
     * For a mod that writes straight into a team, as in {@link #refusedOnTeam}: a stage that is {@code global} belongs to
     * the server.
     *
     * @param before what the team had. One that it had before the pack made it global stays where it is
     * @return the stages to take out of the team, which {@link #addToServer} then gets
     */
    public static Set<ResourceLocation> globalOnTeam(Set<ResourceLocation> before, Set<ResourceLocation> now) {
        Set<ResourceLocation> written = new LinkedHashSet<>();
        for (ResourceLocation stage : now) {
            if (!before.contains(stage) && ServerStages.isGlobal(stage)) {
                written.add(stage);
            }
        }
        return written;
    }

    /**
     * Adds a stage to the FTB team with this id. When no team has it, or team stages are off, the id is that of an
     * online player. The write to a team reaches its online members through {@link #publish}.
     */
    public static TeamStageResult addToTeam(MinecraftServer server, UUID teamId, ResourceLocation stage) {
        Set<UUID> members = EffectiveStages.teamMembers(teamId);
        if (members != null) {
            Set<ResourceLocation> owned = EffectiveStages.ofTeam(teamId);
            if (ServerStages.isGlobal(stage)) {
                return addToServer(server, owned, stage, () -> isRefusedByTeam(server, teamId, members, stage));
            }
            Set<ResourceLocation> missing = missingRequirements(stage, owned);
            if (!owned.contains(stage) && !missing.isEmpty()) {
                refuse(stage, "team " + teamId, missing);
                return TeamStageResult.UNAVAILABLE;
            }
            if (!owned.contains(stage) && isRefusedByTeam(server, teamId, members, stage)) {
                return TeamStageResult.UNAVAILABLE;
            }
            for (UUID memberId : members) {
                ServerPlayer member = server.getPlayerList().getPlayer(memberId);
                if (member != null) {
                    rememberIfUnknown(member);
                }
            }
            return EffectiveStages.addToTeam(teamId, stage) ? TeamStageResult.ADDED : TeamStageResult.ALREADY_PRESENT;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(teamId);
        if (player == null) {
            return TeamStageResult.UNAVAILABLE;
        }
        if (add(player, stage)) {
            return TeamStageResult.ADDED;
        }
        // Something may have refused it: then the player still lacks it.
        return EffectiveStages.has(player, stage) ? TeamStageResult.ALREADY_PRESENT : TeamStageResult.UNAVAILABLE;
    }

    /** What became of a change for a player who is away. */
    public enum Away {
        CHANGED,
        /** The stage was already there, or already gone. */
        UNCHANGED,
        /** A required stage is missing, or a listener refused it. */
        REFUSED,
        /** Their file is the only place that has their stages: {@link PendingChanges} waits for their login. */
        AT_LOGIN
    }

    /**
     * For a player who is not online. {@link OfflineStageAddingEvent} takes the place of {@link StageEvent.Adding}, and
     * {@link StageEvent.Removing} does not fire. Online members of their party get the change like any other. A change that
     * waits for the login asks then, for the player.
     */
    public static Away changeAway(MinecraftServer server, UUID playerId, ResourceLocation stage, boolean add) {
        Set<ResourceLocation> owned = EffectiveStages.storedAway(playerId);
        if (add && ServerStages.isGlobal(stage)) {
            return switch (addToServer(server, owned == null ? ServerStages.view() : owned, stage,
                    () -> isRefusedAway(server, playerId, stage))) {
                case ADDED -> Away.CHANGED;
                case ALREADY_PRESENT -> Away.UNCHANGED;
                case UNAVAILABLE -> Away.REFUSED;
            };
        }
        if (!add && removeFromServer(server, stage)) {
            return Away.CHANGED;
        }
        if (owned == null) {
            PendingChanges.get(server).put(playerId, stage, add ? PendingChanges.Change.ADD : PendingChanges.Change.REMOVE);
            return Away.AT_LOGIN;
        }
        boolean changes = owned.contains(stage) != add;
        Set<ResourceLocation> missing = changes && add ? missingRequirements(stage, owned) : Set.of();
        if (!missing.isEmpty()) {
            refuse(stage, playerId.toString(), missing);
            return Away.REFUSED;
        }
        if (changes && add && isRefusedAway(server, playerId, stage)) {
            return Away.REFUSED;
        }
        // Also when the party has it already: the player has earned it too.
        EffectiveStages.changeAway(playerId, stage, add);
        return changes ? Away.CHANGED : Away.UNCHANGED;
    }

    /**
     * The same rules for a mod that writes straight into a team, such as an FTB Quests Stage Reward set as a team reward:
     * the stages are there already, so the caller takes these out again.
     *
     * @param before what the team had
     * @param now    the stages of the team
     */
    public static Set<ResourceLocation> refusedOnTeam(
            MinecraftServer server, UUID teamId, Set<UUID> members, Set<ResourceLocation> before, Set<ResourceLocation> now) {
        Set<ResourceLocation> kept = new LinkedHashSet<>(now);
        kept.removeAll(lackingRequirements(teamId, before, now));
        boolean vetoed = false;
        for (ResourceLocation stage : now) {
            if (!before.contains(stage) && kept.contains(stage) && isRefusedByTeam(server, teamId, members, stage)) {
                kept.remove(stage);
                vetoed = true;
            }
        }
        if (vetoed) {
            // One of those that are left may require the stage that a listener has just refused.
            kept.removeAll(lackingRequirements(teamId, before, Set.copyOf(kept)));
        }
        Set<ResourceLocation> refused = new LinkedHashSet<>(now);
        refused.removeAll(kept);
        return refused;
    }

    private static Set<ResourceLocation> lackingRequirements(
            UUID teamId, Set<ResourceLocation> before, Set<ResourceLocation> now) {
        Map<ResourceLocation, Set<ResourceLocation>> refused =
                StageAccounts.refusedOnTeam(before, now, StageChanges::requirementsOfTeam);
        refused.forEach((stage, missing) -> refuse(stage, "team " + teamId, missing));
        return refused.keySet();
    }

    /** What {@code stage} requires and is not in {@code owned}. Empty when it can be granted, or is not defined. */
    public static Set<ResourceLocation> missingRequirements(ResourceLocation stage, Set<ResourceLocation> owned) {
        Set<ResourceLocation> missing = new LinkedHashSet<>(requirements(stage));
        missing.removeAll(owned);
        return missing;
    }

    /** The stages that {@code stage} requires. Empty when it is not defined. */
    public static Set<ResourceLocation> requirements(ResourceLocation stage) {
        return StageManager.get().get(stage).map(StageDefinition::requires).orElse(Set.of());
    }

    /** Without those that the server has, which no team needs to have of its own. */
    public static Set<ResourceLocation> requirementsOfTeam(ResourceLocation stage) {
        return missingRequirements(stage, ServerStages.view());
    }

    /** In the log, because a quest reward or a script that grants too early shows nothing by itself. */
    public static void refuse(ResourceLocation stage, String owner, Set<ResourceLocation> missing) {
        Chapters.LOGGER.warn("Stage {} was not given to {}: it requires {}", stage, owner, missing);
    }

    /** @return {@code true} if the stage was removed; {@code false} if it was not there or a listener refused it */
    public static boolean remove(ServerPlayer player, ResourceLocation stage) {
        if (ServerStages.view().contains(stage)) {
            if (NeoForge.EVENT_BUS.post(new StageEvent.Removing(player, stage, false)).isCanceled()) {
                return false;
            }
            removeFromServer(player.level().getServer(), stage);
            if (!EffectiveStages.has(player, stage)) {
                return true;
            }
            // They had it themselves before the pack made it global.
        }
        if (!EffectiveStages.has(player, stage)) {
            // Still drops a copy left in the player file, which the player does not have as long as a team decides.
            return EffectiveStages.remove(player, stage);
        }
        boolean fromTeam = EffectiveStages.isSharedWithParty(player);
        if (NeoForge.EVENT_BUS.post(new StageEvent.Removing(player, stage, fromTeam)).isCanceled()) {
            return false;
        }
        rememberIfUnknown(player);
        if (!EffectiveStages.remove(player, stage)) {
            return false;
        }
        if (!EffectiveStages.publishesChanges(player)) {
            remember(player);
            Extensions.effects().sendStageChange(player, stage, false);
            Extensions.effects().enforceLocks(player);
            NeoForge.EVENT_BUS.post(new StageEvent.Removed(player, stage, false));
        }
        return true;
    }

    /**
     * Syncs, audits after a loss, and tells listeners about every player whose stages are no longer the known ones. A
     * player who is not known yet is still logging in: login syncs them, and what they already had is not news.
     */
    public static void publish(Collection<ServerPlayer> players) {
        publish(players, false);
    }

    /** @param ofServer whether it was the server that got or lost a stage, and not a team */
    private static void publish(Collection<ServerPlayer> players, boolean ofServer) {
        // Also with nobody online: a team keeps its machines.
        OwnerRevision.next();
        Map<ServerPlayer, StageDiff> changed = new LinkedHashMap<>();
        for (ServerPlayer player : players) {
            Set<ResourceLocation> before = KNOWN.get().get(player.getUUID());
            Set<ResourceLocation> now = EffectiveStages.view(player);
            if (before != null && !before.equals(now)) {
                StageDiff diff = StageDiff.between(before, now);
                changed.put(player, diff);
                remember(player);
                tell(player, diff);
            }
        }
        // More stages never lock anything, and what the player had is known. Only somebody who has lost a stage can hold
        // what they may not hold any more: it was taken away, or a party that they joined or left does not have it.
        changed.forEach((player, diff) -> {
            if (!diff.removed().isEmpty()) {
                Extensions.effects().enforceLocks(player);
            }
        });
        // Last, once every member is up to date: a listener may change stages again and come back here.
        changed.forEach((player, diff) -> {
            boolean fromTeam = EffectiveStages.isSharedWithParty(player) && !ofServer;
            diff.added().forEach(stage -> NeoForge.EVENT_BUS.post(new StageEvent.Added(player, stage, fromTeam)));
            diff.removed().forEach(stage -> NeoForge.EVENT_BUS.post(new StageEvent.Removed(player, stage, fromTeam)));
        });
    }

    /** Nearly always one stage, whose id is all that is sent then: a client has the stages the player was known to have. */
    private static void tell(ServerPlayer player, StageDiff diff) {
        if (diff.added().size() + diff.removed().size() > 1) {
            Extensions.effects().sendStages(player);
            return;
        }
        diff.added().forEach(stage -> Extensions.effects().sendStageChange(player, stage, true));
        diff.removed().forEach(stage -> Extensions.effects().sendStageChange(player, stage, false));
    }

    /** Takes the current stages as known, without telling anyone. */
    public static void remember(ServerPlayer player) {
        OwnerRevision.next();
        // A fake player can carry the id of a real one, whose entry must not be replaced.
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) == player) {
            KNOWN.get().put(player.getUUID(), Set.copyOf(EffectiveStages.view(player)));
        }
    }

    /** False while they log in: their stages are not sent yet. */
    public static boolean isKnown(ServerPlayer player) {
        return KNOWN.get().containsKey(player.getUUID());
    }

    /** For a script or mod that grants a stage from its own login listener, before ours has run. */
    private static void rememberIfUnknown(ServerPlayer player) {
        if (!isKnown(player)) {
            remember(player);
        }
    }

    public static void forget(ServerPlayer player) {
        OwnerRevision.next();
        KNOWN.get().remove(player.getUUID());
    }
}
