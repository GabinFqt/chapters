package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

//? if >=26 {
/*import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
*///?}

/**
 * {@code preventLoot} and the condition {@code chapters:has_stage}. The table {@code e2e_treasure} always gives a stick,
 * an echo shard that its stage takes out, and a prismarine shard that another stage locks without {@code preventLoot}.
 * It adds an emerald for a player who has the stage.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class LootGameTests {
    private static final BlockPos SPOT = new BlockPos(3, 1, 3);
    private static final ResourceKey<LootTable> TABLE = ResourceKey.create(Registries.LOOT_TABLE, E2eStages.TREASURE);

    private static final Set<Item> LOCKED = Set.of(Items.STICK, Items.PRISMARINE_SHARD);
    private static final Set<Item> UNLOCKED =
            Set.of(Items.STICK, Items.PRISMARINE_SHARD, Items.ECHO_SHARD, Items.EMERALD);
    /** Nothing is taken out, and the condition has nobody to ask about. */
    private static final Set<Item> NOBODY = Set.of(Items.STICK, Items.PRISMARINE_SHARD, Items.ECHO_SHARD);

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void chest_followsWhoOpensIt(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        assertLoot(helper, LOCKED, chest(helper, player), "a player without the stage");
        assertLoot(helper, NOBODY, chest(helper, null), "a hopper");
        assertLoot(helper, NOBODY, chest(helper, FakePlayerFactory.getMinecraft(helper.getLevel())), "a machine");
        assertLoot(helper, NOBODY, chest(helper, E2ePlayers.join(helper, true).player()), "a player in creative");
        E2eSupport.grant(player, E2eStages.TREASURE);
        assertLoot(helper, UNLOCKED, chest(helper, player), "a player with the stage");
        helper.succeed();
    }

    private static Set<Item> chest(GameTestHelper helper, @Nullable ServerPlayer opener) {
        helper.setBlock(SPOT, Blocks.AIR);
        helper.setBlock(SPOT, Blocks.CHEST);
        //? if <26 {
        ChestBlockEntity chest = helper.getBlockEntity(SPOT);
        //?} else {
        /*ChestBlockEntity chest = helper.getBlockEntity(SPOT, ChestBlockEntity.class);
        *///?}
        chest.setLootTable(TABLE, 1);
        chest.unpackLootTable(opener);
        Set<Item> found = new HashSet<>();
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            found.add(chest.getItem(slot).getItem());
        }
        found.remove(Items.AIR);
        chest.clearContent();
        return found;
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void mobDrop_followsWhoKillsIt(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        assertLoot(helper, LOCKED, kill(helper, player), "a player without the stage");
        assertLoot(helper, NOBODY, kill(helper, null), "a fall");
        E2eSupport.grant(player, E2eStages.TREASURE);
        assertLoot(helper, UNLOCKED, kill(helper, player), "a player with the stage");
        helper.succeed();
    }

    private static Set<Item> kill(GameTestHelper helper, @Nullable ServerPlayer killer) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, SPOT);
        //? if <26 {
        CompoundTag data = pig.saveWithoutId(new CompoundTag());
        data.putString("DeathLootTable", TABLE.location().toString());
        pig.load(data);
        //?} else {
        /*TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        pig.saveWithoutId(saved);
        CompoundTag data = saved.buildResult();
        data.putString("DeathLootTable", TABLE.identifier().toString());
        pig.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), data));
        *///?}
        var sources = helper.getLevel().damageSources();
        pig.hurt(killer == null ? sources.fall() : sources.playerAttack(killer), 1_000);
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, pig.getBoundingBox().inflate(2));
        Set<Item> found = drops.stream().map(drop -> drop.getItem().getItem()).collect(Collectors.toSet());
        drops.forEach(Entity::discard);
        pig.discard();
        return found;
    }

    /** The hook is what the game names first. It stands for the player who holds the rod. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void fishing_followsTheOwnerOfTheHook(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        FishingHook hook = new FishingHook(player, helper.getLevel(), 0, 0);
        LootParams caught = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, hook.position())
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD))
                .withParameter(LootContextParams.THIS_ENTITY, hook)
                .create(LootContextParamSets.FISHING);
        LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(TABLE);
        assertLoot(helper, LOCKED, itemsOf(table.getRandomItems(caught)), "a hook of a player without the stage");
        helper.succeed();
    }

    /** What an ore gives is loot. A block that gives itself back is somebody's block. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void brokenBlock_keepsItself(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        assertLoot(helper, Set.of(), mine(helper, Blocks.GOLD_ORE, player), "gold ore");
        assertLoot(helper, Set.of(Items.ANCIENT_DEBRIS), mine(helper, Blocks.ANCIENT_DEBRIS, player), "ancient debris");
        E2eSupport.grant(player, E2eStages.TREASURE);
        assertLoot(helper, Set.of(Items.RAW_GOLD), mine(helper, Blocks.GOLD_ORE, player), "gold ore with the stage");
        helper.succeed();
    }

    private static Set<Item> mine(GameTestHelper helper, Block block, ServerPlayer player) {
        ServerLevel level = helper.getLevel();
        return itemsOf(Block.getDrops(block.defaultBlockState(), level, helper.absolutePos(SPOT), null, player,
                new ItemStack(Items.NETHERITE_PICKAXE)));
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void advancement_asksForAStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(E2eStages.TREASURE);
        helper.assertTrue(advancement != null, "the advancement was not loaded");
        CriteriaTriggers.TICK.trigger(player);
        helper.assertFalse(player.getAdvancements().getOrStartProgress(advancement).isDone(), "done without the stage");
        E2eSupport.grant(player, E2eStages.TREASURE);
        CriteriaTriggers.TICK.trigger(player);
        helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone(), "not done with the stage");
        helper.succeed();
    }

    private static Set<Item> itemsOf(List<ItemStack> stacks) {
        return stacks.stream().map(ItemStack::getItem).collect(Collectors.toSet());
    }

    private static void assertLoot(GameTestHelper helper, Set<Item> expected, Set<Item> found, String who) {
        helper.assertTrue(found.equals(expected), who + " should get " + expected + ", got " + found);
    }
}
