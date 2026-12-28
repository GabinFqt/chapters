package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.event.InventoryAuditor;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** What Chapters costs a server with 100 players online, all in one FTB party, on the pack of {@link PerfGameTests}. */
@GameTestHolder("chapters_perf")
@PrefixGameTestTemplate(false)
public class ManyPlayersPerfGameTests {
    private static final int PLAYERS = 100;
    /** Locks every item of the test mod, like 19 others. Any of them unlocks it. */
    private static final ResourceLocation WHOLE_MOD = stage("e2e_perf_ns_0");
    private static final int STAGES = 40;
    private static final int RUNS = 15;

    private static final Map<String, Double> LIMITS = Map.of(
            "players100_stage_read_ns", 500.0,
            "players100_checks_of_one_second_ms", 2.9,
            "players100_party_grant_ms", 3.6,
            // One message for each player, whatever the number of stages and locks.
            "players100_party_grant_payloads", 1.0 * PLAYERS);

    private static volatile boolean sink;

    private ManyPlayersPerfGameTests() {
    }

    @GameTest(template = "empty", batch = "chaptersperf_players", timeoutTicks = 6000)
    public static void hundredPlayers(GameTestHelper helper) {
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
        List<E2ePlayers.Joined> joined = new ArrayList<>();
        for (int i = 0; i < PLAYERS; i++) {
            joined.add(E2ePlayers.join(helper));
        }
        List<ServerPlayer> players = joined.stream().map(E2ePlayers.Joined::player).toList();
        formParty(players);
        ChaptersAPI.addStage(players.getFirst(), WHOLE_MOD);
        players.forEach(ManyPlayersPerfGameTests::fillInventory);

        PerfRows rows = new PerfRows(LIMITS);
        rows.add("players100_stage_read_ns", median(() -> readStages(players)) / (PLAYERS * STAGES));
        rows.add("players100_checks_of_one_second_ms", median(() -> oneSecond(players)) / 1e6);
        for (ServerPlayer player : players) {
            helper.assertTrue(player.getInventory().getFreeSlot() == -1, "the party owns the stage: nothing is thrown out");
        }

        boolean[] has = new boolean[1];
        rows.add("players100_party_grant_ms", median(() -> {
            if (has[0]) {
                ChaptersAPI.removeStage(players.getFirst(), stage("e2e_perf_1"));
            } else {
                ChaptersAPI.addStage(players.getFirst(), stage("e2e_perf_1"));
            }
            has[0] = !has[0];
        }) / 1e6);
        joined.forEach(E2ePlayers.Joined::drainPayloads);
        ChaptersAPI.addStage(players.getFirst(), stage("e2e_perf_2"));
        rows.add("players100_party_grant_payloads", joined.stream().flatMap(player -> player.drainPayloads().stream())
                .filter(payload -> payload.type().id().getNamespace().equals("chapters")).count());
        helper.assertTrue(ChaptersAPI.hasStage(players.getLast(), stage("e2e_perf_2")), "the party shares its stages");

        players.forEach(player -> player.server.getPlayerList().remove(player));
        rows.write(helper.getLevel().getServer(), "perf-players.tsv");
        String failure = rows.tooSlow();
        helper.assertTrue(failure.isEmpty(), failure);
        helper.succeed();
    }

    private static void formParty(List<ServerPlayer> players) {
        try {
            Team team = FTBTeamsAPI.api().getManager().createPartyTeam(players.getFirst(), "perf100", null, null);
            for (ServerPlayer player : players.subList(1, players.size())) {
                team.getClass().getMethod("join", ServerPlayer.class).invoke(team, player);
            }
        } catch (ReflectiveOperationException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException("perf party setup failed", e);
        }
    }

    /** With items that some stage locks and that the party has unlocked, so that every slot is checked to the end. */
    private static void fillInventory(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            // Armour slots: a stack there would be taken off.
            if (slot < Inventory.INVENTORY_SIZE || slot == Inventory.SLOT_OFFHAND) {
                inventory.setItem(slot, new ItemStack(BuiltInRegistries.ITEM.get(
                        ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_" + slot))));
            }
        }
    }

    private static void readStages(List<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            for (int s = 0; s < STAGES; s++) {
                sink = ChaptersAPI.hasStage(player, stage("e2e_perf_" + s));
            }
        }
    }

    /** What Chapters does for all players in the 20 ticks of a second: each inventory is checked once. */
    private static void oneSecond(List<ServerPlayer> players) {
        for (int tick = 0; tick < 20; tick++) {
            for (ServerPlayer player : players) {
                player.tickCount++;
                InventoryAuditor.onTick(new PlayerTickEvent.Post(player));
            }
        }
    }

    private static double median(Runnable action) {
        long[] nanos = new long[RUNS];
        for (int run = 0; run < 2 * RUNS; run++) {
            long start = System.nanoTime();
            action.run();
            nanos[run % RUNS] = System.nanoTime() - start;
        }
        Arrays.sort(nanos);
        return nanos[RUNS / 2];
    }

    private static ResourceLocation stage(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters", path);
    }
}
