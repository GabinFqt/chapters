package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

//? if <26 {
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
//?} else {
/*import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
*///?}

/** Blocks of {@code e2e_blocks}. Their items are in no stage, so every refusal here comes from the block. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class BlockLockGameTests {
    private static final BlockPos GROUND = new BlockPos(4, 2, 4);
    private static final BlockPos ON_TOP = GROUND.above();

    /** Attempts: on the ground, with the off hand, on a wall, where it is another block. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedBlock_isNotPlaced(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        ServerPlayer player = joined.player();
        helper.setBlock(GROUND, Blocks.STONE);
        packets(joined);

        ItemStack torches = new ItemStack(Items.REDSTONE_TORCH, 3);
        click(helper, player, InteractionHand.MAIN_HAND, torches, GROUND, Direction.UP);
        helper.assertBlockPresent(Blocks.AIR, ON_TOP);
        List<Packet<?>> sent = packets(joined);
        helper.assertTrue(torches.getCount() == 3, "the stack should stay whole");
        // A client that placed it on its own has one torch less until it is told.
        //? if <26 {
        helper.assertTrue(sentSlot(sent, player.getInventory().selected) == 3, "the held stack should be sent again");
        //?} else {
        /*helper.assertTrue(sentSlot(sent, player.getInventory().getSelectedSlot()) == 3, "the held stack should be sent again");
        *///?}
        assertSaid(helper, sent, "You cannot place this block yet: Redstone Torch (needs Block Age)");

        click(helper, player, InteractionHand.OFF_HAND, torches, GROUND, Direction.UP);
        helper.assertBlockPresent(Blocks.AIR, ON_TOP);
        helper.assertTrue(sentSlot(packets(joined), Inventory.SLOT_OFFHAND) == 3, "the off hand should be sent again");
        click(helper, player, InteractionHand.MAIN_HAND, torches, GROUND, Direction.WEST);
        helper.assertBlockPresent(Blocks.AIR, GROUND.west());

        E2eSupport.grant(player, E2eStages.BLOCKS);
        click(helper, player, InteractionHand.MAIN_HAND, torches, GROUND, Direction.UP);
        helper.assertBlockPresent(Blocks.REDSTONE_TORCH, ON_TOP);
        helper.succeed();
    }

    /** Attempts: a block that goes on water without a click on a block, and those that no block item places. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedBlock_isNotPlacedInOtherWays(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        // Lower than elsewhere: the player looks down from under the ceiling of the test.
        //? if <26 {
        BlockPos ground = GROUND.below();
        BlockPos onTop = GROUND;
        //?} else {
        /*BlockPos ground = GROUND.below(2);
        BlockPos onTop = GROUND.below();
        *///?}
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.setBlock(ground, Blocks.ICE);
        Vec3 above = helper.absoluteVec(Vec3.atBottomCenterOf(onTop.above()));
        player.moveTo(above.x, above.y, above.z, 0.0F, 90.0F);
        ItemStack pad = new ItemStack(Items.LILY_PAD);
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        player.gameMode.useItem(player, helper.getLevel(), pad, InteractionHand.MAIN_HAND);
        helper.assertBlockPresent(Blocks.AIR, onTop);

        helper.setBlock(ground, Blocks.STONE);
        ItemStack lighter = new ItemStack(Items.FLINT_AND_STEEL);
        click(helper, player, InteractionHand.MAIN_HAND, lighter, ground, Direction.UP);
        helper.assertBlockPresent(Blocks.AIR, onTop);
        // The server alone refuses this one, after the fact.
        ItemStack charge = new ItemStack(Items.FIRE_CHARGE);
        click(helper, player, InteractionHand.MAIN_HAND, charge, ground, Direction.UP);
        helper.assertBlockPresent(Blocks.AIR, onTop);
        helper.assertTrue(charge.getCount() == 1, "a refused fire should not use up the charge");
        helper.setBlock(ground, Blocks.MANGROVE_LOG);
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        click(helper, player, InteractionHand.MAIN_HAND, axe, ground, Direction.UP);
        helper.assertBlockPresent(Blocks.MANGROVE_LOG, ground);
        helper.assertTrue(lighter.getDamageValue() == 0 && axe.getDamageValue() == 0, "a refused tool should not be worn");

        E2eSupport.grant(player, E2eStages.BLOCKS);
        click(helper, player, InteractionHand.MAIN_HAND, axe, ground, Direction.UP);
        helper.assertBlockPresent(Blocks.STRIPPED_MANGROVE_LOG, ground);
        helper.setBlock(ground, Blocks.STONE);
        click(helper, player, InteractionHand.MAIN_HAND, lighter, ground, Direction.UP);
        helper.assertBlockPresent(Blocks.FIRE, onTop);
        helper.setBlock(onTop, Blocks.AIR);
        helper.setBlock(ground, Blocks.ICE);
        player.setItemInHand(InteractionHand.MAIN_HAND, pad);
        player.gameMode.useItem(player, helper.getLevel(), pad, InteractionHand.MAIN_HAND);
        helper.assertBlockPresent(Blocks.LILY_PAD, onTop);
        helper.succeed();
    }

    /** Attempts: a hit, a tool that breaks blocks on its own, and the block below. Only the last one works. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedBlock_isNotBroken(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined joined = E2ePlayers.join(helper, false);
        ServerPlayer player = joined.player();
        BlockPos torch = helper.absolutePos(ON_TOP);
        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(ON_TOP, Blocks.REDSTONE_TORCH);
        packets(joined);

        // A torch breaks at the first hit.
        hit(helper, player, ON_TOP);
        helper.assertBlockPresent(Blocks.REDSTONE_TORCH, ON_TOP);
        helper.assertFalse(player.gameMode.destroyBlock(torch), "a locked block should not be broken by a tool either");
        helper.assertBlockPresent(Blocks.REDSTONE_TORCH, ON_TOP);
        List<Packet<?>> sent = packets(joined);
        helper.assertTrue(sent.stream().anyMatch(packet -> packet instanceof ClientboundBlockUpdatePacket update
                && update.getPos().equals(torch) && update.getBlockState().is(Blocks.REDSTONE_TORCH)),
                "a client that broke it on its own should get the block back");
        assertSaid(helper, sent, "You cannot break this block yet: Redstone Torch (needs Block Age)");

        // Another torch on the same stone is free.
        helper.setBlock(ON_TOP, Blocks.TORCH);
        hit(helper, player, ON_TOP);
        helper.assertBlockPresent(Blocks.AIR, ON_TOP);
        helper.setBlock(ON_TOP, Blocks.REDSTONE_TORCH);

        // The stone is free. What falls off with it was not broken by the player.
        helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(GROUND)), "the block below is free");
        helper.assertBlockPresent(Blocks.AIR, ON_TOP);

        helper.setBlock(GROUND, Blocks.STONE);
        helper.setBlock(ON_TOP, Blocks.REDSTONE_TORCH);
        E2eSupport.grant(player, E2eStages.BLOCKS);
        hit(helper, player, ON_TOP);
        helper.assertBlockPresent(Blocks.AIR, ON_TOP);
        helper.succeed();
    }

    /** Attempts: an empty hand, sneaking, a hit on a block that answers hits. A free block still goes against it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedBlock_doesNotAnswer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ServerPlayer friend = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(friend, E2eStages.BLOCKS);
        helper.setBlock(GROUND, Blocks.CARTOGRAPHY_TABLE);

        click(helper, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, GROUND, Direction.UP);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "a locked block should not open its screen");
        player.setShiftKeyDown(true);
        click(helper, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, GROUND, Direction.UP);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "sneaking should not open it either");
        player.setShiftKeyDown(false);
        click(helper, friend, InteractionHand.MAIN_HAND, ItemStack.EMPTY, GROUND, Direction.UP);
        helper.assertTrue(friend.containerMenu != friend.inventoryMenu, "a friend with the stage should open it");

        click(helper, player, InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT), GROUND, Direction.UP);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "a block in the hand should not open it");
        helper.assertBlockPresent(Blocks.DIRT, ON_TOP);

        // It may be broken, and leaves when somebody touches it.
        helper.setBlock(ON_TOP, Blocks.DRAGON_EGG);
        hit(helper, player, ON_TOP);
        helper.assertBlockPresent(Blocks.DRAGON_EGG, ON_TOP);
        hit(helper, friend, ON_TOP);
        helper.assertTrue(helper.getBlockState(ON_TOP).isAir(), "with the stage the egg should leave");
        helper.succeed();
    }

    /** Machines are not players: a dispenser places the block and a fake player breaks it. A builder is free too. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedBlock_isFreeForMachinesAndBuilders(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        helper.setBlock(GROUND, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.UP));
        BlockPos dispenser = helper.absolutePos(GROUND);
        ((DispenserBlockEntity) helper.getLevel().getBlockEntity(dispenser)).setItem(0, new ItemStack(Items.CYAN_SHULKER_BOX));
        //? if <26 {
        helper.getBlockState(GROUND).tick(helper.getLevel(), dispenser, helper.getLevel().random);
        //?} else {
        /*helper.getBlockState(GROUND).tick(helper.getLevel(), dispenser, helper.getLevel().getRandom());
        *///?}
        helper.assertBlockPresent(Blocks.CYAN_SHULKER_BOX, ON_TOP);

        ServerPlayer machine = FakePlayerFactory.getMinecraft(helper.getLevel());
        helper.assertTrue(machine.gameMode.destroyBlock(helper.absolutePos(ON_TOP)), "a fake player should break it");
        helper.assertBlockPresent(Blocks.AIR, ON_TOP);

        ServerPlayer builder = E2ePlayers.join(helper, true).player();
        helper.setBlock(GROUND, Blocks.STONE);
        click(helper, builder, InteractionHand.MAIN_HAND, new ItemStack(Items.REDSTONE_TORCH), GROUND, Direction.WEST);
        helper.assertBlockPresent(Blocks.REDSTONE_WALL_TORCH, GROUND.west());
        helper.succeed();
    }

    private static void click(
            GameTestHelper helper, ServerPlayer player, InteractionHand hand, ItemStack stack, BlockPos at, Direction face) {
        player.setItemInHand(hand, stack);
        BlockPos pos = helper.absolutePos(at);
        Vec3 point = Vec3.atCenterOf(pos).relative(face, 0.5);
        player.gameMode.useItemOn(player, helper.getLevel(), stack, hand, new BlockHitResult(point, face, pos, false));
    }

    private static void hit(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        player.gameMode.handleBlockBreakAction(helper.absolutePos(at), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                Direction.UP, helper.getLevel().getMaxBuildHeight(), 0);
    }

    /** What the player was sent since the last call. */
    private static List<Packet<?>> packets(E2ePlayers.Joined joined) {
        joined.channel().runPendingTasks();
        List<Packet<?>> packets = new ArrayList<>();
        Object message;
        while ((message = joined.channel().readOutbound()) != null) {
            if (message instanceof Packet<?> packet) {
                packets.add(packet);
            }
        }
        return packets;
    }

    /** @return the count sent for this slot of the inventory, or -1 */
    private static int sentSlot(List<Packet<?>> packets, int slot) {
        for (Packet<?> packet : packets) {
            //? if <26 {
            if (packet instanceof ClientboundContainerSetSlotPacket set && set.getContainerId() == -2 && set.getSlot() == slot) {
                return set.getItem().getCount();
            //?} else {
            /*if (packet instanceof ClientboundSetPlayerInventoryPacket set && set.slot() == slot) {
                return set.contents().getCount();
            *///?}
            }
        }
        return -1;
    }

    private static void assertSaid(GameTestHelper helper, List<Packet<?>> packets, String expected) {
        List<String> said = new ArrayList<>();
        for (Packet<?> packet : packets) {
            if (packet instanceof ClientboundSystemChatPacket chat && chat.overlay()) {
                said.add(chat.content().getString());
            }
        }
        helper.assertTrue(said.equals(List.of(expected)), "expected " + expected + ", said " + said);
    }
}
