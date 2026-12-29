package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.api.TeamStageResult;
import com.gabinx.chapters.api.event.StageEvent;
import com.gabinx.chapters.logic.StageAccounts;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDiff;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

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
        if (NeoForge.EVENT_BUS.post(new StageEvent.Adding(player, stage, fromTeam)).isCanceled()) {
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
     * Adds a stage to the FTB team with this id. When no team has it, or team stages are off, the id is that of an
     * online player. The write to a team reaches its online members through {@link #publish}.
     */
    public static TeamStageResult addToTeam(MinecraftServer server, UUID teamId, ResourceLocation stage) {
        Set<UUID> members = EffectiveStages.teamMembers(teamId);
        if (members != null) {
            Set<ResourceLocation> owned = EffectiveStages.ofTeam(teamId);
            Set<ResourceLocation> missing = missingRequirements(stage, owned);
            if (!owned.contains(stage) && !missing.isEmpty()) {
                refuse(stage, "team " + teamId, missing);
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
        /** A required stage is missing. */
        REFUSED,
        /** Their file is the only place that has their stages: {@link PendingChanges} waits for their login. */
        AT_LOGIN
    }

    /**
     * For a player who is not online. There is nobody to ask, so {@link StageEvent.Adding} and {@link StageEvent.Removing}
     * do not fire. Online members of their party get the change like any other.
     */
    public static Away changeAway(MinecraftServer server, UUID playerId, ResourceLocation stage, boolean add) {
        Set<ResourceLocation> owned = EffectiveStages.storedAway(playerId);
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
        // Also when the party has it already: the player has earned it too.
        EffectiveStages.changeAway(playerId, stage, add);
        return changes ? Away.CHANGED : Away.UNCHANGED;
    }

    /**
     * The same rule for a mod that writes straight into a team, such as an FTB Quests Stage Reward set as a team reward:
     * the stage is there already, so the caller takes it out again. What the team had before is known from its online
     * members. Nobody online means nothing to compare with, and then nothing is refused.
     *
     * @param online players whose stages are those of this team
     * @param now    the stages of the team
     * @return the stages to take out
     */
    public static Set<ResourceLocation> refusedOnTeam(
            Collection<ServerPlayer> online, UUID teamId, Set<ResourceLocation> now) {
        Set<ResourceLocation> before = null;
        for (ServerPlayer player : online) {
            Set<ResourceLocation> known = KNOWN.get().get(player.getUUID());
            if (known != null) {
                before = before == null ? new HashSet<>() : before;
                before.addAll(known);
            }
        }
        if (before == null) {
            return Set.of();
        }
        Map<ResourceLocation, Set<ResourceLocation>> refused =
                StageAccounts.refusedOnTeam(before, now, StageChanges::requirements);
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

    /** In the log, because a quest reward or a script that grants too early shows nothing by itself. */
    public static void refuse(ResourceLocation stage, String owner, Set<ResourceLocation> missing) {
        Chapters.LOGGER.warn("Stage {} was not given to {}: it requires {}", stage, owner, missing);
    }

    /** @return {@code true} if the stage was removed; {@code false} if it was not there or a listener refused it */
    public static boolean remove(ServerPlayer player, ResourceLocation stage) {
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
            boolean fromTeam = EffectiveStages.isSharedWithParty(player);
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
        if (player.server.getPlayerList().getPlayer(player.getUUID()) == player) {
            KNOWN.get().put(player.getUUID(), Set.copyOf(EffectiveStages.view(player)));
        }
    }

    /** For a script or mod that grants a stage from its own login listener, before ours has run. */
    private static void rememberIfUnknown(ServerPlayer player) {
        if (!KNOWN.get().containsKey(player.getUUID())) {
            remember(player);
        }
    }

    public static void forget(ServerPlayer player) {
        OwnerRevision.next();
        KNOWN.get().remove(player.getUUID());
    }
}
