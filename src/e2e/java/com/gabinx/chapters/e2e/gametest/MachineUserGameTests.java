package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** A machine and the players around it: who placed it, who uses it, and the machine that acts as a player. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class MachineUserGameTests {
    private static final BlockPos MACHINE_POS = new BlockPos(4, 2, 4);
    private static final int RESULT = 2;

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void furnace_worksForAPlayerWhoUsesIt(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer builder = E2ePlayers.join(helper).player();
        ServerPlayer advanced = E2ePlayers.join(helper).player();
        ServerPlayer visitor = E2ePlayers.join(helper).player();
        E2eSupport.grant(advanced, E2eStages.STATIONS);
        E2eSupport.grant(visitor, E2eStages.PLANKS);
        BlockPos pos = E2eSupport.placeAs(helper, builder, Items.FURNACE, MACHINE_POS);

        use(helper, visitor, pos);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "nobody who used it has the stage");
        use(helper, advanced, pos);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "it should work for a user who has the stage");
        use(helper, builder, pos);
        E2eSupport.logOut(advanced);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE),
                "a user who brings no stage should not take the place of the last one, not even while that one is away");
        helper.succeed();
    }

    /** A visitor who puts a block against the furnace has not used it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void clickThatDoesNotUseTheMachine_doesNotCount(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer builder = E2ePlayers.join(helper).player();
        ServerPlayer advanced = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(advanced, E2eStages.STATIONS);
        BlockPos pos = E2eSupport.placeAs(helper, builder, Items.FURNACE, MACHINE_POS);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        ItemStack stone = new ItemStack(Items.STONE);
        advanced.setItemInHand(InteractionHand.MAIN_HAND, stone);
        advanced.setShiftKeyDown(true);
        advanced.gameMode.useItemOn(advanced, helper.getLevel(), stone, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(helper.getLevel().getBlockState(pos.above()).is(Blocks.STONE), "the click should place the block");
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "the furnace should still work for its owner alone");

        advanced.setShiftKeyDown(false);
        use(helper, advanced, pos);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "opening its screen should count");
        ChaptersConfig.MACHINES_WORK_FOR_LAST_USER.set(false);
        try {
            helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "the pack can keep machines to who placed them");
        } finally {
            ChaptersConfig.MACHINES_WORK_FOR_LAST_USER.set(true);
        }
        helper.succeed();
    }

    /** Each of the two may make one half of the recipe, and nobody both. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void recipeWithTwoOutputs_needsOnePlayerForBoth(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        ServerPlayer user = E2ePlayers.join(helper).player();
        E2eSupport.grant(owner, E2eStages.SOFT_AMETHYST);
        E2eSupport.grant(user, E2eStages.TEASE_QUARTZ);
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.FURNACE, MACHINE_POS);
        use(helper, user, pos);
        BlockEntity machine = helper.getLevel().getBlockEntity(pos);
        ItemStack amethyst = new ItemStack(Items.AMETHYST_SHARD);
        ItemStack quartz = new ItemStack(Items.QUARTZ);
        helper.assertTrue(MachineGate.mayCraft(machine, null, amethyst), "the owner may make the first");
        helper.assertTrue(MachineGate.mayCraft(machine, null, quartz), "the user may make the second");
        List<ItemStack> both = List.of(amethyst, ItemStack.EMPTY, quartz);
        helper.assertFalse(MachineGate.mayMake(machine, null, both, List.of()), "nobody may make both");

        E2eSupport.grant(user, E2eStages.SOFT_AMETHYST);
        helper.assertTrue(MachineGate.mayMake(machine, null, both, List.of()), "one player with both stages is enough");
        List<FluidStack> water = List.of(new FluidStack(Fluids.WATER, 1000));
        helper.assertFalse(MachineGate.mayMake(machine, null, both, water), "a locked fluid counts too");
        helper.succeed();
    }

    /** For machines without a screen. No block of the game is one, so the click is posted in the order the game does. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void itemPutInByHand_counts(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer builder = E2ePlayers.join(helper).player();
        ServerPlayer advanced = E2ePlayers.join(helper).player();
        E2eSupport.grant(advanced, E2eStages.STATIONS);
        BlockPos pos = E2eSupport.placeAs(helper, builder, Items.FURNACE, MACHINE_POS);
        ItemStack hand = new ItemStack(Items.STONE, 3);
        advanced.setItemInHand(InteractionHand.MAIN_HAND, hand);

        click(helper, advanced, pos, UseItemOnBlockEvent.UsePhase.BLOCK);
        click(helper, advanced, pos, UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK);
        hand.shrink(1);
        click(helper, advanced, pos, UseItemOnBlockEvent.UsePhase.BLOCK);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "what the item itself uses up is not put in");

        // A machine of Create places the block in hand next to it.
        NeoForge.EVENT_BUS.post(new BlockEvent.EntityPlaceEvent(
                BlockSnapshot.create(helper.getLevel().dimension(), helper.getLevel(), pos.above()),
                Blocks.AIR.defaultBlockState(), advanced));
        hand.shrink(1);
        click(helper, advanced, pos, UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "a block that the click places is not put in");

        click(helper, advanced, pos, UseItemOnBlockEvent.UsePhase.BLOCK);
        hand.shrink(1);
        click(helper, advanced, pos, UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "what the block took should count");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void furnaceResult_staysForAPlayerWithTheStage(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        ServerPlayer visitor = E2ePlayers.join(helper).player();
        E2eSupport.grant(owner, E2eStages.STATIONS);
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.FURNACE, MACHINE_POS);
        // One lock is on the item and the other on the recipe.
        for (Item input : new Item[] {Items.CACTUS, Items.CLAY_BALL}) {
            AbstractFurnaceBlockEntity furnace = smelt(helper, pos, input);
            ItemStack made = furnace.getItem(RESULT).copy();
            helper.assertFalse(made.isEmpty(), "the owner's furnace should work for " + input);
            for (ClickType click : new ClickType[] {ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW}) {
                take(visitor, furnace, RESULT, click);
                helper.assertTrue(ItemStack.matches(furnace.getItem(RESULT), made), click + " should leave the result of " + input);
            }
            // A double click gathers equal stacks from every slot of the screen.
            FurnaceMenu menu = menu(visitor, furnace);
            menu.setCarried(made.copy());
            menu.clicked(menu.slots.size() - 1, 0, ClickType.PICKUP_ALL, visitor);
            helper.assertTrue(ItemStack.matches(furnace.getItem(RESULT), made), "a double click should leave the result of " + input);
            menu.setCarried(ItemStack.EMPTY);

            take(owner, furnace, RESULT, ClickType.QUICK_MOVE);
            helper.assertTrue(E2eSupport.count(owner, made.getItem()) == 1, "the owner should take it");
        }
        AbstractFurnaceBlockEntity furnace = smelt(helper, pos, Items.KELP);
        take(visitor, furnace, RESULT, ClickType.QUICK_MOVE);
        helper.assertTrue(E2eSupport.count(visitor, Items.DRIED_KELP) == 1, "a result without a lock is for everybody");
        helper.succeed();
    }

    /** A Deployer places with the id of its owner. Another placer stands where the block of its owner is. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void machinePlacedByAMachine_getsItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        ServerPlayer deployer = FakePlayerFactory.get(helper.getLevel(), owner.getGameProfile());
        BlockPos pos = E2eSupport.placeAs(helper, deployer, Items.FURNACE, MACHINE_POS);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "a furnace placed for a player should have an owner");
        E2eSupport.grant(owner, E2eStages.STATIONS);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "and follow their stages");
        E2eSupport.revoke(owner, E2eStages.STATIONS);

        BlockPos placerPos = E2eSupport.placeAs(helper, owner, Items.CRAFTER, new BlockPos(2, 2, 5));
        ServerPlayer placer = FakePlayerFactory.getMinecraft(helper.getLevel());
        placer.setPos(Vec3.atCenterOf(placerPos));
        helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        E2eSupport.placeAs(helper, placer, Items.FURNACE, MACHINE_POS);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "the owner of the placer should own what it places");

        placer.setPos(Vec3.atCenterOf(placerPos.above(3)));
        helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        E2eSupport.placeAs(helper, placer, Items.FURNACE, MACHINE_POS);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "nobody is known behind this one");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void fakePlayer_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper).player();
        ServerPlayer machine = FakePlayerFactory.get(helper.getLevel(), owner.getGameProfile());
        helper.assertFalse(places(helper, machine, Items.SPONGE), "the machine of a player should not use what they may not");
        E2eSupport.grant(owner, E2eStages.USE);
        helper.assertTrue(places(helper, machine, Items.SPONGE), "the stage of the owner should open it");
        ServerPlayer another = FakePlayerFactory.get(helper.getLevel(), E2ePlayers.join(helper).player().getGameProfile());
        helper.assertFalse(places(helper, another, Items.SPONGE), "the machine of somebody else has another owner");
        helper.assertTrue(places(helper, machine, Items.SPONGE), "and the first one keeps its own");
        helper.succeed();
    }

    private static void click(GameTestHelper helper, ServerPlayer player, BlockPos pos, UseItemOnBlockEvent.UsePhase phase) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        NeoForge.EVENT_BUS.post(new UseItemOnBlockEvent(
                new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit), phase));
    }

    /** A right click on the block, the way the packet does it. */
    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, hit);
        player.closeContainer();
    }

    private static boolean places(GameTestHelper helper, ServerPlayer player, Item block) {
        BlockPos below = helper.absolutePos(new BlockPos(2, 1, 4));
        helper.getLevel().setBlock(below, Blocks.STONE.defaultBlockState(), 3);
        helper.getLevel().setBlock(below.above(), Blocks.AIR.defaultBlockState(), 3);
        ItemStack stack = new ItemStack(block);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(below.above()), Direction.UP, below, false);
        stack.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack, hit));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return !helper.getLevel().getBlockState(below.above()).isAir();
    }

    private static AbstractFurnaceBlockEntity smelt(GameTestHelper helper, BlockPos pos, Item input) {
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(pos);
        furnace.setItem(1, new ItemStack(Items.COAL));
        furnace.setItem(0, new ItemStack(input));
        for (int tick = 0; tick < 210; tick++) {
            AbstractFurnaceBlockEntity.serverTick(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), furnace);
        }
        return furnace;
    }

    private static void take(ServerPlayer player, AbstractFurnaceBlockEntity furnace, int slot, ClickType click) {
        menu(player, furnace).clicked(slot, 0, click, player);
    }

    private static FurnaceMenu menu(ServerPlayer player, AbstractFurnaceBlockEntity furnace) {
        FurnaceMenu menu = (FurnaceMenu) furnace.createMenu(46, player.getInventory(), player);
        player.containerMenu = menu;
        return menu;
    }
}
