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
import net.minecraft.resources.ResourceLocation;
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

//? if <26 {
import dev.ftb.mods.ftbteams.api.event.PlayerJoinedPartyTeamEvent;
import dev.ftb.mods.ftbteams.api.event.PlayerLeftPartyTeamEvent;
import dev.ftb.mods.ftbteams.api.event.PlayerLoggedInAfterTeamEvent;
import dev.ftb.mods.ftbteams.api.event.TeamEvent;
//?} else {
/*import dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent;
*///?}

/**
 * Wires Chapters reactions to FTB Teams events. Only loaded when both
 * {@code ftblibrary} and {@code ftbteams} are present.
 */
final class FtbTeamsListeners {
    private FtbTeamsListeners() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> FtbTeamsBridge.rememberAll());
        //? if <26 {
        TeamEvent.DELETED.register(event -> FtbTeamsBridge.forget(event.getTeam()));
        TeamEvent.PROPERTIES_CHANGED.register(FtbTeamsListeners::onPropertiesChanged);
        TeamEvent.PLAYER_CHANGED.register(FtbTeamsListeners::onPlayerChangedTeam);
        TeamEvent.PLAYER_JOINED_PARTY.register(FtbTeamsListeners::onJoinedParty);
        TeamEvent.PLAYER_LEFT_PARTY.register(FtbTeamsListeners::onLeftParty);
        TeamEvent.PLAYER_LOGGED_IN.register(FtbTeamsListeners::onPlayerLoggedIn);
        //?} else {
        /*NeoForge.EVENT_BUS.addListener((FTBTeamsEvent.TeamDeleted event) -> FtbTeamsBridge.forget(event.getEventData().team()));
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onPropertiesChanged);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onPlayerChangedTeam);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onJoinedParty);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onLeftParty);
        NeoForge.EVENT_BUS.addListener(FtbTeamsListeners::onPlayerLoggedIn);
        *///?}
        Chapters.LOGGER.info("Chapters: FTB Teams listeners registered");
    }

    //? if <26 {
    private static void onPropertiesChanged(TeamPropertiesChangedEvent event) {
        Team team = event.getTeam();
        if (team == null || team.isClientTeam()) {
    //?} else {
    /*private static void onPropertiesChanged(FTBTeamsEvent.TeamPropertiesChanged event) {
        TeamPropertiesChangedEvent.Data data = event.getEventData();
        Team team = data.team();
        if (team == null || team.isClientTeam() || data.isClient()) {
    *///?}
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
            Set<ResourceLocation> before = FtbTeamsBridge.lastKnown(team);
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            Set<ResourceLocation> global = StageChanges.globalOnTeam(
                    before, toResourceLocations(FtbTeamsBridge.readStageStrings(team)));
            if (!global.isEmpty()) {
                FtbTeamsBridge.takeOut(team, global);
                global.forEach(stage -> StageChanges.addToTeam(server, team.getId(), stage));
            }
            Set<ResourceLocation> refused = StageChanges.refusedOnTeam(server, team.getId(), team.getMembers(), before,
                    toResourceLocations(FtbTeamsBridge.readStageStrings(team)));
            if (!refused.isEmpty()) {
                FtbTeamsBridge.takeOut(team, refused);
            }
        }
        FtbTeamsBridge.remember(team);
        FtbTeamsBridge.updateBrought(
                team, brought -> brought.keepOnly(toResourceLocations(FtbTeamsBridge.readStageStrings(team))));
        StageChanges.publish(online);
    }

    //? if <26 {
    private static void onPlayerChangedTeam(PlayerChangedTeamEvent event) {
    //?} else {
    /*private static void onPlayerChangedTeam(FTBTeamsEvent.PlayerChangedTeam event) {
    *///?}
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        // The machines of a player who is offline follow the new team too.
        OwnerRevision.next();
        //? if <26 {
        ServerPlayer player = event.getPlayer();
        if (player == null || stagesMoveNext(event)) {
        //?} else {
        /*PlayerChangedTeamEvent.Data data = event.getEventData();
        ServerPlayer player = data.player();
        if (player == null || stagesMoveNext(data)) {
        *///?}
            return;
        }
        StageChanges.publish(List.of(player));
    }

    /**
     * FTB Teams announces the new team before the login, join or leave event in which the listeners below move the
     * stages. Until then the new team lacks them, and an audit would drop items the player is allowed to keep.
     */
    //? if <26 {
    private static boolean stagesMoveNext(PlayerChangedTeamEvent event) {
        Team previous = event.getPreviousTeam().orElse(null);
        return previous == null
                || previous.isPlayerTeam()
                || previous.isPartyTeam() && event.getTeam().isPlayerTeam();
    //?} else {
    /*private static boolean stagesMoveNext(PlayerChangedTeamEvent.Data data) {
        Team previous = data.previousTeam();
        return previous == null
                || previous.isPlayerTeam()
                || previous.isPartyTeam() && data.team().isPlayerTeam();
    *///?}
    }

    /**
     * Party join: union previous personal stages + current party stages into the party store,
     * so every online member sees the merged set. The attachment is cleared once merged, so a stage
     * the party later removes cannot come back from it. A stage whose required stages are not all in the
     * party is held back: the player has it again when they leave.
     */
    //? if <26 {
    private static void onJoinedParty(PlayerJoinedPartyTeamEvent event) {
    //?} else {
    /*private static void onJoinedParty(FTBTeamsEvent.PlayerJoinedPartyTeam event) {
    *///?}
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        //? if <26 {
        Team party = event.getTeam();
        Team previous = event.getPreviousTeam();
        ServerPlayer player = event.getPlayer();
        //?} else {
        /*var data = event.getEventData();
        Team party = data.team();
        Team previous = data.previousTeam();
        ServerPlayer player = data.player();
        *///?}
        if (party == null || party.isClientTeam()) {
            return;
        }

        Set<ResourceLocation> partyIds = toResourceLocations(FtbTeamsBridge.readStageStrings(party));
        Set<ResourceLocation> previousIds = previous != null
                ? toResourceLocations(FtbTeamsBridge.readStageStrings(previous))
                : Set.of();
        Set<ResourceLocation> attachmentIds = player != null
                ? player.getData(ChaptersRegistries.PLAYER_STAGES.get()).view()
                : Set.of();
        Set<ResourceLocation> mergedIds = StageAccounts.mergeOnPartyJoin(partyIds, previousIds, attachmentIds);
        Set<ResourceLocation> refused = refusedOnJoin(party, partyIds, mergedIds);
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
                player != null ? player.getGameProfile().getName() : "?"
        );
    }

    /** Whoever creates a party is alone in it, and nobody gains anything yet: they keep all they have. */
    private static Set<ResourceLocation> refusedOnJoin(
            Team party, Set<ResourceLocation> before, Set<ResourceLocation> merged) {
        if (party.getMembers().size() <= 1) {
            return Set.of();
        }
        Map<ResourceLocation, Set<ResourceLocation>> refused =
                StageAccounts.refusedOnTeam(before, merged, StageChanges::requirementsOfTeam);
        refused.forEach((stage, missing) -> StageChanges.refuse(stage, "party " + party.getShortName(), missing));
        return refused.keySet();
    }

    /**
     * Party leave: write what the player leaves with onto their personal team, no longer synced with the party. By
     * default that is what they earned themselves, not a copy of the party's stages; see {@link ChaptersConfig#keepPartyStagesOnLeave()}.
     * The party then loses what they alone had brought; see {@link ChaptersConfig#partyKeepsBroughtStages()}.
     */
    //? if <26 {
    private static void onLeftParty(PlayerLeftPartyTeamEvent event) {
    //?} else {
    /*private static void onLeftParty(FTBTeamsEvent.PlayerLeftPartyTeam event) {
    *///?}
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        //? if <26 {
        Team party = event.getTeam();
        Team personal = event.getPlayerTeam();
        ServerPlayer player = event.getPlayer();
        //?} else {
        /*var data = event.getEventData();
        Team party = data.team();
        Team personal = data.playerTeam();
        ServerPlayer player = data.player();
        *///?}

        Set<ResourceLocation> partyIds =
                party != null ? toResourceLocations(FtbTeamsBridge.readStageStrings(party)) : Set.of();
        Set<ResourceLocation> snapshot = StageAccounts.stagesAfterPartyLeave(
                partyIds,
                personal != null ? toResourceLocations(FtbTeamsBridge.readStageStrings(personal)) : Set.of(),
                ChaptersConfig.keepPartyStagesOnLeave()
        );
        if (party != null && !party.isClientTeam()) {
            //? if <26 {
            snapshot.addAll(takeOutOfParty(party, event.getPlayerId(), partyIds, event.getTeamDeleted()));
            //?} else {
            /*snapshot.addAll(takeOutOfParty(party, data.playerId(), partyIds, data.teamDeleted()));
            *///?}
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
    private static Set<ResourceLocation> takeOutOfParty(
            Team party, UUID player, Set<ResourceLocation> stages, boolean partyIsGone) {
        BroughtStages brought = FtbTeamsBridge.broughtTo(party);
        if (brought.isEmpty()) {
            return Set.of();
        }
        Set<ResourceLocation> heldBack = brought.takeHeldBack(player);
        Set<ResourceLocation> lost =
                brought.leave(player, stages, ChaptersConfig.partyKeepsBroughtStages(), StageChanges::requirementsOfTeam);
        if (partyIsGone) {
            //? if >=26 {
            /*FtbTeamsBridge.saveBrought(party, new BroughtStages());
            *///?}
            return heldBack;
        }
        FtbTeamsBridge.saveBrought(party, brought);
        if (!lost.isEmpty()) {
            Set<ResourceLocation> left = new HashSet<>(stages);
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
    //? if <26 {
    private static void onPlayerLoggedIn(PlayerLoggedInAfterTeamEvent event) {
    //?} else {
    /*private static void onPlayerLoggedIn(FTBTeamsEvent.TeamPlayerLoggedIn event) {
    *///?}
        if (!TeamStageOwnership.isOn()) {
            return;
        }
        //? if <26 {
        ServerPlayer player = event.getPlayer();
        //?} else {
        /*var data = event.getEventData();
        ServerPlayer player = data.player();
        *///?}
        if (player == null) {
            return;
        }

        //? if <26 {
        Team team = event.getTeam();
        //?} else {
        /*Team team = data.team();
        *///?}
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
                    player.getGameProfile().getName(),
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

    private static Set<ResourceLocation> toResourceLocations(Iterable<String> raw) {
        Set<ResourceLocation> out = new HashSet<>();
        for (String s : raw) {
            ResourceLocation rl = ResourceLocation.tryParse(s);
            if (rl != null) {
                out.add(rl);
            }
        }
        return out;
    }

    private static Set<String> toStrings(Set<ResourceLocation> ids) {
        Set<String> out = new HashSet<>();
        for (ResourceLocation id : ids) {
            out.add(id.toString());
        }
        return out;
    }
}
