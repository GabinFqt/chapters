package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.stage.ChemicalInteractionActor;
import net.minecraft.ReportedException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

//? if >=26 {
/*import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.component.DataComponents;
*///?}

/** {@code preventUse}, the cursor stack, and the pickup and drop loop. Stage {@code e2e_use} lets the player hold its items. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class ItemUseGameTests {
    private static final BlockPos TARGET = new BlockPos(3, 1, 3);

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedItem_isNotUsed(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();

        hold(player, Items.HONEY_BOTTLE);
        useInAir(player);
        helper.assertFalse(player.isUsingItem(), "a locked bottle should not start being drunk");

        hold(player, Items.SPONGE);
        helper.setBlock(TARGET, Blocks.STONE);
        useOn(helper, player, TARGET);
        helper.assertBlockPresent(Blocks.AIR, TARGET.above());

        helper.setBlock(TARGET.above(), Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
        useOn(helper, player, TARGET.above());
        helper.assertBlockProperty(TARGET.above(), LeverBlock.POWERED, true);
        helper.setBlock(TARGET.above(), Blocks.AIR);

        E2eSupport.grant(player, E2eStages.USE);
        useOn(helper, player, TARGET);
        helper.assertBlockPresent(Blocks.SPONGE, TARGET.above());
        hold(player, Items.HONEY_BOTTLE);
        useInAir(player);
        helper.assertTrue(player.isUsingItem(), "an unlocked bottle should be drunk");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedItem_doesNotHitOrBreak(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET);
        helper.setBlock(TARGET.above(), Blocks.SLIME_BLOCK);

        hold(player, Items.SPONGE);
        player.attack(pig);
        helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), "a hit with a locked item should do nothing");
        startBreaking(helper, player, TARGET.above());
        helper.assertBlockPresent(Blocks.SLIME_BLOCK, TARGET.above());

        E2eSupport.grant(player, E2eStages.USE);
        player.attack(pig);
        helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "a hit with an unlocked item should land");
        startBreaking(helper, player, TARGET.above());
        helper.assertBlockPresent(Blocks.AIR, TARGET.above());
        //? if >=26 {
        /*helper.succeed();
    }

    /^* A spear stab goes through no attack event, so it has its own check. The spear hits nothing closer than two blocks. ^/
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedSpear_doesNotStab(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Vec3 feet = helper.absoluteVec(new Vec3(0.5, 1.0, 0.5));
        player.teleportTo(feet.x, feet.y, feet.z);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, TARGET);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, pig.getBoundingBox().getCenter());

        hold(player, Items.IRON_SPEAR);
        stab(player);
        helper.assertTrue(pig.getHealth() == pig.getMaxHealth(), "a stab with a locked spear should do nothing");

        E2eSupport.grant(player, E2eStages.USE);
        stab(player);
        helper.assertTrue(pig.getHealth() < pig.getMaxHealth(), "a stab with an unlocked spear should land");
        *///?}
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedArmourAndOffhand_goBackToInventory(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.doTick();
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "a locked helmet should come off");
        helper.assertTrue(player.getOffhandItem().isEmpty(), "a locked shield should leave the offhand");
        helper.assertTrue(
                E2eSupport.count(player, Items.IRON_HELMET) == 1 && E2eSupport.count(player, Items.SHIELD) == 1,
                "both should be back in the inventory, once");

        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        player.doTick();
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.GOLDEN_HELMET),
                "preventUse false should let the helmet be worn");

        E2eSupport.grant(player, E2eStages.USE);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        player.doTick();
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "an unlocked helmet should stay on");
        E2eSupport.revoke(player, E2eStages.USE);
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "losing the stage should take the helmet off");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void useLock_skipsCreativeAndFakePlayers(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        helper.setBlock(TARGET, Blocks.STONE);
        ServerPlayer creative = E2ePlayers.join(helper, true).player();
        ServerPlayer machine = FakePlayerFactory.getMinecraft(helper.getLevel());
        for (ServerPlayer player : List.of(creative, machine)) {
            hold(player, Items.SPONGE);
            useOn(helper, player, TARGET);
            helper.assertBlockPresent(Blocks.SPONGE, TARGET.above());
            helper.setBlock(TARGET.above(), Blocks.AIR);
        }
        machine.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.succeed();
    }

    /** The other locks: a machine owns no stage, so nothing could ever unlock water, pickup or crafting for it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void fakePlayer_skipsFluidPickupAndCraftLocks(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer machine = FakePlayerFactory.getMinecraft(helper.getLevel());
        Vec3 feet = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
        machine.moveTo(feet.x, feet.y, feet.z, 0.0F, 0.0F);
        try {
            BlockPos water = new BlockPos(2, 2, 4);
            helper.setBlock(water, Blocks.WATER);
            FluidActionResult picked = FluidUtil.tryPickUpFluid(
                    new ItemStack(Items.BUCKET), machine, helper.getLevel(), helper.absolutePos(water), Direction.UP);
            helper.assertTrue(picked.isSuccess(), "a machine should move a locked fluid");

            helper.setBlock(water, Blocks.WATER);
            hold(machine, Items.BUCKET);
            //? if <26 {
            helper.assertTrue(
                    Items.BUCKET.use(machine.level(), machine, InteractionHand.MAIN_HAND).getObject().is(Items.WATER_BUCKET),
                    "a machine should fill a bucket with a locked fluid");
            //?} else {
            /*helper.assertTrue(
                    Items.BUCKET.use(machine.level(), machine, InteractionHand.MAIN_HAND).consumesAction(),
                    "a machine should fill a bucket with a locked fluid");
            *///?}
            machine.getInventory().clearContent();

            ItemEntity offered = E2eSupport.offerPickup(helper, machine, Items.PRISMARINE_SHARD);
            helper.assertFalse(offered.isAlive(), "a machine should pick up a locked item");
            helper.assertTrue(
                    E2eSupport.craft(machine, E2eSupport.grid(new ItemStack(Items.BIRCH_LOG))).is(Items.BIRCH_PLANKS),
                    "a machine should craft a locked item");
        } finally {
            machine.getInventory().clearContent();
        }
        helper.succeed();
    }

    /** Mods can cancel the toss event and keep an item out of the world. The lock has already taken the stack by then. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void refusedThrow_doesNotDeleteTheStack(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        AtomicBoolean handBack = new AtomicBoolean(true);
        Consumer<ItemTossEvent> refuse = (ItemTossEvent event) -> {
            event.setCanceled(true);
            player.getInventory().add(event.getEntity().getItem().copy());
        };
        Consumer<EntityJoinLevelEvent> noItems = (EntityJoinLevelEvent event) -> {
            if (event.getEntity() instanceof ItemEntity entity) {
                event.setCanceled(true);
                if (handBack.get()) {
                    player.getInventory().add(entity.getItem().copy());
                }
            }
        };
        NeoForge.EVENT_BUS.addListener(refuse);
        try {
            E2eSupport.give(player, Items.PRISMARINE_SHARD, 5);
            E2eSupport.settle(player);
            helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "the locked stack should leave");
            ItemEntity thrown = droppedNear(helper, player, Items.PRISMARINE_SHARD);
            helper.assertTrue(thrown.getItem().getCount() == 5, "a refused toss should still put the whole stack on the ground");
            thrown.discard();

            E2eSupport.give(player, Items.PRISMARINE_SHARD, 5);
            NeoForge.EVENT_BUS.addListener(noItems);
            try {
                E2eSupport.settle(player);
                helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 5,
                        "a stack handed back by the mod that keeps it out of the world should stay as it is");
                handBack.set(false);
                E2eSupport.settle(player);
                helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0,
                        "a stack that cannot reach the ground should wait for its owner");
            } finally {
                NeoForge.EVENT_BUS.unregister(noItems);
            }
            E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
            helper.assertTrue(
                    E2eSupport.count(player, Items.PRISMARINE_SHARD) == 5
                            && droppedStacks(helper, player, Items.PRISMARINE_SHARD).isEmpty(),
                    "the stage should give it back once, not twice");

            for (int slot = 0; slot < 36; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            player.doTick();
            helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "a locked helmet should come off");
            droppedNear(helper, player, Items.IRON_HELMET);
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.succeed();
    }

    /** A mod may catch what a click throws. The player must not stay the one that later chemical moves are judged by. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void clickThatThrows_releasesTheChemicalActor(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        AtomicReference<Player> during = new AtomicReference<>();
        SimpleContainer chest = new SimpleContainer(27) {
            @Override
            public ItemStack removeItem(int slot, int amount) {
                during.set(ChemicalInteractionActor.get());
                throw new IllegalStateException("e2e: this slot throws");
            }
        };
        chest.setItem(0, new ItemStack(Items.STICK));
        ChestMenu menu = ChestMenu.threeRows(7, player.getInventory(), chest);
        try {
            menu.clicked(0, 0, ClickType.PICKUP, player);
            helper.fail("the click should have thrown");
        } catch (ReportedException expected) {
            helper.assertTrue(during.get() == player, "the player should be the actor during the click");
            helper.assertTrue(ChemicalInteractionActor.get() == null, "the actor should be released after the click");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedStack_doesNotLeaveChestOnCursor(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        SimpleContainer chest = new SimpleContainer(27);
        chest.setItem(0, new ItemStack(Items.PRISMARINE_SHARD, 8));
        ChestMenu menu = ChestMenu.threeRows(7, player.getInventory(), chest);
        player.containerMenu = menu;

        menu.clicked(0, 0, ClickType.PICKUP, player);
        menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        menu.clicked(0, 0, ClickType.SWAP, player);
        helper.assertTrue(menu.getCarried().isEmpty() && E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0,
                "a locked stack should not leave the chest");
        helper.assertTrue(chest.getItem(0).getCount() == 8, "the refused stack should stay whole in the chest");

        menu.setCarried(new ItemStack(Items.PRISMARINE_SHARD, 3));
        menu.clicked(1, 0, ClickType.PICKUP, player);
        helper.assertTrue(chest.getItem(1).isEmpty(), "a locked cursor stack should not enter a slot");
        E2eSupport.settle(player);
        helper.assertTrue(menu.getCarried().isEmpty(), "the audit should empty the cursor");
        helper.assertTrue(droppedNear(helper, player, Items.PRISMARINE_SHARD).getItem().getCount() == 3,
                "the cursor stack should be on the ground, not deleted");

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().getCount() == 8, "an unlocked stack should be picked up");
        helper.succeed();
    }

    /** Oak planks can be picked up but not kept: the stack the lock drops must not come back by itself. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void droppedByLock_isNotPickedUpAgain(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.offerPickup(helper, player, Items.OAK_PLANKS);
        E2eSupport.settle(player);
        ItemEntity dropped = droppedNear(helper, player, Items.OAK_PLANKS);
        dropped.setPickUpDelay(0);
        dropped.playerTouch(player);
        helper.assertTrue(dropped.isAlive() && E2eSupport.count(player, Items.OAK_PLANKS) == 0,
                "the dropped stack should stay on the ground");
        E2eSupport.grant(player, E2eStages.PLANKS);
        dropped.playerTouch(player);
        helper.assertTrue(E2eSupport.count(player, Items.OAK_PLANKS) == 1, "it should be picked up once unlocked");
        helper.succeed();
    }

    //? if >=26 {
    /*private static void stab(ServerPlayer player) {
        player.getMainHandItem().get(DataComponents.PIERCING_WEAPON).attack(player, EquipmentSlot.MAINHAND);
    }

    *///?}
    /** What the lock throws out must still be there when the player gets the stage, however long that takes. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void droppedByLock_waitsForItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ServerPlayer other = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(other, E2eStages.FULL_PRISMARINE);
        E2eSupport.give(player, Items.PRISMARINE_SHARD, 3);
        E2eSupport.settle(player);
        ItemEntity dropped = droppedNear(helper, player, Items.PRISMARINE_SHARD);
        int age = dropped.getAge();
        dropped.tick();
        helper.assertTrue(age < 0 && dropped.getAge() == age, "the stack should not age");
        //? if <26 {
        dropped.hurt(helper.getLevel().damageSources().lava(), 100);
        //?} else {
        /*dropped.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 100);
        *///?}
        helper.assertTrue(dropped.isAlive(), "lava should not destroy it");

        // The time that any thrown item takes. The endless delay itself stays.
        dropped.tickCount = 40;
        dropped.playerTouch(other);
        helper.assertTrue(dropped.isAlive() && E2eSupport.count(other, Items.PRISMARINE_SHARD) == 0,
                "another player should not take it, even with the stage");
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        dropped.playerTouch(player);
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 3, "its owner should get it back");
        helper.succeed();
    }

    private static void hold(ServerPlayer player, Item item) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    private static InteractionResult useInAir(ServerPlayer player) {
        return player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static void useOn(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static void startBreaking(GameTestHelper helper, ServerPlayer player, BlockPos pos) {
        player.gameMode.handleBlockBreakAction(
                helper.absolutePos(pos),
                ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                Direction.UP,
                helper.getLevel().getMaxBuildHeight(),
                0);
    }

    private static ItemEntity droppedNear(GameTestHelper helper, ServerPlayer player, Item item) {
        List<ItemEntity> found = droppedStacks(helper, player, item);
        helper.assertTrue(found.size() == 1, "expected one dropped stack of " + item + ", found " + found.size());
        return found.getFirst();
    }

    private static List<ItemEntity> droppedStacks(GameTestHelper helper, ServerPlayer player, Item item) {
        return helper.getLevel().getEntitiesOfClass(
                ItemEntity.class, new AABB(player.blockPosition()).inflate(3), entity -> entity.getItem().is(item));
    }
}
