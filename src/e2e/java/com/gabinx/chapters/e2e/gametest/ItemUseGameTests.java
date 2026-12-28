package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.List;

/** {@code preventUse}, the cursor stack, and the pickup and drop loop. Stage {@code e2e_use} lets the player hold its items. */
public class ItemUseGameTests {
    private static final BlockPos TARGET = new BlockPos(3, 1, 3);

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
        helper.succeed();
    }

    /** A spear stab goes through no attack event, so it has its own check. The spear hits nothing closer than two blocks. */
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
        helper.succeed();
    }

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

    public static void lockedStack_doesNotLeaveChestOnCursor(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        SimpleContainer chest = new SimpleContainer(27);
        chest.setItem(0, new ItemStack(Items.PRISMARINE_SHARD, 8));
        ChestMenu menu = ChestMenu.threeRows(7, player.getInventory(), chest);
        player.containerMenu = menu;

        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
        menu.clicked(0, 0, ContainerInput.SWAP, player);
        helper.assertTrue(menu.getCarried().isEmpty() && E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0,
                "a locked stack should not leave the chest");
        helper.assertTrue(chest.getItem(0).getCount() == 8, "the refused stack should stay whole in the chest");

        menu.setCarried(new ItemStack(Items.PRISMARINE_SHARD, 3));
        menu.clicked(1, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(chest.getItem(1).isEmpty(), "a locked cursor stack should not enter a slot");
        E2eSupport.settle(player);
        helper.assertTrue(menu.getCarried().isEmpty(), "the audit should empty the cursor");
        helper.assertTrue(droppedNear(helper, player, Items.PRISMARINE_SHARD).getItem().getCount() == 3,
                "the cursor stack should be on the ground, not deleted");

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        menu.clicked(0, 0, ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().getCount() == 8, "an unlocked stack should be picked up");
        helper.succeed();
    }

    /** Oak planks can be picked up but not kept: the stack the lock drops must not come back by itself. */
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

    private static void stab(ServerPlayer player) {
        player.getMainHandItem().get(DataComponents.PIERCING_WEAPON).attack(player, EquipmentSlot.MAINHAND);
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
                helper.getLevel().getMaxY(),
                0);
    }

    private static ItemEntity droppedNear(GameTestHelper helper, ServerPlayer player, Item item) {
        List<ItemEntity> found = helper.getLevel().getEntitiesOfClass(
                ItemEntity.class, new AABB(player.blockPosition()).inflate(3), entity -> entity.getItem().is(item));
        helper.assertTrue(found.size() == 1, "expected one dropped stack of " + item + ", found " + found.size());
        return found.getFirst();
    }
}
