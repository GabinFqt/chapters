package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eStructures;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Structures of {@code e2e_structures}, in the half of the plot that starts at {@link #FROM}. One after the other: what
 * stands in a chunk is remembered for a second, and in the game it does not change.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class StructureGameTests {
    private static final BlockPos FROM = new BlockPos(4, 1, 0);
    private static final BlockPos TO = new BlockPos(7, 3, 7);
    private static final BlockPos INSIDE = new BlockPos(5, 1, 3);
    private static final BlockPos OUTSIDE = new BlockPos(1, 1, 3);

    @GameTest(template = "empty", batch = "chapters_structures_1", timeoutTicks = 60)
    public static void lockedStructure_isLeftAsItIs(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        inside(helper, "minecraft:desert_pyramid", () -> {
            assertProtected(helper, player, INSIDE, true);
            assertProtected(helper, player, OUTSIDE, false);
            assertProtected(helper, E2ePlayers.join(helper, true).player(), INSIDE, false);
            E2eSupport.grant(player, E2eStages.STRUCTURES);
            assertProtected(helper, player, INSIDE, false);
            helper.succeed();
        });
    }

    /** The tag lists every village, and the exclusion leaves this one out. */
    @GameTest(template = "empty", batch = "chapters_structures_2", timeoutTicks = 60)
    public static void structureLock_takesTagsAndExclusions(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        inside(helper, "minecraft:village_snowy", () -> {
            assertProtected(helper, player, INSIDE, false);
            inside(helper, "minecraft:village_plains", () -> {
                assertProtected(helper, player, INSIDE, true);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty", batch = "chapters_structures_3", timeoutTicks = 60)
    public static void lockedStructure_canEmptyItsChests(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        inside(helper, "minecraft:igloo", () -> {
            helper.assertTrue(lootFrom(helper, player, INSIDE) == 0, "a chest inside should be empty");
            helper.assertTrue(lootFrom(helper, player, OUTSIDE) > 0, "a chest outside should not");
            E2eSupport.grant(player, E2eStages.STRUCTURES);
            helper.assertTrue(lootFrom(helper, player, INSIDE) > 0, "the stage should fill the next chest");
            helper.succeed();
        });
    }

    /** Batch of its own like the others: what stands in this chunk is remembered for a second. */
    @GameTest(template = "empty", batch = "chapters_structures_4", timeoutTicks = 60)
    public static void lockedStructure_canKeepPlayersOut(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ServerPlayer builder = E2ePlayers.join(helper, true).player();
        Vec3 within = helper.absoluteVec(Vec3.atBottomCenterOf(INSIDE));
        Vec3 before = helper.absoluteVec(Vec3.atBottomCenterOf(OUTSIDE));
        inside(helper, "minecraft:pillager_outpost", () -> {
            // A test that stood here before can have left a block, and nobody is put back into one.
            helper.setBlock(OUTSIDE, Blocks.AIR);
            helper.assertTrue(walk(player, before).equals(before), "outside is free");
            Vec3 after = walk(player, within);
            helper.assertTrue(after.equals(before), "a player inside goes back to where they stood, " + before + ", was " + after);
            helper.assertTrue(walk(builder, within).equals(within), "nothing stops a player in creative");
            ServerPlayer late = E2ePlayers.join(helper, false).player();
            helper.assertFalse(walk(late, within).equals(within), "who was never seen outside goes to the spawn");
            E2eSupport.grant(player, E2eStages.OUTPOST);
            helper.assertTrue(walk(player, within).equals(within), "the stage lets them in");
            E2eSupport.revoke(player, E2eStages.OUTPOST);
            helper.assertFalse(walk(player, within).equals(within), "and only as long as they have it");
            helper.succeed();
        });
    }


    /** Stands there on the tick of the check. */
    private static Vec3 walk(ServerPlayer player, Vec3 to) {
        player.teleportTo(to.x, to.y, to.z);
        player.setOnGround(true);
        player.tickCount = 10;
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        return player.position();
    }

    private static void inside(GameTestHelper helper, String structure, Runnable test) {
        helper.runAfterDelay(25, () -> {
            E2eStructures.put(helper, structure, FROM, TO);
            try {
                test.run();
            } finally {
                E2eStructures.clear(helper, FROM, TO);
            }
        });
    }

    private static int lootFrom(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        helper.setBlock(at, Blocks.CHEST);
        //? if <26 {
        ChestBlockEntity chest = helper.getBlockEntity(at);
        //?} else {
        /*ChestBlockEntity chest = helper.getBlockEntity(at, ChestBlockEntity.class);
        *///?}
        chest.setLootTable(BuiltInLootTables.IGLOO_CHEST, 7);
        helper.assertTrue(use(helper, player, at, ItemStack.EMPTY) && player.containerMenu != player.inventoryMenu,
                "the chest should open");
        player.closeContainer();
        int items = 0;
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            items += chest.getItem(slot).getCount();
        }
        chest.clearContent();
        helper.setBlock(at, Blocks.AIR);
        return items;
    }

    private static void assertProtected(GameTestHelper helper, ServerPlayer player, BlockPos at, boolean isProtected) {
        String where = " at " + at + " should be " + (isProtected ? "refused" : "allowed");
        BlockPos pos = helper.absolutePos(at);

        helper.setBlock(at, Blocks.DIRT);
        helper.assertTrue(player.gameMode.destroyBlock(pos) != isProtected, "breaking" + where);
        helper.assertTrue(helper.getBlockState(at).is(isProtected ? Blocks.DIRT : Blocks.AIR), "and the block" + where);

        helper.setBlock(at, Blocks.STONE);
        ItemStack torch = new ItemStack(Items.TORCH);
        use(helper, player, at, torch);
        helper.assertTrue(helper.getBlockState(at.above()).is(isProtected ? Blocks.AIR : Blocks.TORCH), "placing" + where);
        helper.assertTrue(!isProtected || torch.getCount() == 1, "a refused block stays in the hand");
        helper.setBlock(at.above(), Blocks.AIR);

        helper.setBlock(at, Blocks.LEVER);
        use(helper, player, at, ItemStack.EMPTY);
        helper.assertTrue(helper.getBlockState(at).getValue(LeverBlock.POWERED) != isProtected, "a lever" + where);

        for (Block container : new Block[] {Blocks.BARREL, Blocks.CRAFTING_TABLE}) {
            helper.setBlock(at, container);
            use(helper, player, at, ItemStack.EMPTY);
            helper.assertTrue(player.containerMenu == player.inventoryMenu == isProtected, container + where);
            player.closeContainer();
        }
        helper.setBlock(at, Blocks.AIR);

        MinecartChest cart = helper.spawn(EntityType.CHEST_MINECART, at);
        //? if <26 {
        player.interactOn(cart, InteractionHand.MAIN_HAND);
        //?} else {
        /*player.interactOn(cart, InteractionHand.MAIN_HAND, cart.position());
        *///?}
        helper.assertTrue(player.containerMenu == player.inventoryMenu == isProtected, "a chest in a minecart" + where);
        player.closeContainer();
        cart.discard();

        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, at);
        float before = pig.getHealth();
        player.attack(pig);
        helper.assertTrue(pig.getHealth() < before, "a mob is not part of the structure");
        pig.discard();
    }

    /** @return whether something answered */
    private static boolean use(GameTestHelper helper, ServerPlayer player, BlockPos at, ItemStack held) {
        BlockPos pos = helper.absolutePos(at);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        return player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND, hit).consumesAction();
    }
}
