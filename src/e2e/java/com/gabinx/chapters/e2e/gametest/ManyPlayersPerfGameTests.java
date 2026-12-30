package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.stage.StageManager;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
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

/**
 * What Chapters costs a server with 100 players online, on the pack of {@link PerfGameTests}: all in one FTB party, in 25
 * parties of four, and each on their own.
 */
@GameTestHolder("chapters_perf")
@PrefixGameTestTemplate(false)
public class ManyPlayersPerfGameTests {
    private static final int PLAYERS = 100;
    /** Locks every item of the test mod, like 19 others. Any of them unlocks it. */
    private static final ResourceLocation WHOLE_MOD = stage("e2e_perf_ns_0");
    private static final int STAGES = 40;
    private static final int RUNS = 15;

    private static final Map<String, Double> LIMITS = Map.ofEntries(
            Map.entry("players100_stage_read_ns", 500.0),
            Map.entry("players100_checks_of_one_second_ms", 2.9),
            Map.entry("players100_party_grant_ms", 1.2),
            Map.entry("players100_party_loss_ms", 4.3),
            Map.entry("players100_reload_one_lock_ms", 41.0),
            Map.entry("parties25_stage_read_ns", 500.0),
            Map.entry("parties25_checks_of_one_second_ms", 2.9),
            Map.entry("parties25_party_grant_ms", 0.045),
            Map.entry("parties25_party_loss_ms", 0.14),
            Map.entry("alone100_stage_read_ns", 500.0),
            Map.entry("alone100_checks_of_one_second_ms", 2.9),
            Map.entry("alone100_party_grant_ms", 0.03),
            Map.entry("alone100_party_loss_ms", 0.06),
            // One message for each member, with the stage alone.
            Map.entry("players100_party_grant_payloads", 1.0 * PLAYERS),
            Map.entry("players100_party_grant_kib", 3.0),
            Map.entry("parties25_party_grant_payloads", 4.0),
            Map.entry("alone100_party_grant_payloads", 1.0),
            // The one lock that changed, for each player. The whole list would be 11 364 KiB.
            Map.entry("players100_reload_one_lock_kib", 12.0));

    private static volatile boolean sink;

    private ManyPlayersPerfGameTests() {
    }

    @GameTest(template = "empty", batch = "chaptersperf_players", timeoutTicks = 6000)
    public static void hundredPlayers(GameTestHelper helper) {
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
        PerfRows rows = new PerfRows(LIMITS);
        measure(helper, rows, "players100", PLAYERS);
        measure(helper, rows, "parties25", 4);
        measure(helper, rows, "alone100", 1);
        rows.write(helper.getLevel().getServer(), "perf-players.tsv");
        String failure = rows.failure();
        helper.assertTrue(failure.isEmpty(), failure);
        helper.succeed();
    }

    /** @param partySize how many players share their stages. 1 for no party */
    private static void measure(GameTestHelper helper, PerfRows rows, String name, int partySize) {
        List<E2ePlayers.Joined> joined = new ArrayList<>();
        for (int i = 0; i < PLAYERS; i++) {
            joined.add(E2ePlayers.join(helper));
        }
        List<ServerPlayer> players = joined.stream().map(E2ePlayers.Joined::player).toList();
        for (int first = 0; first < PLAYERS; first += partySize) {
            if (partySize > 1) {
                formParty(players.subList(first, first + partySize));
            }
            ChaptersAPI.addStage(players.get(first), WHOLE_MOD);
        }
        players.forEach(ManyPlayersPerfGameTests::fillInventory);

        rows.add(name + "_stage_read_ns", median(() -> readStages(players)) / (PLAYERS * STAGES));
        rows.add(name + "_checks_of_one_second_ms", median(() -> oneSecond(players)) / 1e6);
        for (ServerPlayer player : players) {
            helper.assertTrue(player.getInventory().getFreeSlot() == -1, "everybody owns the stage: nothing is thrown out");
        }

        ServerPlayer one = players.getFirst();
        ResourceLocation stage = stage("e2e_perf_1");
        rows.add(name + "_party_grant_ms", median(
                () -> ChaptersAPI.addStage(one, stage), () -> ChaptersAPI.removeStage(one, stage)) / 1e6);
        rows.add(name + "_party_loss_ms", median(
                () -> ChaptersAPI.removeStage(one, stage), () -> ChaptersAPI.addStage(one, stage)) / 1e6);
        joined.forEach(E2ePlayers.Joined::drainPayloads);
        ChaptersAPI.addStage(one, stage("e2e_perf_2"));
        List<CustomPacketPayload> sent = sentTo(joined);
        rows.add(name + "_party_grant_payloads", sent.size());
        rows.add(name + "_party_grant_kib", sent.stream().mapToInt(E2ePlayers::bytesOf).sum() / 1024.0);
        helper.assertTrue(ChaptersAPI.hasStage(players.get(partySize - 1), stage("e2e_perf_2")), "the party shares its stages");

        // One more locked item, then one less, as when a pack author edits a file.
        boolean[] locked = new boolean[1];
        rows.add(name + "_reload_one_lock_ms", median(() -> lockOneItem(locked[0] = !locked[0])) / 1e6);
        joined.forEach(E2ePlayers.Joined::drainPayloads);
        lockOneItem(true);
        rows.add(name + "_reload_one_lock_kib", sentTo(joined).stream().mapToInt(E2ePlayers::bytesOf).sum() / 1024.0);
        lockOneItem(false);

        players.forEach(player -> player.level().getServer().getPlayerList().remove(player));
    }

    /** Without the reload of the game itself, which reads every recipe and tag again. */
    private static void lockOneItem(boolean locked) {
        JsonArray items = new JsonArray();
        if (locked) {
            items.add("minecraft:stick");
        }
        JsonObject json = new JsonObject();
        json.add("items", items);
        StageManager.get().updateFiles(Map.of(stage("e2e_perf_edited"), json));
    }

    private static List<CustomPacketPayload> sentTo(List<E2ePlayers.Joined> players) {
        return players.stream().flatMap(player -> player.drainPayloads().stream())
                .filter(payload -> payload.type().id().getNamespace().equals("chapters")).toList();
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
        return median(action, () -> {
        });
    }

    /** @param undo brings back what the action needs, and is not timed */
    private static double median(Runnable action, Runnable undo) {
        long[] nanos = new long[RUNS];
        for (int run = 0; run < 2 * RUNS; run++) {
            long start = System.nanoTime();
            action.run();
            nanos[run % RUNS] = System.nanoTime() - start;
            undo.run();
        }
        Arrays.sort(nanos);
        return nanos[RUNS / 2];
    }

    private static ResourceLocation stage(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters", path);
    }
}
