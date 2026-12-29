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
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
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

import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Server timings for the perf pack, with limits. In a CI job of its own, not in the {@code chapters} namespace.
 * Uses only APIs that exist before and after the lock-check speedup.
 */
public class PerfGameTests {
    private static final Identifier BULK = Identifier.fromNamespaceAndPath("chapters", "e2e_perf_bulk");
    private static final Identifier PROBE = Identifier.fromNamespaceAndPath("chapters_e2e", "perf_0");

    public static void measure(GameTestHelper helper) {
        ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(false);
        helper.assertTrue(StageManager.get().get(BULK).isPresent(), "perf pack stage was not loaded");
        helper.assertTrue(BuiltInRegistries.ITEM.containsKey(PROBE), "perf items were not registered");
        E2ePlayers.Joined solo = E2ePlayers.join(helper);
        PerfRows report = new PerfRows(LIMITS);
        report.add("login_ms", median(9, () -> E2ePlayers.join(helper)));

        ClientboundStageIndicesPayload payload = indices();
        byte[] encoded = encode(payload);
        report.add("index_bytes", encoded.length);
        report.add("index_encode_ms", median(5, () -> encode(indices())));

        ItemStack locked = new ItemStack(BuiltInRegistries.ITEM.getValue(PROBE));
        ItemEntity entity = new ItemEntity(helper.getLevel(), 0, 0, 0, locked);
        int pickupOps = 2_000;
        report.add("pickup_ns", nsPer(time(() -> {
            for (int i = 0; i < pickupOps; i++) {
                PickupHandler.onPickup(new ItemEntityPickupEvent.Pre(solo.player(), entity));
            }
        }), pickupOps));

        for (int slot = 0; slot < solo.player().getInventory().getContainerSize(); slot++) {
            solo.player().getInventory().setItem(slot, new ItemStack(Items.STONE));
        }
        int audits = 200;
        report.add("audit_us", usPer(time(() -> {
            for (int i = 0; i < audits; i++) {
                InventoryAuditor.auditNow(solo.player());
            }
        }), audits));
        solo.player().getInventory().clearContent();

        report.add("craft_miss_us", usPer(time(() -> {
            for (int i = 0; i < 20; i++) {
                E2eSupport.craft(solo.player(), E2eSupport.grid(new ItemStack(Items.STICK), new ItemStack(Items.STONE)));
            }
        }), 20));

        addAndRemove(solo.player(), report, "add_stage_ms", "remove_stage_ms");

        // Rebuild of every lock index from the loaded definitions (part of /reload and of every KubeJS flush).
        var definitions = new java.util.LinkedHashMap<>(StageManager.get().book().allDefinitions());
        report.add("rebuild_ms", median(7, () -> StageManager.get().book().replaceDatapack(definitions)));

        // What a client does at a login for each recipe whose outputs it must not work out again.
        var recipes = helper.getLevel().recipeAccess().getRecipes();
        // The first passes cost 5 to 30 us, until Java has compiled the code: 5 passes would mostly measure that.
        report.add("recipe_hash_us", median(25, () -> {
            RecipeHash hash = new RecipeHash(helper.getLevel().registryAccess());
            recipes.forEach(recipe -> sink = hash.of(recipe.value()));
        }) * 1_000.0 / recipes.size());

        measureWorld(helper, solo.player(), report);

        int lookups = 200_000;
        java.util.Set<Identifier> owned = new java.util.LinkedHashSet<>();
        for (int s = 0; s < PERF_STAGES; s += 2) {
            owned.add(perfStage(s));
        }

        int soloChanges = 2 * PERF_STAGES;
        report.add("stage_change_ms", ms(time(() -> {
            for (int s = 0; s < PERF_STAGES; s++) {
                ChaptersAPI.addStage(solo.player(), perfStage(s));
            }
            for (int s = 0; s < PERF_STAGES; s++) {
                ChaptersAPI.removeStage(solo.player(), perfStage(s));
            }
        })) / soloChanges);
        Identifier[] ids = new Identifier[64];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = Identifier.fromNamespaceAndPath("chapters_e2e", "perf_" + (i * 31 % 2000));
        }
        report.add("lookup_ns", median(5, () -> {
            int hits = 0;
            for (int i = 0; i < lookups; i++) {
                if (StageManager.get().book().isRestricted(ContentKind.ITEM, ids[i & 63], owned, Restriction.PICKUP)) {
                    hits++;
                }
            }
            sink = hits;
        }) * 1_000_000.0 / lookups);

        if (FTBTeamsAPI.api().isManagerLoaded()) {
            ChaptersConfig.SYNC_WITH_FTB_TEAMS.set(true);
            try {
                Team team = FTBTeamsAPI.api().getManager().createPartyTeam(solo.player(), "perf", null, null);
                E2ePlayers.Joined other = E2ePlayers.join(helper);
                team.getClass().getMethod("join", ServerPlayer.class).invoke(team, other.player());
                addAndRemove(solo.player(), report, "party_add_ms", "party_remove_ms");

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
                report.add("party_change_ms", ms(partyNanos) / changes);
                report.add("party_change_payloads", (double) sent[0] / changes);
                report.add("party_change_index_payloads", (double) sent[1] / changes);
                report.add("party_change_kib", sent[2] / 1024.0 / changes);

                // First login after FTB Teams is added: 40 stages in the player file move onto the personal team.
                E2ePlayers.Joined legacy = E2ePlayers.join(helper);
                Team personal = FTBTeamsAPI.api().getManager().getTeamForPlayer(legacy.player()).orElseThrow();
                java.util.List<Identifier> legacyStages = new java.util.ArrayList<>();
                for (int s = 0; s < PERF_STAGES; s++) {
                    legacyStages.add(perfStage(s));
                }
                legacy.player().setData(
                        com.gabinx.chapters.ChaptersRegistries.PLAYER_STAGES.get(),
                        new com.gabinx.chapters.stage.PlayerStages(legacyStages));
                legacy.drainPayloads();
                long migrateNanos = time(() -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent.TeamPlayerLoggedIn(
                        new dev.ftb.mods.ftbteams.api.event.TeamPlayerLoggedInEvent.Data(personal, legacy.player()))));
                long[] migrateSent = sentTotals(legacy);
                helper.assertTrue(
                        ChaptersAPI.getStages(legacy.player()).size() == PERF_STAGES, "migration should move every stage");
                report.add("migrate40_ms", ms(migrateNanos));
                report.add("migrate40_index_payloads", migrateSent[1]);
                report.add("migrate40_kib", migrateSent[2] / 1024.0);
            } catch (ReflectiveOperationException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                throw new IllegalStateException("perf party setup failed", e);
            }
        }

        var server = solo.player().level().getServer();
        long reloadStart = System.nanoTime();
        // Read on a tick of the test: a failure thrown inside the reload's callback would be lost until the timeout.
        AtomicReference<String> outcome = new AtomicReference<>();
        server.reloadResources(server.getPackRepository().getSelectedIds()).whenCompleteAsync((ignored, error) -> {
            if (error != null) {
                outcome.set("reload failed: " + error.getMessage());
                return;
            }
            report.add("reload_ms", ms(System.nanoTime() - reloadStart));
            report.write(server, "perf-server.tsv");
            outcome.set(report.tooSlow());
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
    private static void measureWorld(GameTestHelper helper, ServerPlayer player, PerfRows report) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 3, 1, 3);
        DamageSource hit = helper.getLevel().damageSources().playerAttack(player);
        DamageSource fall = helper.getLevel().damageSources().fall();
        helper.assertTrue(cow.isInvulnerableTo(helper.getLevel(), hit) && !cow.isInvulnerableTo(helper.getLevel(), fall), "the cow is locked for the player alone");
        int asked = 20_000;
        report.add("damage_check_ns", median(5, () -> repeat(asked, () -> sink = cow.isInvulnerableTo(helper.getLevel(), hit)))
                * 1_000_000.0 / asked);
        report.add("damage_without_player_ns", median(5, () -> repeat(asked, () -> sink = cow.isInvulnerableTo(helper.getLevel(), fall)))
                * 1_000_000.0 / asked);
        report.add("spawn_check_ns", median(5, () -> repeat(asked,
                () -> sink = EntityHandler.refusesSpawn(player, EntityType.COW))) * 1_000_000.0 / asked);

        LootContext context = new LootContext.Builder(new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST)).create(Optional.empty());
        LockedLootModifier modifier = new LockedLootModifier(new LootItemCondition[0], 0);
        ItemStack locked = new ItemStack(BuiltInRegistries.ITEM.getValue(PROBE));
        int rolls = 2_000;
        report.add("loot_roll_us", median(5, () -> repeat(rolls, () -> {
            ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(Collections.nCopies(27, locked));
            if (!modifier.apply(loot, context).isEmpty()) {
                throw new IllegalStateException("a locked stack stayed in the loot");
            }
        })) * 1_000.0 / rolls);
        cow.discard();
        measureMachines(helper, player, report);
        measureStructures(helper, player, report);
    }

    /** What a block entity pays for its tick, and a machine of another mod for a recipe that it found. */
    private static void measureMachines(GameTestHelper helper, ServerPlayer player, PerfRows report) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3);
        Block ofAnotherMod = BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(block -> !block.getKey().identifier().getNamespace().equals("minecraft"))
                .map(Map.Entry::getValue)
                .filter(EntityBlock.class::isInstance)
                .findFirst().orElseThrow();
        helper.setBlock(at, ofAnotherMod);
        BlockEntity machine = level.getBlockEntity(helper.absolutePos(at));
        MachineOwners.setOwner(machine, player);

        int ticks = 1_000_000;
        ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(false);
        GenericGate.refresh();
        report.add("machine_tick_off_ns", median(5, () -> repeat(ticks, () -> GenericGate.beforeTick(machine)))
                * 1_000_000.0 / ticks);
        ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(true);
        GenericGate.refresh();
        report.add("machine_tick_ns", median(5, () -> repeat(ticks, () -> GenericGate.beforeTick(machine)))
                * 1_000_000.0 / ticks);

        SingleRecipeInput dirt = new SingleRecipeInput(new ItemStack(Items.DIRT));
        Optional<RecipeHolder<SmeltingRecipe>> free = recipeFor(Items.STONE);
        Optional<RecipeHolder<SmeltingRecipe>> locked = recipeFor(BuiltInRegistries.ITEM.getValue(PROBE));
        helper.assertTrue(GenericGate.filter(free, dirt, level).isPresent(), "a free recipe should pass");
        helper.assertTrue(GenericGate.filter(locked, dirt, level).isEmpty(), "a locked recipe should not");
        int lookups = 200_000;
        report.add("machine_lookup_free_ns", median(5, () -> repeat(lookups,
                () -> sink = GenericGate.filter(free, dirt, level))) * 1_000_000.0 / lookups);
        report.add("machine_lookup_locked_ns", median(5, () -> repeat(lookups,
                () -> sink = GenericGate.filter(locked, dirt, level))) * 1_000_000.0 / lookups);
        GenericGate.endOfTick();
        helper.setBlock(at, Blocks.AIR);
    }

    private static Optional<RecipeHolder<SmeltingRecipe>> recipeFor(Item result) {
        return Optional.of(new RecipeHolder<>(
                ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("chapters_e2e", "perf_smelting")),
                new SmeltingRecipe(new Recipe.CommonInfo(true),
                        new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, ""),
                        Ingredient.of(Items.DIRT), new ItemStackTemplate(result), 0, 200)));
    }

    /** A click on a block inside a locked structure, and next to one in the same chunk. */
    private static void measureStructures(GameTestHelper helper, ServerPlayer player, PerfRows report) {
        BlockPos from = new BlockPos(4, 1, 0);
        BlockPos to = new BlockPos(7, 3, 7);
        BlockPos inside = helper.absolutePos(new BlockPos(5, 2, 3));
        BlockPos nowhere = inside.above(100);
        E2eStructures.put(helper, "minecraft:desert_pyramid", from, to);
        try {
            helper.assertTrue(StructureLocks.lockedAt(player, inside, Restriction.BREAK) != null
                    && StructureLocks.lockedAt(player, nowhere, Restriction.BREAK) == null, "only the inside is locked");
            int clicks = 100_000;
            report.add("structure_check_ns", median(5, () -> repeat(clicks,
                    () -> sink = StructureLocks.lockedAt(player, inside, Restriction.BREAK))) * 1_000_000.0 / clicks);
            report.add("structure_check_outside_ns", median(5, () -> repeat(clicks,
                    () -> sink = StructureLocks.lockedAt(player, nowhere, Restriction.BREAK))) * 1_000_000.0 / clicks);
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
     * Times: 2.5 times the slowest of three runs, see {@link PerfRows}. {@code craft_miss_us} and {@code reload_ms}
     * have none, because they are mostly the game's own work.
     */
    private static final Map<String, Double> LIMITS = Map.ofEntries(
            Map.entry("login_ms", 38.0),
            Map.entry("index_encode_ms", 39.0),
            Map.entry("pickup_ns", 6_000.0),
            Map.entry("audit_us", 50.0),
            Map.entry("add_stage_ms", 0.03),
            Map.entry("remove_stage_ms", 0.08),
            Map.entry("rebuild_ms", 31.0),
            Map.entry("recipe_hash_us", 3.8),
            Map.entry("stage_change_ms", 0.08),
            Map.entry("lookup_ns", 420.0),
            Map.entry("damage_check_ns", 1_700.0),
            Map.entry("damage_without_player_ns", 800.0),
            Map.entry("spawn_check_ns", 240.0),
            Map.entry("loot_roll_us", 25.0),
            Map.entry("party_add_ms", 0.22),
            Map.entry("party_remove_ms", 0.18),
            Map.entry("party_change_ms", 1.2),
            Map.entry("machine_tick_off_ns", 10.0),
            Map.entry("machine_tick_ns", 13.0),
            Map.entry("machine_lookup_free_ns", 210.0),
            Map.entry("machine_lookup_locked_ns", 1_000.0),
            Map.entry("structure_check_ns", 180.0),
            Map.entry("structure_check_outside_ns", 180.0),
            // These do not depend on the machine: a stage change never sends the lock list.
            Map.entry("party_change_index_payloads", 0.0),
            Map.entry("party_change_kib", 1.0),
            Map.entry("migrate40_index_payloads", 0.0));

    /** A stage that locks 1 500 items. The median of some times each way. */
    private static void addAndRemove(ServerPlayer player, PerfRows report, String add, String remove) {
        double[] added = new double[9];
        double[] removed = new double[added.length];
        for (int i = 0; i < added.length; i++) {
            added[i] = ms(time(() -> ChaptersAPI.addStage(player, BULK)));
            removed[i] = ms(time(() -> ChaptersAPI.removeStage(player, BULK)));
        }
        Arrays.sort(added);
        Arrays.sort(removed);
        report.add(add, added[added.length / 2]);
        report.add(remove, removed[removed.length / 2]);
    }

    private static final int PERF_STAGES = 40;
    private static volatile Object sink;

    private static Identifier perfStage(int s) {
        return Identifier.fromNamespaceAndPath("chapters", "e2e_perf_" + s);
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
}
