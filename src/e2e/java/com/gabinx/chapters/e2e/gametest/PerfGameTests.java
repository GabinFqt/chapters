package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersAPI;
import com.gabinx.chapters.compat.RecipeHash;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStructures;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.event.EntityHandler;
import com.gabinx.chapters.event.InventoryAuditor;
import com.gabinx.chapters.event.PickupHandler;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.loot.LockedLootModifier;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StructureLocks;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Server timings for the perf pack, with limits. In a CI job of its own, not in the {@code chapters} namespace.
 * Uses only APIs that exist before and after the lock-check speedup.
 */
@GameTestHolder("chapters_perf")
@PrefixGameTestTemplate(false)
public class PerfGameTests {
    private static final ResourceLocation BULK = ResourceLocation.fromNamespaceAndPath("chapters", "e2e_perf_bulk");
    private static final ResourceLocation PROBE = ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_0");

    @GameTest(template = "empty", batch = "chaptersperf", timeoutTicks = 6000)
    public static void measure(GameTestHelper helper) {
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(false);
        helper.assertTrue(StageManager.get().get(BULK).isPresent(), "perf pack stage was not loaded");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(PROBE), "perf items were not registered");
        E2ePlayers.Joined solo = E2ePlayers.join(helper);
        StringBuilder report = new StringBuilder();
        report.append("login_ms\t").append(fmt(ms(time(() -> E2ePlayers.join(helper))))).append("\n");

        ClientboundStageIndicesPayload payload = indices();
        byte[] encoded = encode(payload);
        report.append("index_bytes\t").append(encoded.length).append("\n");
        report.append("index_encode_ms\t").append(fmt(median(5, () -> encode(indices())))).append("\n");

        ItemStack locked = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
        ItemEntity entity = new ItemEntity(helper.getLevel(), 0, 0, 0, locked);
        int pickupOps = 2_000;
        report.append("pickup_ns\t").append(fmt(nsPer(time(() -> {
            for (int i = 0; i < pickupOps; i++) {
                PickupHandler.onPickup(new ItemEntityPickupEvent.Pre(solo.player(), entity));
            }
        }), pickupOps))).append("\n");

        for (int slot = 0; slot < solo.player().getInventory().getContainerSize(); slot++) {
            solo.player().getInventory().setItem(slot, new ItemStack(Items.STONE));
        }
        int audits = 200;
        report.append("audit_us\t").append(fmt(usPer(time(() -> {
            for (int i = 0; i < audits; i++) {
                InventoryAuditor.auditNow(solo.player());
            }
        }), audits))).append("\n");
        solo.player().getInventory().clearContent();

        report.append("craft_miss_us\t").append(fmt(usPer(time(() -> {
            for (int i = 0; i < 20; i++) {
                E2eSupport.craft(solo.player(), E2eSupport.grid(new ItemStack(Items.STICK), new ItemStack(Items.STONE)));
            }
        }), 20))).append("\n");

        report.append("add_stage_ms\t").append(fmt(ms(time(() -> ChaptersAPI.addStage(solo.player(), BULK))))).append("\n");
        report.append("remove_stage_ms\t").append(fmt(ms(time(() -> ChaptersAPI.removeStage(solo.player(), BULK))))).append("\n");

        // Rebuild of every lock index from the loaded definitions (part of /reload and of every KubeJS flush).
        var definitions = new java.util.LinkedHashMap<>(StageManager.get().book().allDefinitions());
        report.append("rebuild_ms\t").append(fmt(median(7, () -> StageManager.get().book().replaceDatapack(definitions)))).append("\n");

        // What a client does at a login for each recipe whose outputs it must not work out again.
        var recipes = helper.getLevel().getRecipeManager().getRecipes();
        report.append("recipe_hash_us\t").append(fmt(median(5, () -> {
            RecipeHash hash = new RecipeHash(helper.getLevel().registryAccess());
            recipes.forEach(recipe -> sink = hash.of(recipe.value()));
        }) * 1_000.0 / recipes.size())).append("\n");

        measureWorld(helper, solo.player(), report);

        int lookups = 200_000;
        java.util.Set<ResourceLocation> owned = new java.util.LinkedHashSet<>();
        for (int s = 0; s < PERF_STAGES; s += 2) {
            owned.add(perfStage(s));
        }

        int soloChanges = 2 * PERF_STAGES;
        report.append("stage_change_ms\t").append(fmt(ms(time(() -> {
            for (int s = 0; s < PERF_STAGES; s++) {
                ChaptersAPI.addStage(solo.player(), perfStage(s));
            }
            for (int s = 0; s < PERF_STAGES; s++) {
                ChaptersAPI.removeStage(solo.player(), perfStage(s));
            }
        })) / soloChanges)).append("\n");
        ResourceLocation[] ids = new ResourceLocation[64];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_" + (i * 31 % 2000));
        }
        report.append("lookup_ns\t").append(fmt(median(5, () -> {
            int hits = 0;
            for (int i = 0; i < lookups; i++) {
                if (StageManager.get().book().isRestricted(ContentKind.ITEM, ids[i & 63], owned, Restriction.PICKUP)) {
                    hits++;
                }
            }
            sink = hits;
        }) * 1_000_000.0 / lookups)).append("\n");

        if (FTBTeamsAPI.api().isManagerLoaded()) {
            ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
            try {
                Team team = FTBTeamsAPI.api().getManager().createPartyTeam(solo.player(), "perf", null, null);
                E2ePlayers.Joined other = E2ePlayers.join(helper);
                team.getClass().getMethod("join", ServerPlayer.class).invoke(team, other.player());
                report.append("party_add_ms\t").append(fmt(ms(time(() -> ChaptersAPI.addStage(solo.player(), BULK))))).append("\n");
                report.append("party_remove_ms\t").append(fmt(ms(time(() -> ChaptersAPI.removeStage(solo.player(), BULK))))).append("\n");

                // 40 adds then 40 removes on a 2-player party: time and bytes sent to both clients per change.
                solo.drainPayloads();
                other.drainPayloads();
                int changes = 2 * PERF_STAGES;
                long partyNanos = time(() -> {
                    for (int s = 0; s < PERF_STAGES; s++) {
                        ChaptersAPI.addStage(solo.player(), perfStage(s));
                    }
                    for (int s = 0; s < PERF_STAGES; s++) {
                        ChaptersAPI.removeStage(solo.player(), perfStage(s));
                    }
                });
                long[] sent = sentTotals(solo, other);
                report.append("party_change_ms\t").append(fmt(ms(partyNanos) / changes)).append("\n");
                report.append("party_change_payloads\t").append(fmt((double) sent[0] / changes)).append("\n");
                report.append("party_change_index_payloads\t").append(fmt((double) sent[1] / changes)).append("\n");
                report.append("party_change_kib\t").append(fmt(sent[2] / 1024.0 / changes)).append("\n");

                // First login after FTB Teams is added: 40 stages in the player file move onto the personal team.
                E2ePlayers.Joined legacy = E2ePlayers.join(helper);
                Team personal = FTBTeamsAPI.api().getManager().getTeamForPlayer(legacy.player()).orElseThrow();
                java.util.List<ResourceLocation> legacyStages = new java.util.ArrayList<>();
                for (int s = 0; s < PERF_STAGES; s++) {
                    legacyStages.add(perfStage(s));
                }
                legacy.player().setData(
                        com.gabinx.chapters.ChaptersRegistries.PLAYER_STAGES.get(),
                        new com.gabinx.chapters.stage.PlayerStages(legacyStages));
                legacy.drainPayloads();
                long migrateNanos = time(() -> dev.ftb.mods.ftbteams.api.event.TeamEvent.PLAYER_LOGGED_IN.invoker().accept(
                        new dev.ftb.mods.ftbteams.api.event.PlayerLoggedInAfterTeamEvent(personal, legacy.player())));
                long[] migrateSent = sentTotals(legacy);
                helper.assertTrue(
                        ChaptersAPI.getStages(legacy.player()).size() == PERF_STAGES, "migration should move every stage");
                report.append("migrate40_ms\t").append(fmt(ms(migrateNanos))).append("\n");
                report.append("migrate40_index_payloads\t").append(migrateSent[1]).append("\n");
                report.append("migrate40_kib\t").append(fmt(migrateSent[2] / 1024.0)).append("\n");
            } catch (ReflectiveOperationException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new IllegalStateException("perf party setup failed", e);
            }
        }

        var server = solo.player().server;
        long reloadStart = System.nanoTime();
        // Read on a tick of the test: a failure thrown inside the reload's callback would be lost until the timeout.
        AtomicReference<String> outcome = new AtomicReference<>();
        String soFar = report.toString();
        server.reloadResources(server.getPackRepository().getSelectedIds()).whenCompleteAsync((ignored, error) -> {
            if (error != null) {
                outcome.set("reload failed: " + error.getMessage());
                return;
            }
            String measured = soFar + "reload_ms\t" + fmt(ms(System.nanoTime() - reloadStart)) + "\n";
            try {
                // Before the limits: the numbers matter most when one of them is too high.
                Files.writeString(server.getServerDirectory().resolve("perf-server.tsv"), measured);
                outcome.set(tooSlow(measured));
            } catch (IOException e) {
                outcome.set(e.toString());
            }
        }, server);
        helper.onEachTick(() -> {
            String failure = outcome.get();
            if (failure == null) {
                return;
            }
            if (failure.isEmpty()) {
                helper.succeed();
            } else {
                helper.fail(failure);
            }
        });
    }

    /** Hits and spawn attempts on a locked entity, and a chest of 27 locked stacks. */
    private static void measureWorld(GameTestHelper helper, ServerPlayer player, StringBuilder report) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 3, 1, 3);
        DamageSource hit = helper.getLevel().damageSources().playerAttack(player);
        DamageSource fall = helper.getLevel().damageSources().fall();
        helper.assertTrue(cow.isInvulnerableTo(hit) && !cow.isInvulnerableTo(fall), "the cow is locked for the player alone");
        int asked = 20_000;
        report.append("damage_check_ns\t").append(fmt(median(5, () -> repeat(asked, () -> sink = cow.isInvulnerableTo(hit)))
                * 1_000_000.0 / asked)).append("\n");
        report.append("damage_without_player_ns\t").append(fmt(median(5, () -> repeat(asked, () -> sink = cow.isInvulnerableTo(fall)))
                * 1_000_000.0 / asked)).append("\n");
        report.append("spawn_check_ns\t").append(fmt(median(5, () -> repeat(asked,
                () -> sink = EntityHandler.refusesSpawn(player, EntityType.COW))) * 1_000_000.0 / asked)).append("\n");

        LootContext context = new LootContext.Builder(new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST)).create(Optional.empty());
        LockedLootModifier modifier = new LockedLootModifier(new LootItemCondition[0]);
        ItemStack locked = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
        int rolls = 2_000;
        report.append("loot_roll_us\t").append(fmt(median(5, () -> repeat(rolls, () -> {
            ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(Collections.nCopies(27, locked));
            if (!modifier.apply(loot, context).isEmpty()) {
                throw new IllegalStateException("a locked stack stayed in the loot");
            }
        })) * 1_000.0 / rolls)).append("\n");
        cow.discard();
        measureMachines(helper, player, report);
        measureStructures(helper, player, report);
    }

    /** What a block entity pays for its tick, and a machine of another mod for a recipe that it found. */
    private static void measureMachines(GameTestHelper helper, ServerPlayer player, StringBuilder report) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3);
        Block ofAnotherMod = BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(block -> !block.getKey().location().getNamespace().equals("minecraft"))
                .map(Map.Entry::getValue)
                .filter(EntityBlock.class::isInstance)
                .findFirst().orElseThrow();
        helper.setBlock(at, ofAnotherMod);
        BlockEntity machine = level.getBlockEntity(helper.absolutePos(at));
        MachineOwners.setOwner(machine, player);

        int ticks = 1_000_000;
        ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(false);
        GenericGate.refresh();
        report.append("machine_tick_off_ns\t").append(fmt(median(5, () -> repeat(ticks, () -> GenericGate.beforeTick(machine)))
                * 1_000_000.0 / ticks)).append("\n");
        ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(true);
        GenericGate.refresh();
        report.append("machine_tick_ns\t").append(fmt(median(5, () -> repeat(ticks, () -> GenericGate.beforeTick(machine)))
                * 1_000_000.0 / ticks)).append("\n");

        Optional<RecipeHolder<SmeltingRecipe>> free = recipeFor(Items.STONE);
        Optional<RecipeHolder<SmeltingRecipe>> locked = recipeFor(BuiltInRegistries.ITEM.get(PROBE));
        helper.assertTrue(GenericGate.filter(free, level).isPresent(), "a free recipe should pass");
        helper.assertTrue(GenericGate.filter(locked, level).isEmpty(), "a locked recipe should not");
        int lookups = 200_000;
        report.append("machine_lookup_free_ns\t").append(fmt(median(5, () -> repeat(lookups,
                () -> sink = GenericGate.filter(free, level))) * 1_000_000.0 / lookups)).append("\n");
        report.append("machine_lookup_locked_ns\t").append(fmt(median(5, () -> repeat(lookups,
                () -> sink = GenericGate.filter(locked, level))) * 1_000_000.0 / lookups)).append("\n");
        GenericGate.endOfTick();
        helper.setBlock(at, Blocks.AIR);
    }

    private static Optional<RecipeHolder<SmeltingRecipe>> recipeFor(Item result) {
        return Optional.of(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_smelting"),
                new SmeltingRecipe("", CookingBookCategory.MISC, Ingredient.of(Items.DIRT), new ItemStack(result), 0, 200)));
    }

    /** A click on a block inside a locked structure, and next to one in the same chunk. */
    private static void measureStructures(GameTestHelper helper, ServerPlayer player, StringBuilder report) {
        BlockPos from = new BlockPos(4, 1, 0);
        BlockPos to = new BlockPos(7, 3, 7);
        BlockPos inside = helper.absolutePos(new BlockPos(5, 2, 3));
        BlockPos nowhere = inside.above(100);
        E2eStructures.put(helper, "minecraft:desert_pyramid", from, to);
        try {
            helper.assertTrue(StructureLocks.lockedAt(player, inside, Restriction.BREAK) != null
                    && StructureLocks.lockedAt(player, nowhere, Restriction.BREAK) == null, "only the inside is locked");
            int clicks = 100_000;
            report.append("structure_check_ns\t").append(fmt(median(5, () -> repeat(clicks,
                    () -> sink = StructureLocks.lockedAt(player, inside, Restriction.BREAK))) * 1_000_000.0 / clicks)).append("\n");
            report.append("structure_check_outside_ns\t").append(fmt(median(5, () -> repeat(clicks,
                    () -> sink = StructureLocks.lockedAt(player, nowhere, Restriction.BREAK))) * 1_000_000.0 / clicks)).append("\n");
        } finally {
            E2eStructures.clear(helper, from, to);
        }
    }

    private static void repeat(int times, Runnable body) {
        for (int i = 0; i < times; i++) {
            body.run();
        }
    }

    /**
     * Milliseconds, microseconds, nanoseconds or KiB, as the name says. At least ten times what a laptop needs, for
     * the slow and busy machines of CI: these catch work that explodes, not work that doubles. {@code craft_miss_us} and
     * {@code reload_ms} have none, because they are mostly the game's own work.
     */
    private static final Map<String, Double> LIMITS = Map.ofEntries(
            Map.entry("login_ms", 2_000.0),
            Map.entry("index_encode_ms", 500.0),
            Map.entry("pickup_ns", 200_000.0),
            Map.entry("audit_us", 1_000.0),
            Map.entry("add_stage_ms", 100.0),
            Map.entry("remove_stage_ms", 100.0),
            Map.entry("rebuild_ms", 1_000.0),
            Map.entry("recipe_hash_us", 50.0),
            Map.entry("stage_change_ms", 10.0),
            Map.entry("lookup_ns", 10_000.0),
            Map.entry("damage_check_ns", 50_000.0),
            Map.entry("damage_without_player_ns", 10_000.0),
            Map.entry("spawn_check_ns", 20_000.0),
            Map.entry("loot_roll_us", 500.0),
            Map.entry("machine_tick_off_ns", 50.0),
            Map.entry("machine_tick_ns", 100.0),
            Map.entry("machine_lookup_free_ns", 5_000.0),
            Map.entry("machine_lookup_locked_ns", 5_000.0),
            Map.entry("structure_check_ns", 20_000.0),
            Map.entry("structure_check_outside_ns", 20_000.0),
            Map.entry("party_add_ms", 100.0),
            Map.entry("party_remove_ms", 100.0),
            Map.entry("party_change_ms", 20.0),
            // These do not depend on the machine: a stage change never sends the lock list.
            Map.entry("party_change_index_payloads", 0.0),
            Map.entry("party_change_kib", 2.0),
            Map.entry("migrate40_index_payloads", 0.0));

    /** Empty when every number is under its limit. */
    private static String tooSlow(String measured) {
        List<String> slow = new ArrayList<>();
        Set<String> missing = new HashSet<>(LIMITS.keySet());
        for (String line : measured.lines().toList()) {
            String name = line.substring(0, line.indexOf('\t'));
            double value = Double.parseDouble(line.substring(name.length() + 1));
            missing.remove(name);
            if (LIMITS.containsKey(name) && value > LIMITS.get(name)) {
                slow.add(name + " " + value + " > " + LIMITS.get(name));
            }
        }
        missing.forEach(name -> slow.add(name + " was not measured"));
        return slow.isEmpty() ? "" : "over the limit: " + String.join(", ", slow);
    }

    private static final int PERF_STAGES = 40;
    private static volatile Object sink;

    private static ResourceLocation perfStage(int s) {
        return ResourceLocation.fromNamespaceAndPath("chapters", "e2e_perf_" + s);
    }

    /** {all Chapters payloads, index payloads, encoded bytes} drained from the given players. */
    private static long[] sentTotals(E2ePlayers.Joined... players) {
        long[] totals = new long[3];
        for (E2ePlayers.Joined joined : players) {
            for (var payload : joined.drainPayloads()) {
                if (!payload.type().id().getNamespace().equals("chapters")) {
                    continue;
                }
                totals[0]++;
                RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
                if (payload instanceof ClientboundStageIndicesPayload indices) {
                    totals[1]++;
                    ClientboundStageIndicesPayload.STREAM_CODEC.encode(buf, indices);
                } else if (payload instanceof com.gabinx.chapters.network.ClientboundStagesPayload stages) {
                    com.gabinx.chapters.network.ClientboundStagesPayload.STREAM_CODEC.encode(buf, stages);
                } else if (payload instanceof com.gabinx.chapters.network.ClientboundStageDeltaPayload delta) {
                    com.gabinx.chapters.network.ClientboundStageDeltaPayload.STREAM_CODEC.encode(buf, delta);
                }
                totals[2] += buf.readableBytes();
                buf.release();
            }
        }
        return totals;
    }

    private static ClientboundStageIndicesPayload indices() {
        StageManager mgr = StageManager.get();
        return new ClientboundStageIndicesPayload(mgr.book().index());
    }

    private static byte[] encode(ClientboundStageIndicesPayload payload) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        ClientboundStageIndicesPayload.STREAM_CODEC.encode(buf, payload);
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        buf.release();
        return bytes;
    }

    private static long time(Runnable body) {
        long start = System.nanoTime();
        body.run();
        return System.nanoTime() - start;
    }

    private static double median(int runs, Runnable body) {
        long[] samples = new long[runs];
        for (int i = 0; i < runs; i++) {
            samples[i] = time(body);
        }
        Arrays.sort(samples);
        return samples[runs / 2] / 1_000_000.0;
    }

    private static double ms(long nanos) {
        return nanos / 1_000_000.0;
    }

    private static double nsPer(long nanos, int ops) {
        return (double) nanos / ops;
    }

    private static double usPer(long nanos, int ops) {
        return nanos / 1_000.0 / ops;
    }

    private static String fmt(double value) {
        return String.format(java.util.Locale.ROOT, "%.3f", value);
    }
}
