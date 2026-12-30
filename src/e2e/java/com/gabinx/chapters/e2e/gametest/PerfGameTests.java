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
import com.gabinx.chapters.event.UnenforcedRecipes;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.loot.LockedLootModifier;
import com.gabinx.chapters.network.ClientboundStageIndicesPayload;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.OwnerRevision;
import com.gabinx.chapters.stage.RefusedMachines;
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
import net.minecraft.server.MinecraftServer;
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
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

//? if >=26 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeMap;
*///?}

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
        PerfRows report = new PerfRows(LIMITS);
        report.add("login_ms", median(9, () -> E2ePlayers.join(helper)));

        ClientboundStageIndicesPayload payload = indices();
        byte[] encoded = encode(payload);
        report.add("index_bytes", encoded.length);
        report.add("index_encode_ms", median(5, () -> encode(indices())));

        ItemStack locked = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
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
        //? if <26 {
        measureRecipeWalk(solo.player().server, report);
        //?} else {
        /*measureRecipeWalk(solo.player().level().getServer(), report);
        *///?}

        // What a client does at a login for each recipe whose outputs it must not work out again.
        var recipes = helper.getLevel().getRecipeManager().getRecipes();
        // The first passes cost 5 to 30 us, until Java has compiled the code: 5 passes would mostly measure that.
        //? if <26 {
        report.add("recipe_hash_us", median(5, () -> {
            RecipeHash hash = new RecipeHash(helper.getLevel().registryAccess());
            recipes.forEach(recipe -> sink = hash.of(recipe.value()));
        }) * 1_000.0 / recipes.size());
        //?} else {
        /*report.add("recipe_hash_us", median(25, () -> {
            RecipeHash hash = new RecipeHash(helper.getLevel().registryAccess());
            recipes.forEach(recipe -> sink = hash.of(recipe.value()));
        }) * 1_000.0 / recipes.size());
        *///?}

        measureWorld(helper, solo.player(), report);

        int lookups = 200_000;
        java.util.Set<ResourceLocation> owned = new java.util.LinkedHashSet<>();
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
        ResourceLocation[] ids = new ResourceLocation[64];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_" + (i * 31 % 2000));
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
                java.util.List<ResourceLocation> legacyStages = new java.util.ArrayList<>();
                for (int s = 0; s < PERF_STAGES; s++) {
                    legacyStages.add(perfStage(s));
                }
                legacy.player().setData(
                        com.gabinx.chapters.ChaptersRegistries.PLAYER_STAGES.get(),
                        new com.gabinx.chapters.stage.PlayerStages(legacyStages));
                legacy.drainPayloads();
                //? if <26 {
                long migrateNanos = time(() -> dev.ftb.mods.ftbteams.api.event.TeamEvent.PLAYER_LOGGED_IN.invoker().accept(
                        new dev.ftb.mods.ftbteams.api.event.PlayerLoggedInAfterTeamEvent(personal, legacy.player())));
                //?} else {
                /*long migrateNanos = time(() -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new dev.ftb.mods.ftbteams.api.neoforge.FTBTeamsEvent.TeamPlayerLoggedIn(
                        new dev.ftb.mods.ftbteams.api.event.TeamPlayerLoggedInEvent.Data(personal, legacy.player()))));
                *///?}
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

        PerfNewStages.measure(helper, solo.player(), report);

        //? if <26 {
        var server = solo.player().server;
        //?} else {
        /*var server = solo.player().level().getServer();
        *///?}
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
            outcome.set(report.failure());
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

    /**
     * After a rebuild, once: which locked recipes the machines of other mods may still make. The recipes of the pack are
     * of the game's own types, which are skipped, so this takes as many of a type that nobody knows. No limit: what one
     * recipe costs is up to the mod that has it.
     */
    private static void measureRecipeWalk(MinecraftServer server, PerfRows report) {
        RecipeManager manager = server.getRecipeManager();
        //? if <26 {
        List<RecipeHolder<?>> ofThePack = List.copyOf(manager.getRecipes());
        //?} else {
        /*RecipeMap ofThePack = manager.recipeMap();
        *///?}
        RecipeType<SmeltingRecipe> unknown = RecipeType.simple(ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_type"));
        List<RecipeHolder<?>> ofAnotherMod = new ArrayList<>();
        for (int i = 0; i < 5_000; i++) {
            //? if <26 {
            ItemStack result = new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_" + i % 2_000)));
            ofAnotherMod.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_walk_" + i),
                    new SmeltingRecipe("", CookingBookCategory.MISC, Ingredient.of(Items.DIRT), result, 0, 200) {
                        @Override
                        public RecipeType<?> getType() {
                            return unknown;
                        }
                    }));
            //?} else {
            /*Item result = BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_" + i % 2_000));
            ofAnotherMod.add(new RecipeHolder<>(
                    ResourceKey.create(Registries.RECIPE, ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_walk_" + i)),
                    new SmeltingRecipe(new Recipe.CommonInfo(true),
                            new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, ""),
                            Ingredient.of(Items.DIRT), new ItemStackTemplate(result), 0, 200) {
                        @Override
                        public RecipeType<SmeltingRecipe> getType() {
                            return unknown;
                        }
                    }));
            *///?}
        }
        ServerStartedEvent started = new ServerStartedEvent(server);
        try {
            //? if <26 {
            manager.replaceRecipes(ofAnotherMod);
            //?} else {
            /*E2eSupport.setRecipes(manager, RecipeMap.create(ofAnotherMod));
            *///?}
            report.add("recipe_walk_ms", median(9, () -> UnenforcedRecipes.onServerStarted(started)));
        } finally {
            //? if <26 {
            manager.replaceRecipes(ofThePack);
            //?} else {
            /*E2eSupport.setRecipes(manager, ofThePack);
            *///?}
            UnenforcedRecipes.onServerStarted(started);
        }
    }

    /** Hits and spawn attempts on a locked entity, and a chest of 27 locked stacks. */
    private static void measureWorld(GameTestHelper helper, ServerPlayer player, PerfRows report) {
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 3, 1, 3);
        DamageSource hit = helper.getLevel().damageSources().playerAttack(player);
        DamageSource fall = helper.getLevel().damageSources().fall();
        //? if <26 {
        helper.assertTrue(cow.isInvulnerableTo(hit) && !cow.isInvulnerableTo(fall), "the cow is locked for the player alone");
        int asked = 20_000;
        report.add("damage_check_ns", median(5, () -> repeat(asked, () -> sink = cow.isInvulnerableTo(hit)))
                * 1_000_000.0 / asked);
        report.add("damage_without_player_ns", median(5, () -> repeat(asked, () -> sink = cow.isInvulnerableTo(fall)))
                * 1_000_000.0 / asked);
        report.add("spawn_check_ns", median(5, () -> repeat(asked,
                () -> sink = EntityHandler.refusesSpawn(player, EntityType.COW))) * 1_000_000.0 / asked);

        LootContext context = new LootContext.Builder(new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .create(LootContextParamSets.CHEST)).create(Optional.empty());
        LockedLootModifier modifier = new LockedLootModifier(new LootItemCondition[0]);
        ItemStack locked = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
        int rolls = 2_000;
        report.add("loot_roll_us", median(5, () -> repeat(rolls, () -> {
            ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(Collections.nCopies(27, locked));
            if (!modifier.apply(loot, context).isEmpty()) {
                throw new IllegalStateException("a locked stack stayed in the loot");
            }
        })) * 1_000.0 / rolls);
        cow.discard();
        measureFakePlayers(helper, player, report);
        measureMachines(helper, player, report);
        measureRefusedMachines(helper, player, report);
        measureStructures(helper, player, report);
    }

    /**
     * One action of a machine that acts as a player, as a Deployer does on every tick: it uses the item it holds on a
     * block, and an item on the ground touches it. Its owner has the stage of the item, so nothing is refused.
     */
    private static void measureFakePlayers(GameTestHelper helper, ServerPlayer owner, PerfRows report) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, Blocks.CRAFTER);
        MachineOwners.setOwner(level.getBlockEntity(helper.absolutePos(at)), owner);
        ServerPlayer withOwnersId = FakePlayerFactory.get(level, owner.getGameProfile());
        ServerPlayer insideMachine = FakePlayerFactory.getMinecraft(level);
        insideMachine.setPos(helper.absolutePos(at).getCenter());
        ChaptersAPI.addStage(owner, BULK);
        report.add("fake_player_act_ns", actEveryTick(helper, withOwnersId));
        report.add("fake_player_in_machine_act_ns", actEveryTick(helper, insideMachine));
        ChaptersAPI.removeStage(owner, BULK);
        helper.assertTrue(LockResolver.isUseLocked(withOwnersId, new ItemStack(BuiltInRegistries.ITEM.get(PROBE)))
                && LockResolver.isUseLocked(insideMachine, new ItemStack(BuiltInRegistries.ITEM.get(PROBE))),
                "both machines should follow their owner");
        // The same action by the owner, to compare.
        ChaptersAPI.addStage(owner, BULK);
        report.add("real_player_act_ns", actEveryTick(helper, owner));
        ChaptersAPI.removeStage(owner, BULK);
        helper.setBlock(at, Blocks.AIR);
    }

    private static double actEveryTick(GameTestHelper helper, ServerPlayer player) {
        ItemStack held = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
        ItemEntity touched = new ItemEntity(helper.getLevel(), 0, 0, 0, held);
        int ticks = 10_000;
        Runnable acts = () -> repeat(ticks, () -> {
            // All of this runs within one tick of the server: nothing that is remembered for a tick may help the next one.
            OwnerRevision.next();
            ItemEntityPickupEvent.Pre pickup = new ItemEntityPickupEvent.Pre(player, touched);
            PickupHandler.onPickup(pickup);
            if (LockResolver.isUseLocked(player, held)
        //?} else {
        /*helper.assertTrue(cow.isInvulnerableTo(helper.getLevel(), hit) && !cow.isInvulnerableTo(helper.getLevel(), fall), "the cow is locked for the player alone");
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
        ItemStack locked = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
        int rolls = 2_000;
        report.add("loot_roll_us", median(5, () -> repeat(rolls, () -> {
            ObjectArrayList<ItemStack> loot = new ObjectArrayList<>(Collections.nCopies(27, locked));
            if (!modifier.apply(loot, context).isEmpty()) {
                throw new IllegalStateException("a locked stack stayed in the loot");
            }
        })) * 1_000.0 / rolls);
        cow.discard();
        measureFakePlayers(helper, player, report);
        measureMachines(helper, player, report);
        measureRefusedMachines(helper, player, report);
        measureStructures(helper, player, report);
    }

    /^*
     * One action of a machine that acts as a player, as a Deployer does on every tick: it uses the item it holds on a
     * block, and an item on the ground touches it. Its owner has the stage of the item, so nothing is refused.
     ^/
    private static void measureFakePlayers(GameTestHelper helper, ServerPlayer owner, PerfRows report) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3);
        helper.setBlock(at, Blocks.CRAFTER);
        MachineOwners.setOwner(level.getBlockEntity(helper.absolutePos(at)), owner);
        ServerPlayer withOwnersId = FakePlayerFactory.get(level, owner.getGameProfile());
        ServerPlayer insideMachine = FakePlayerFactory.getMinecraft(level);
        insideMachine.setPos(helper.absolutePos(at).getCenter());
        ChaptersAPI.addStage(owner, BULK);
        report.add("fake_player_act_ns", actEveryTick(helper, withOwnersId));
        report.add("fake_player_in_machine_act_ns", actEveryTick(helper, insideMachine));
        ChaptersAPI.removeStage(owner, BULK);
        helper.assertTrue(LockResolver.isUseLocked(withOwnersId, new ItemStack(BuiltInRegistries.ITEM.get(PROBE)))
                && LockResolver.isUseLocked(insideMachine, new ItemStack(BuiltInRegistries.ITEM.get(PROBE))),
                "both machines should follow their owner");
        // The same action by the owner, to compare.
        ChaptersAPI.addStage(owner, BULK);
        report.add("real_player_act_ns", actEveryTick(helper, owner));
        ChaptersAPI.removeStage(owner, BULK);
        helper.setBlock(at, Blocks.AIR);
    }

    private static double actEveryTick(GameTestHelper helper, ServerPlayer player) {
        ItemStack held = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
        ItemEntity touched = new ItemEntity(helper.getLevel(), 0, 0, 0, held);
        int ticks = 10_000;
        Runnable acts = () -> repeat(ticks, () -> {
            // All of this runs within one tick of the server: nothing that is remembered for a tick may help the next one.
            OwnerRevision.next();
            ItemEntityPickupEvent.Pre pickup = new ItemEntityPickupEvent.Pre(player, touched);
            PickupHandler.onPickup(pickup);
            if (LockResolver.isUseLocked(player, held)
        *///?}
                    || LockResolver.isBlockLocked(player, Blocks.STONE, Restriction.INTERACT)
                    || LockResolver.isBlockLocked(player, Blocks.STONE, Restriction.PLACE)
                    || pickup.canPickup().isFalse()) {
                throw new IllegalStateException("the owner has the stage");
            }
        });
        // The best of some medians, after as many to warm up: another program can only make a run slower.
        double best = Double.MAX_VALUE;
        for (int attempt = 0; attempt < 10; attempt++) {
            double millis = median(9, acts);
            best = attempt < 5 ? best : Math.min(best, millis);
        }
        return best * 1_000_000.0 / ticks;
    }

    /** What a block entity pays for its tick, and a machine of another mod for a recipe that it found. */
    private static void measureMachines(GameTestHelper helper, ServerPlayer player, PerfRows report) {
        ServerLevel level = helper.getLevel();
        BlockPos at = new BlockPos(3, 2, 3);
        Block ofAnotherMod = blockOfAnotherMod();
        helper.setBlock(at, ofAnotherMod);
        BlockEntity machine = level.getBlockEntity(helper.absolutePos(at));
        MachineOwners.setOwner(machine, player);

        ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(false);
        GenericGate.refresh();
        report.add("machine_tick_off_ns", nanosOfEmptyTick(machine));
        ChaptersConfig.LOCK_MACHINES_OF_OTHER_MODS.set(true);
        GenericGate.refresh();
        report.add("machine_tick_ns", nanosOfEmptyTick(machine));

        Optional<RecipeHolder<SmeltingRecipe>> free = recipeFor(Items.STONE);
        Optional<RecipeHolder<SmeltingRecipe>> locked = recipeFor(BuiltInRegistries.ITEM.get(PROBE));
        E2eSupport.inTickOf(machine, () -> {
            helper.assertTrue(GenericGate.filter(free, inputOf(free), level).isPresent(), "a free recipe should pass");
            helper.assertTrue(GenericGate.filter(locked, inputOf(locked), level).isEmpty(), "a locked recipe should not");
            int lookups = 200_000;
            SingleRecipeInput freeInput = inputOf(free);
            SingleRecipeInput lockedInput = inputOf(locked);
            report.add("machine_lookup_free_ns", median(5, () -> repeat(lookups,
                    () -> sink = GenericGate.filter(free, freeInput, level))) * 1_000_000.0 / lookups);
            report.add("machine_lookup_locked_ns", median(5, () -> repeat(lookups,
                    () -> sink = GenericGate.filter(locked, lockedInput, level))) * 1_000_000.0 / lookups);
        });
        helper.setBlock(at, Blocks.AIR);
    }

    /** All that is left is what Chapters does around it. */
    private static double nanosOfEmptyTick(BlockEntity machine) {
        int ticks = 1_000_000;
        return median(5, () -> repeatEmptyTick(machine, machine.getType(), ticks)) * 1_000_000.0 / ticks;
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void repeatEmptyTick(BlockEntity machine, BlockEntityType<T> type, int ticks) {
        BlockEntityTicker<T> ticker = GenericGate.watched((level, pos, state, ticking) -> { }, machine.getLevel(), type);
        for (int i = 0; i < ticks; i++) {
            ticker.tick(machine.getLevel(), machine.getBlockPos(), machine.getBlockState(), (T) machine);
        }
    }

    /**
     * One tick of 200 machines whose recipe is locked and that have no other one, with 2 000 recipes of that type: all
     * that Chapters adds to it. In the ticks after the first one nothing of theirs changes, or only what is named. They
     * hold 20 different ingredients.
     */
    private static void measureRefusedMachines(GameTestHelper helper, ServerPlayer owner, PerfRows report) {
        ServerLevel level = helper.getLevel();
        RecipeManager manager = level.getRecipeManager();
        //? if <26 {
        List<RecipeHolder<?>> ofThePack = List.copyOf(manager.getRecipes());
        ItemStack result = new ItemStack(BuiltInRegistries.ITEM.get(PROBE));
        //?} else {
        /*RecipeMap ofThePack = manager.recipeMap();
        ItemStackTemplate result = new ItemStackTemplate(BuiltInRegistries.ITEM.get(PROBE));
        *///?}
        List<RecipeHolder<SmeltingRecipe>> recipes = new ArrayList<>();
        for (int i = 0; i < 2_000; i++) {
            //? if <26 {
            recipes.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_refused_" + i),
                    new SmeltingRecipe("", CookingBookCategory.MISC, Ingredient.of(perfItem(i)), result, 0, 200)));
            //?} else {
            /*recipes.add(new RecipeHolder<>(
                    ResourceKey.create(Registries.RECIPE, ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_refused_" + i)),
                    new SmeltingRecipe(new Recipe.CommonInfo(true),
                            new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, ""),
                            Ingredient.of(perfItem(i)), result, 0, 200)));
            *///?}
        }
        Block ofAnotherMod = blockOfAnotherMod();
        List<BlockEntity> machines = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            BlockEntity machine = ((EntityBlock) ofAnotherMod).newBlockEntity(
                    helper.absolutePos(new BlockPos(3, 2, 3)), ofAnotherMod.defaultBlockState());
            machine.setLevel(level);
            MachineOwners.setOwner(machine, owner);
            machines.add(machine);
        }
        int[] amount = {1};
        Runnable tick = () -> {
            for (int i = 0; i < machines.size(); i++) {
                RecipeHolder<SmeltingRecipe> recipe = recipes.get(i % 20);
                SingleRecipeInput input = new SingleRecipeInput(new ItemStack(perfItem(i % 20), amount[0]));
                E2eSupport.inTickOf(machines.get(i), () -> {
                    if (GenericGate.filter(Optional.of(recipe), input, level).isPresent()) {
                        throw new IllegalStateException("the recipe is locked and there is no other one");
                    }
                });
            }
        };
        try {
            //? if <26 {
            manager.replaceRecipes(new ArrayList<>(recipes));
            //?} else {
            /*E2eSupport.setRecipes(manager, RecipeMap.create(List.copyOf(recipes)));
            *///?}
            GenericGate.refresh();
            report.add("refused_first_tick_ms", ms(time(tick)));
            // To warm up, and what a login costs by itself is not measured.
            for (int i = 0; i < 20; i++) {
                OwnerRevision.next();
                tick.run();
            }
            report.add("refused_tick_ms", median(9, tick));
            report.add("refused_after_login_ms", medianAfter(9, () -> E2ePlayers.join(helper), tick));
            report.add("refused_after_seconds_ms", medianAfter(9, () -> passTime(level, 101), tick));
            report.add("refused_after_hopper_ms", medianAfter(9, () -> amount[0]++, tick));
            report.add("refused_after_own_stage_ms", medianAfter(9, () -> {
                ChaptersAPI.addStage(owner, perfStage(0));
                ChaptersAPI.removeStage(owner, perfStage(0));
            }, tick));
            // What the server does once after a change: nothing for the machines when the stages of their owner are the same.
            report.add("refused_wake_nobody_ms", median(9, RefusedMachines::wake));
            report.add("refused_wake_ms", medianAfter(9, () -> {
                ChaptersAPI.removeStage(owner, perfStage(0));
                tick.run();
                ChaptersAPI.addStage(owner, perfStage(0));
            }, RefusedMachines::wake));
            ChaptersAPI.removeStage(owner, perfStage(0));
        } finally {
            //? if <26 {
            manager.replaceRecipes(ofThePack);
            //?} else {
            /*E2eSupport.setRecipes(manager, ofThePack);
            *///?}
        }
    }

    private static void passTime(ServerLevel level, int ticks) {
        ((net.minecraft.world.level.storage.ServerLevelData) level.getLevelData()).setGameTime(level.getGameTime() + ticks);
    }

    private static double medianAfter(int runs, Runnable before, Runnable body) {
        long[] samples = new long[runs];
        for (int i = 0; i < runs; i++) {
            before.run();
            samples[i] = time(body);
        }
        Arrays.sort(samples);
        return ms(samples[runs / 2]);
    }

    private static Item perfItem(int i) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_" + i));
    }

    private static Block blockOfAnotherMod() {
        //? if <26 {
        return BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(block -> !block.getKey().location().getNamespace().equals("minecraft"))
                .map(Map.Entry::getValue)
                .filter(EntityBlock.class::isInstance)
                .findFirst().orElseThrow();
        //?} else {
        /*return BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(block -> !block.getKey().identifier().getNamespace().equals("minecraft"))
                .map(Map.Entry::getValue)
                .filter(EntityBlock.class::isInstance)
                .findFirst().orElseThrow();
        *///?}
    }

    private static SingleRecipeInput inputOf(Optional<RecipeHolder<SmeltingRecipe>> recipe) {
        //? if <26 {
        return new SingleRecipeInput(recipe.orElseThrow().value().getIngredients().getFirst().getItems()[0]);
        //?} else {
        /*return new SingleRecipeInput(new ItemStack(recipe.orElseThrow().value().input().items().findFirst().orElseThrow()));
        *///?}
    }

    private static Optional<RecipeHolder<SmeltingRecipe>> recipeFor(Item result) {
        //? if <26 {
        return Optional.of(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_smelting"),
                new SmeltingRecipe("", CookingBookCategory.MISC, Ingredient.of(Items.DIRT), new ItemStack(result), 0, 200)));
        //?} else {
        /*return Optional.of(new RecipeHolder<>(
                ResourceKey.create(Registries.RECIPE, ResourceLocation.fromNamespaceAndPath("chapters_e2e", "perf_smelting")),
                new SmeltingRecipe(new Recipe.CommonInfo(true),
                        new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, ""),
                        Ingredient.of(Items.DIRT), new ItemStackTemplate(result), 0, 200)));
        *///?}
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
            Map.entry("fake_player_act_ns", 1_500.0),
            Map.entry("fake_player_in_machine_act_ns", 1_550.0),
            Map.entry("machine_tick_off_ns", 10.0),
            Map.entry("machine_tick_ns", 13.0),
            Map.entry("machine_lookup_free_ns", 210.0),
            Map.entry("machine_lookup_locked_ns", 1_000.0),
            Map.entry("refused_first_tick_ms", 14.0),
            Map.entry("refused_tick_ms", 0.8),
            Map.entry("refused_after_login_ms", 0.84),
            Map.entry("refused_after_seconds_ms", 0.41),
            Map.entry("refused_after_hopper_ms", 8.0),
            Map.entry("refused_after_own_stage_ms", 0.75),
            Map.entry("refused_wake_nobody_ms", 0.005),
            Map.entry("refused_wake_ms", 0.32),
            Map.entry("structure_check_ns", 180.0),
            Map.entry("structure_check_outside_ns", 180.0),
            Map.entry("earn_other_item_ns", 300.0),
            Map.entry("earn_same_item_ns", 300.0),
            Map.entry("server_stage_per_player_ms", 0.11),
            Map.entry("enchanted_item_check_ns", 480.0),
            Map.entry("plain_item_check_ns", 100.0),
            Map.entry("enchanting_draw_us", 8.3),
            // These do not depend on the machine: a stage change sends the id of the stage, never the lock list.
            Map.entry("party_change_index_payloads", 0.0),
            Map.entry("party_change_kib", 0.1),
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
                if (E2ePlayers.bringsLocks(payload)) {
                    totals[1]++;
                }
                totals[2] += E2ePlayers.bytesOf(payload);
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
