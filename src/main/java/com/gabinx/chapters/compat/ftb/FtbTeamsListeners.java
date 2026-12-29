package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.logic.BroughtStages;
import com.gabinx.chapters.logic.StageAccounts;
import com.gabinx.chapters.network.StageSync;
import com.gabinx.chapters.stage.OwnerRevision;
import com.gabinx.chapters.stage.PlayerStages;
import com.gabinx.chapters.stage.StageChanges;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.event.PlayerChangedTeamEvent;
import dev.ftb.mods.ftbteams.api.event.TeamPropertiesChangedEvent;
import dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Wires Chapters reactions to FTB Teams events. Only loaded when both
 * {@code ftblibrary} and {@code ftbteams} are present.
 */
final class FtbTeamsListeners {
    private FtbTeamsListeners() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> FtbTeamsBridge.rememberAll());
        NeoForge.EVENT_BUS.addListener((FTBTeamsEvent.TeamDeleted event) -> FtbTeamsBridge.forget(event.getEventData().team()));
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onPropertiesChanged);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onPlayerChangedTeam);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onJoinedParty);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onLeftParty);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onPlayerLoggedIn);
        Chapters.LOGGER.info("Chapters: FTB Teams listeners registered");
    }

    private static void onPropertiesChanged(FTBTeamsEvent.TeamPropertiesChanged event) {
        TeamPropertiesChangedEvent.Data data = event.getEventData();
        Team team = data.team();
        if (team == null || team.isClientTeam() || data.isClient()) {
            return;
        }
        boolean ownWrite = FtbTeamsBridge.isOwnWrite(team);
        // Also while the option is off: it can be turned on later.
        FtbTeamsBridge.forgetParsed(team);
        if (!TeamStageOwnership.isOn()) {
            FtbTeamsBridge.remember(team);
            return;
        }
        FtbTeamsBridge.adoptSharedDefault(team);
        List<ServerPlayer> online = onlineMembers(team);
        if (!ownWrite) {
            // The previous properties are no guide here: TeamStagesHelper edits the set before it copies them.
            Set<Identifier> before = FtbTeamsBridge.lastKnown(team);
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            Set<Identifier> global = StageChanges.globalOnTeam(
                    before, toIdentifiers(FtbTeamsBridge.readStageStrings(team)));
            if (!global.isEmpty()) {
                FtbTeamsBridge.takeOut(team, global);
                global.forEach(stage -> StageChanges.addToTeam(server, team.getId(), stage));
            }
            Set<Identifier> refused = StageChanges.refusedOnTeam(server, team.getId(), team.getMembers(), before,
                    toIdentifiers(FtbTeamsBridge.readStageStrings(team)));
            if (!refused.isEmpty()) {
                FtbTeamsBridge.takeOut(team, refused);
            }
        }
        FtbTeamsBridge.remember(team);
        FtbTeamsBridge.updateBrought(
                team, brought -> brought.keepOnly(toIdentifiers(FtbTeamsBridge.readStageStrings(team))));
        StageChanges.publish(online);
    }

    private static void onPlayerChangedTeam(FTBTeamsEvent.PlayerChangedTeam event) {
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        // The machines of a player who is offline follow the new team too.
        OwnerRevision.next();
        PlayerChangedTeamEvent.Data data = event.getEventData();
        ServerPlayer player = data.player();
        if (player == null || stagesMoveNext(data)) {
            return;
        }
        StageChanges.publish(List.of(player));
    }

    /**
     * FTB Teams announces the new team before the login, join or leave event in which the listeners below move the
     * stages. Until then the new team lacks them, and an audit would drop items the player is allowed to keep.
     */
    private static boolean stagesMoveNext(PlayerChangedTeamEvent.Data data) {
        Team previous = data.previousTeam();
        return previous == null
                || previous.isPlayerTeam()
                || previous.isPartyTeam() && data.team().isPlayerTeam();
    }

    /**
     * Party join: union previous personal stages + current party stages into the party store,
     * so every online member sees the merged set. The attachment is cleared once merged, so a stage
     * the party later removes cannot come back from it. A stage whose required stages are not all in the
     * party is held back: the player has it again when they leave.
     */
    private static void onJoinedParty(FTBTeamsEvent.PlayerJoinedPartyTeam event) {
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        var data = event.getEventData();
        Team party = data.team();
        Team previous = data.previousTeam();
        ServerPlayer player = data.player();
        if (party == null || party.isClientTeam()) {
            return;
        }

        Set<Identifier> partyIds = toIdentifiers(FtbTeamsBridge.readStageStrings(party));
        Set<Identifier> previousIds = previous != null
                ? toIdentifiers(FtbTeamsBridge.readStageStrings(previous))
                : Set.of();
        Set<Identifier> attachmentIds = player != null
                ? player.getData(ChaptersRegistries.PLAYER_STAGES.get()).view()
                : Set.of();
        Set<Identifier> mergedIds = StageAccounts.mergeOnPartyJoin(partyIds, previousIds, attachmentIds);
        Set<Identifier> refused = refusedOnJoin(party, partyIds, mergedIds);
        mergedIds.removeAll(refused);
        Set<String> merged = toStrings(mergedIds);
        UUID joined = player != null ? player.getUUID() : previous != null ? previous.getOwner() : null;
        if (joined != null) {
            BroughtStages brought = FtbTeamsBridge.broughtTo(party);
            brought.join(joined, partyIds, StageAccounts.mergeOnPartyJoin(Set.of(), previousIds, attachmentIds), refused);
            FtbTeamsBridge.saveBrought(party, brought);
        }

        FtbTeamsBridge.writeStageStrings(party, merged);
        if (player != null) {
            FtbTeamsBridge.addToOwnTeam(player.getUUID(), toStrings(attachmentIds));
            player.setData(ChaptersRegistries.PLAYER_STAGES.get(), PlayerStages.empty());
        }
        Chapters.LOGGER.info(
                "Chapters: merged {} stage(s) into party {} after {} joined",
                merged.size(),
                party.getShortName(),
                player != null ? player.getGameProfile().name() : "?"
        );
        // writeStageStrings already fires TeamPropertiesChanged → propagateToTeamMembers
    }

    /** Whoever creates a party is alone in it, and nobody gains anything yet: they keep all they have. */
    private static Set<Identifier> refusedOnJoin(
            Team party, Set<Identifier> before, Set<Identifier> merged) {
        if (party.getMembers().size() <= 1) {
            return Set.of();
        }
        Map<Identifier, Set<Identifier>> refused =
                StageAccounts.refusedOnTeam(before, merged, StageChanges::requirementsOfTeam);
        refused.forEach((stage, missing) -> StageChanges.refuse(stage, "party " + party.getShortName(), missing));
        return refused.keySet();
    }

    /**
     * Party leave: write what the player leaves with onto their personal team, no longer synced with the party. By
     * default that is what they earned themselves, not a copy of the party's stages; see {@link ChaptersConfig#keepPartyStagesOnLeave()}.
     * The party then loses what they alone had brought; see {@link ChaptersConfig#partyKeepsBroughtStages()}.
     */
    private static void onLeftParty(FTBTeamsEvent.PlayerLeftPartyTeam event) {
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        var data = event.getEventData();
        Team party = data.team();
        Team personal = data.playerTeam();
        ServerPlayer player = data.player();

        Set<Identifier> partyIds =
                party != null ? toIdentifiers(FtbTeamsBridge.readStageStrings(party)) : Set.of();
        Set<Identifier> snapshot = StageAccounts.stagesAfterPartyLeave(
                partyIds,
                personal != null ? toIdentifiers(FtbTeamsBridge.readStageStrings(personal)) : Set.of(),
                ChaptersConfig.keepPartyStagesOnLeave()
        );
        if (party != null && !party.isClientTeam()) {
            snapshot.addAll(takeOutOfParty(party, data.playerId(), partyIds, data.teamDeleted()));
        }
        if (personal != null && !personal.isClientTeam()) {
            FtbTeamsBridge.writeStageStrings(personal, toStrings(snapshot));
            Chapters.LOGGER.info(
                    "Chapters: {} party stage(s) stay on personal team {} after leave",
                    snapshot.size(),
                    personal.getShortName()
            );
        }

        if (player != null) {
            StageChanges.publish(List.of(player));
        }
    }

    /** @return what the player could not bring, which is theirs again */
    private static Set<Identifier> takeOutOfParty(
            Team party, UUID player, Set<Identifier> stages, boolean partyIsGone) {
        BroughtStages brought = FtbTeamsBridge.broughtTo(party);
        if (brought.isEmpty()) {
            return Set.of();
        }
        Set<Identifier> heldBack = brought.takeHeldBack(player);
        Set<Identifier> lost =
                brought.leave(player, stages, ChaptersConfig.partyKeepsBroughtStages(), StageChanges::requirementsOfTeam);
        if (partyIsGone) {
            FtbTeamsBridge.saveBrought(party, new BroughtStages());
            return heldBack;
        }
        FtbTeamsBridge.saveBrought(party, brought);
        if (!lost.isEmpty()) {
            Set<Identifier> left = new HashSet<>(stages);
            left.removeAll(lost);
            FtbTeamsBridge.writeStageStrings(party, toStrings(left));
            Chapters.LOGGER.info("Chapters: {} stage(s) left party {} with the member who brought them: {}",
                    lost.size(), party.getShortName(), lost);
        }
        return heldBack;
    }

    /**
     * One-time migration: when a player logs in for the first time after FTB Teams
     * is installed, copy any pre-existing per-player attachment stages into their
     * personal team's {@code TEAM_STAGES}. Skipped for party teams to avoid leaking
     * personal stages into a shared party.
     */
    private static void onPlayerLoggedIn(FTBTeamsEvent.TeamPlayerLoggedIn event) {
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        var data = event.getEventData();
        ServerPlayer player = data.player();
        if (player == null) {
            return;
        }

        Team team = data.team();
        PlayerStages legacy = player.getData(ChaptersRegistries.PLAYER_STAGES.get());
        boolean isParty = team != null && !team.isClientTeam() && team.isPartyTeam();
        if (team == null || team.isClientTeam()
                || !StageAccounts.shouldMigrateLegacy(isParty, legacy.view().isEmpty())) {
            StageChanges.remember(player);
            StageSync.sendStages(player);
            return;
        }

        // Moving stages the player already had is not a gain, so no listener should hear about it.
        StageChanges.forget(player);

        // One write for the whole set: each write fires PROPERTIES_CHANGED, which syncs and audits every member.
        Set<String> teamStages = FtbTeamsBridge.readStageStrings(team);
        int before = teamStages.size();
        teamStages.addAll(toStrings(legacy.view()));
        int added = teamStages.size() - before;
        if (added > 0) {
            FtbTeamsBridge.writeStageStrings(team, teamStages);
        }
        player.setData(ChaptersRegistries.PLAYER_STAGES.get(), PlayerStages.empty());
        if (added > 0) {
            Chapters.LOGGER.info(
                    "Chapters: migrated {} legacy stage(s) from player {} attachment into personal team {}",
                    added,
                    player.getGameProfile().name(),
                    team.getShortName()
            );
        }
        StageChanges.remember(player);
        StageSync.sendStages(player);
    }

    private static List<ServerPlayer> onlineMembers(Team team) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return List.of();
        }
        List<ServerPlayer> online = new ArrayList<>();
        for (UUID memberId : team.getMembers()) {
            ServerPlayer member = server.getPlayerList().getPlayer(memberId);
            if (member != null && belongsToTeam(member, team)) {
                online.add(member);
            }
        }
        return online;
    }

    private static boolean belongsToTeam(ServerPlayer player, Team team) {
        return FTBTeamsAPI.api().getManager().getTeamForPlayer(player)
                .map(t -> t.getId().equals(team.getId()))
                .orElse(false);
    }

    private static Set<Identifier> toIdentifiers(Iterable<String> raw) {
        Set<Identifier> out = new HashSet<>();
        for (String s : raw) {
            Identifier rl = Identifier.tryParse(s);
            if (rl != null) {
                out.add(rl);
            }
        }
        return out;
    }

    private static Set<String> toStrings(Set<Identifier> ids) {
        Set<String> out = new HashSet<>();
        for (Identifier id : ids) {
            out.add(id.toString());
        }
        return out;
    }
}
