package com.gabinx.chapters.e2e.immersive;

import blusunrize.immersiveengineering.api.multiblocks.TemplateMultiblock;
import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import blusunrize.immersiveengineering.common.blocks.multiblocks.IEMultiblocks;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CokeOvenLogic;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.CrusherLogic;
import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.hook.HookCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Two machines of Immersive Engineering, one for each of the two hooks: the Crusher works off a queue that others fill, and
 * the Coke Oven searches the list that all ovens share. Both are formed with a real hammer, which is what makes an owner.
 */
@GameTestHolder("chapters_immersive")
@PrefixGameTestTemplate(false)
public class MultiblockGameTests {
    private static final ResourceLocation MACHINES = ResourceLocation.fromNamespaceAndPath("chapters_immersive", "machines");
    private static final BlockPos FIRST = new BlockPos(1, 1, 0);
    private static final BlockPos SECOND = new BlockPos(1, 1, 4);
    /** More than the crusher and the oven need for one item. */
    private static final int WORK = 100;

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyHookFoundItsPlace(GameTestHelper helper) {
        helper.assertTrue(HookCheck.missingAtStartup().isEmpty(), "missing hooks: " + HookCheck.missingAtStartup());
        helper.succeed();
    }

    /** The item is pushed in from outside, in no tick of the crusher. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void crusher_followsWhoFormedIt(GameTestHelper helper) {
        ServerPlayer without = join(helper);
        ServerPlayer with = join(helper);
        E2eSupport.grant(with, MACHINES);
        Crusher locked = Crusher.form(helper, without, FIRST);
        Crusher open = Crusher.form(helper, with, SECOND);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    helper.assertValueEqual(MachineGate.getOwner(locked.machine), without.getUUID(), "owner of the first");
                    helper.assertValueEqual(MachineGate.getOwner(open.machine), with.getUUID(), "owner of the second");
                    locked.push(Items.COBBLESTONE);
                    open.push(Items.COBBLESTONE);
                })
                .thenIdle(WORK)
                .thenExecute(() -> {
                    helper.assertValueEqual(open.waiting(), 0, "items left in the crusher with the stage");
                    helper.assertValueEqual(locked.waiting(), 1, "items left in the crusher without it");
                    helper.assertValueEqual(locked.progress(), 0, "progress of the locked recipe");
                    E2eSupport.grant(without, MACHINES);
                })
                .thenIdle(WORK)
                .thenExecute(() -> helper.assertValueEqual(locked.waiting(), 0, "items left after the stage"))
                .thenSucceed();
    }

    /** The main item is free. The locked one only comes out now and then, but the recipe has to wait every time. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void crusher_refusesLockedByProduct(GameTestHelper helper) {
        ServerPlayer owner = join(helper);
        Crusher crusher = Crusher.form(helper, owner, FIRST);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> crusher.push(Items.BRICK))
                .thenIdle(WORK)
                .thenExecute(() -> {
                    helper.assertValueEqual(crusher.waiting(), 1, "items that wait for the stage");
                    helper.assertValueEqual(crusher.progress(), 0, "progress of the recipe with a locked by-product");
                    E2eSupport.grant(owner, MACHINES);
                })
                .thenIdle(WORK)
                .thenExecute(() -> helper.assertValueEqual(crusher.waiting(), 0, "items left after the stage"))
                .thenSucceed();
    }

    /** The refused oven asks first and on every tick, and the list they share stays whole for the other one. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void cokeOven_followsWhoFormedIt(GameTestHelper helper) {
        ServerPlayer without = join(helper);
        ServerPlayer with = join(helper);
        E2eSupport.grant(with, MACHINES);
        BlockEntity locked = form(helper, without, IEMultiblocks.COKE_OVEN, FIRST);
        BlockEntity open = form(helper, with, IEMultiblocks.COKE_OVEN, SECOND);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    oven(locked).getInventory().setStackInSlot(0, new ItemStack(Items.BAMBOO));
                    oven(open).getInventory().setStackInSlot(0, new ItemStack(Items.BAMBOO));
                })
                .thenIdle(WORK)
                .thenExecute(() -> {
                    helper.assertTrue(oven(open).getInventory().getStackInSlot(1).is(Items.STICK), "the stage opens the recipe");
                    helper.assertTrue(oven(locked).getInventory().getStackInSlot(1).isEmpty(), "nothing without it");
                    helper.assertTrue(oven(locked).getInventory().getStackInSlot(0).is(Items.BAMBOO), "and the input stays");
                    E2eSupport.grant(without, MACHINES);
                })
                .thenIdle(WORK)
                .thenExecute(() -> helper.assertTrue(
                        oven(locked).getInventory().getStackInSlot(1).is(Items.STICK), "the stage should open it"))
                .thenSucceed();
    }

    /** A click lands on any block of the oven, mostly not on the one that holds the machine. */
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void cokeOven_worksForWhoOpenedIt(GameTestHelper helper) {
        ServerPlayer owner = join(helper);
        ServerPlayer guest = join(helper);
        E2eSupport.grant(guest, MACHINES);
        BlockEntity machine = form(helper, owner, IEMultiblocks.COKE_OVEN, FIRST);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    BlockPos corner = helper.absolutePos(FIRST);
                    helper.assertFalse(corner.equals(machine.getBlockPos()), "the corner should not hold the machine");
                    click(guest, corner, ItemStack.EMPTY);
                    helper.assertTrue(guest.containerMenu != guest.inventoryMenu, "the screen should open");
                    oven(machine).getInventory().setStackInSlot(0, new ItemStack(Items.BAMBOO));
                })
                .thenIdle(WORK)
                .thenExecute(() -> helper.assertTrue(
                        oven(machine).getInventory().getStackInSlot(1).is(Items.STICK), "the oven should work for the guest"))
                .thenSucceed();
    }

    private static ServerPlayer join(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        return E2ePlayers.join(helper, false).player();
    }

    private static CokeOvenLogic.State oven(BlockEntity machine) {
        return (CokeOvenLogic.State) ((IMultiblockBE<?>) machine).getHelper().getState();
    }

    /** Builds the structure block by block, then hits it with the hammer. Returns the block that holds the machine. */
    private static BlockEntity form(GameTestHelper helper, ServerPlayer player, TemplateMultiblock structure, BlockPos at) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(at);
        for (StructureBlockInfo block : structure.getStructure(level)) {
            level.setBlock(origin.offset(block.pos()), block.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        Item hammer = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("immersiveengineering", "hammer"));
        click(player, origin.offset(structure.getTriggerOffset()), new ItemStack(hammer));
        BlockEntity machine = level.getBlockEntity(origin.offset(structure.getMasterFromOriginOffset()));
        helper.assertTrue(machine instanceof IMultiblockBE<?>, "the hammer should form " + structure.getUniqueName());
        return machine;
    }

    /** On the south side, which is the front of a structure as its file has it. */
    private static void click(ServerPlayer player, BlockPos pos, ItemStack hand) {
        player.setItemInHand(InteractionHand.MAIN_HAND, hand);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false);
        player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /** One that always has energy. */
    private record Crusher(GameTestHelper helper, BlockEntity machine, BlockPos funnel) {
        static Crusher form(GameTestHelper helper, ServerPlayer player, BlockPos at) {
            BlockEntity machine = MultiblockGameTests.form(helper, player, IEMultiblocks.CRUSHER, at);
            Crusher crusher = new Crusher(helper, machine, helper.absolutePos(at.offset(2, 2, 1)));
            helper.onEachTick(() -> crusher.state().getEnergy().receiveEnergy(10_000, false));
            return crusher;
        }

        CrusherLogic.State state() {
            return (CrusherLogic.State) ((IMultiblockBE<?>) machine).getHelper().getState();
        }

        void push(Item item) {
            IItemHandler items = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, funnel, Direction.UP);
            helper.assertTrue(items != null, "the crusher should take items from above");
            helper.assertTrue(items.insertItem(0, new ItemStack(item), false).isEmpty(), item + " should go in");
        }

        int waiting() {
            return state().getProcessQueue().size();
        }

        int progress() {
            return state().getProcessQueue().getFirst().processTick;
        }
    }
}
