package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.ClientSideMerchant;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

//? if <26 {
import java.util.List;
//?} else {
/*import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStackTemplate;
import java.util.stream.Stream;
*///?}

/**
 * A player who wants a locked item and tries every way in that does not need the stage. What stays possible is listed
 * in the wiki page Limits. The plain clicks on a chest are in {@link ItemUseGameTests}.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class BypassItemGameTests {
    private static final Item LOCKED = Items.PRISMARINE_SHARD;

    /** Attempt: the offhand key and number keys on an open chest, on a renamed stack that a hopper has just put in. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void swapKeys_doNotMoveLockedStacks(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        SimpleContainer chest = new SimpleContainer(27);
        ChestMenu menu = ChestMenu.threeRows(7, player.getInventory(), chest);
        player.containerMenu = menu;
        chest.setItem(0, disguised(LOCKED));

        menu.clicked(0, Inventory.SLOT_OFFHAND, ClickType.SWAP, player);
        menu.clicked(0, 3, ClickType.SWAP, player);
        helper.assertTrue(owned(player, LOCKED) == 0 && player.getOffhandItem().isEmpty(),
                "a swap key should not take a locked stack out of a chest");

        player.getInventory().setItem(3, new ItemStack(LOCKED));
        player.getInventory().setItem(Inventory.SLOT_OFFHAND, new ItemStack(LOCKED));
        menu.clicked(1, 3, ClickType.SWAP, player);
        menu.clicked(2, Inventory.SLOT_OFFHAND, ClickType.SWAP, player);
        helper.assertTrue(chest.getItem(1).isEmpty() && chest.getItem(2).isEmpty(),
                "a swap key should not put a locked stack away before the inventory drop");
        helper.succeed();
    }

    /** Attempt: F, to use from the offhand what the main hand may not use. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void offhandKey_doesNotKeepLockedItemThere(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHIELD));
        player.connection.handlePlayerAction(new ServerboundPlayerActionPacket(
                ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, BlockPos.ZERO, Direction.DOWN));
        helper.assertTrue(player.getOffhandItem().is(Items.SHIELD), "the key should swap the hands");
        player.gameMode.useItem(player, player.level(), player.getOffhandItem(), InteractionHand.OFF_HAND);
        helper.assertFalse(player.isUsingItem(), "a locked shield should not block, even before it is taken off");
        player.doTick();
        helper.assertTrue(player.getOffhandItem().isEmpty(), "a locked shield should leave the offhand on the next tick");
        helper.succeed();
    }

    /** Attempt: {@code /give} with components, into a free inventory and into a full one. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void giveCommand_doesNotLast(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        //? if <26 {
        String give = "give " + player.getScoreboardName()
                + " minecraft:prismarine_shard[custom_name='\"Stick\"',enchantment_glint_override=true] 4";
        //?} else {
        /*String give = "give " + player.getScoreboardName()
                + " minecraft:prismarine_shard[custom_name='Stick',enchantment_glint_override=true] 4";
        *///?}
        run(player.level().getServer(), give);
        helper.assertTrue(owned(player, LOCKED) == 4, "the command should reach the inventory first");
        E2eSupport.settle(player);
        helper.assertTrue(owned(player, LOCKED) == 0, "the inventory drop should throw it out, whatever its name");

        fillWithDirt(player);
        run(player.level().getServer(), give);
        // Vanilla gives a full inventory an entity with no pickup delay, reserved for this player.
        player.drop(player.getInventory().removeItem(0, 64), false);
        touchAll(helper, player);
        helper.assertTrue(owned(player, LOCKED) == 0, "the overflow of /give should stay on the ground");
        helper.succeed();
    }

    /** Attempt: stand on a locked item with a full inventory, then make room for it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void roomMadeLater_doesNotLetItIn(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        fillWithDirt(player);
        ItemEntity offered = E2eSupport.offerPickup(helper, player, LOCKED);
        player.drop(player.getInventory().removeItem(0, 64), false);
        offered.playerTouch(player);
        helper.assertTrue(offered.isAlive() && owned(player, LOCKED) == 0, "a free slot should not open the pickup");
        helper.succeed();
    }

    /** Attempt: a dispenser that puts a locked helmet, damaged and renamed, straight on the player's head. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void dispenser_doesNotDressThePlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        BlockPos pos = new BlockPos(2, 1, 3);
        helper.setBlock(pos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.NORTH));
        ItemStack helmet = disguised(Items.IRON_HELMET);
        helmet.setDamageValue(20);
        //? if <26 {
        DispenserBlockEntity dispenser = helper.getBlockEntity(pos);
        //?} else {
        /*DispenserBlockEntity dispenser = helper.getBlockEntity(pos, DispenserBlockEntity.class);
        *///?}
        dispenser.setItem(0, helmet);
        helper.getBlockState(pos).tick(helper.getLevel(), helper.absolutePos(pos), helper.getLevel().getRandom());
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET), "the dispenser should dress the player");
        player.doTick();
        helper.assertTrue(player.getItemBySlot(EquipmentSlot.HEAD).isEmpty(), "the locked helmet should come off on the next tick");
        helper.succeed();
    }

    /** Attempt: buy it from a villager. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void trade_doesNotSellLockedItem(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        MerchantMenu menu = openTrade(player, Items.EMERALD, LOCKED);
        menu.getSlot(0).set(new ItemStack(Items.EMERALD));
        helper.assertTrue(menu.getSlot(2).getItem().is(LOCKED), "the trade should be on offer");
        menu.clicked(2, 0, ClickType.PICKUP, player);
        menu.clicked(2, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(owned(player, LOCKED) == 0, "a locked item should not be bought");
        helper.assertTrue(menu.getSlot(0).getItem().getCount() == 1, "a refused trade should not cost the payment");
        helper.succeed();
    }

    /** Attempt: spend a locked item before the inventory drop. The trade list moves the payment without a slot click. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void tradeList_doesNotTakeLockedPayment(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        MerchantMenu menu = openTrade(player, LOCKED, Items.EMERALD);
        E2eSupport.giveAndTick(player, LOCKED, 1);
        player.connection.handleSelectTrade(new ServerboundSelectTradePacket(0));
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "a locked item should not become a payment");
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.giveAndTick(player, LOCKED, 1);
        player.connection.handleSelectTrade(new ServerboundSelectTradePacket(0));
        helper.assertTrue(menu.getSlot(0).getItem().is(LOCKED), "an unlocked item should pay");
        helper.succeed();
    }

    /** Attempt: right clicks that move a stack between a bundle, the cursor and a slot. The bundle itself is free. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void bundle_doesNotHandOutLockedStack(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        SimpleContainer chest = new SimpleContainer(27);
        ChestMenu menu = ChestMenu.threeRows(7, player.getInventory(), chest);
        player.containerMenu = menu;

        chest.setItem(0, bundleOf(LOCKED));
        menu.clicked(0, 1, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty(), "a locked stack should not go from a bundle to the cursor");
        menu.setCarried(bundleOf(LOCKED));
        menu.clicked(1, 1, ClickType.PICKUP, player);
        helper.assertTrue(chest.getItem(1).isEmpty(), "a locked stack should not go from a bundle to a slot");
        menu.clicked(2, 0, ClickType.PICKUP, player);
        helper.assertTrue(chest.getItem(2).is(Items.BUNDLE), "the bundle itself should still move");

        // The stack that the player has scrolled to in the tooltip leaves first.
        //? if >=26 {
        /*ItemStack mixed = bundleOf(Items.DIRT, LOCKED);
        BundleItem.toggleSelectedItem(mixed, 1);
        menu.setCarried(mixed);
        menu.clicked(1, 1, ClickType.PICKUP, player);
        helper.assertTrue(chest.getItem(1).isEmpty(), "a locked stack should not leave a bundle by being selected");
        BundleItem.toggleSelectedItem(mixed, 0);
        menu.clicked(1, 1, ClickType.PICKUP, player);
        helper.assertTrue(chest.getItem(1).is(Items.DIRT), "a free stack should leave a bundle that also holds a locked one");
        chest.setItem(1, ItemStack.EMPTY);
        *///?}

        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        menu.setCarried(bundleOf(LOCKED));
        menu.clicked(1, 1, ClickType.PICKUP, player);
        helper.assertTrue(chest.getItem(1).is(LOCKED), "an unlocked stack should leave the bundle");
        helper.succeed();
    }

    /** Attempt: take it from an armor stand, which puts it straight in the hand. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void armorStand_itemDoesNotStayInHand(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(3, 1, 3));
        stand.setItemSlot(EquipmentSlot.HEAD, new ItemStack(LOCKED));
        //? if <26 {
        stand.interactAt(player, new Vec3(0, 1.7, 0), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().is(LOCKED), "the stand should hand its item over");
        stand.interactAt(player, new Vec3(0, 1.7, 0), InteractionHand.MAIN_HAND);
        //?} else {
        /*stand.interact(player, InteractionHand.MAIN_HAND, new Vec3(0, 1.7, 0));
        helper.assertTrue(player.getMainHandItem().is(LOCKED), "the stand should hand its item over");
        stand.interact(player, InteractionHand.MAIN_HAND, new Vec3(0, 1.7, 0));
        *///?}
        E2eSupport.settle(player);
        helper.assertTrue(owned(player, LOCKED) == 0, "the inventory drop should throw it out");
        helper.succeed();
    }

    /** Attempt: knock it out of an item frame, or break the block that drops it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void frameAndBlockDrops_stayOnTheGround(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.setBlock(new BlockPos(2, 2, 4), Blocks.STONE);
        ItemFrame frame = new ItemFrame(helper.getLevel(), helper.absolutePos(new BlockPos(2, 2, 3)), Direction.NORTH);
        helper.getLevel().addFreshEntity(frame);
        frame.setItem(new ItemStack(LOCKED), false);
        //? if <26 {
        frame.hurt(player.damageSources().playerAttack(player), 1.0F);
        //?} else {
        /*frame.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1.0F);
        *///?}
        helper.assertTrue(frame.getItem().isEmpty(), "the frame should let its item go");

        BlockPos ore = new BlockPos(3, 1, 3);
        helper.setBlock(ore, Blocks.NETHER_QUARTZ_ORE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        player.gameMode.destroyBlock(helper.absolutePos(ore));
        helper.assertTrue(touchAll(helper, player) >= 2, "the shard and the quartz should lie on the ground");
        helper.assertTrue(owned(player, LOCKED) == 0 && owned(player, Items.QUARTZ) == 0, "neither should be picked up");
        helper.succeed();
    }

    /** Attempt: walk over an arrow that is stuck in the ground. It is not an item entity. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void stuckArrow_isNotPickedUp(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        Arrow arrow = new Arrow(
                helper.getLevel(), player.getX(), player.getY(), player.getZ(), new ItemStack(Items.ARROW), null);
        arrow.pickup = Arrow.Pickup.ALLOWED;
        // Same branch of playerTouch as an arrow in a block.
        arrow.setNoPhysics(true);
        helper.getLevel().addFreshEntity(arrow);
        arrow.playerTouch(player);
        helper.assertTrue(arrow.isAlive() && owned(player, Items.ARROW) == 0, "a locked arrow should stay in the ground");
        E2eSupport.grant(player, E2eStages.ARROWS);
        arrow.playerTouch(player);
        helper.assertTrue(owned(player, Items.ARROW) == 1, "an unlocked arrow should be picked up");
        helper.succeed();
    }

    /** Attempt: die with it, with and without {@code keepInventory}. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void death_doesNotKeepLockedItem(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer kept = dieWith(helper, true);
        helper.assertTrue(owned(kept, LOCKED) == 2, "keepInventory should carry the item over");
        E2eSupport.settle(kept);
        helper.assertTrue(owned(kept, LOCKED) == 0, "the inventory drop should throw it out after the respawn");

        ServerPlayer lost = dieWith(helper, false);
        Vec3 grave = helper.absoluteVec(new Vec3(2.5, 1.0, 2.5));
        lost.teleportTo(grave.x, grave.y, grave.z);
        helper.assertTrue(touchAll(helper, lost) == 1, "the item should lie where the player died");
        helper.assertTrue(owned(lost, LOCKED) == 0, "the dropped item should not come back");
        helper.succeed();
    }

    /** Attempt: log out within the second before the inventory drop. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void logout_doesNotKeepLockedItem(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.give(player, LOCKED, 2);
        E2eSupport.logOut(player);
        ServerPlayer back = E2ePlayers.rejoin(helper, player).player();
        helper.assertTrue(owned(back, LOCKED) == 2, "the player file should still hold the item");
        E2eSupport.settle(back);
        helper.assertTrue(owned(back, LOCKED) == 0, "the inventory drop should throw it out after the login");
        helper.succeed();
    }

    /** Attempt: close the screen with it on the cursor. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void closedScreen_doesNotKeepCursorStack(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        player.containerMenu = ChestMenu.threeRows(7, player.getInventory(), new SimpleContainer(27));
        player.containerMenu.setCarried(new ItemStack(LOCKED, 3));
        player.doCloseContainer();
        E2eSupport.settle(player);
        helper.assertTrue(owned(player, LOCKED) == 0, "the inventory drop should throw it out");
        helper.succeed();
    }

    /** Attempt: let a dispenser fill the bucket, which is allowed, then take the bucket out of it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void dispenserBucket_staysInTheDispenser(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        BlockPos pos = new BlockPos(4, 1, 3);
        helper.setBlock(pos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH));
        helper.setBlock(pos.south(), Blocks.WATER);
        //? if <26 {
        DispenserBlockEntity dispenser = helper.getBlockEntity(pos);
        //?} else {
        /*DispenserBlockEntity dispenser = helper.getBlockEntity(pos, DispenserBlockEntity.class);
        *///?}
        dispenser.setItem(0, new ItemStack(Items.BUCKET));
        helper.getBlockState(pos).tick(helper.getLevel(), helper.absolutePos(pos), helper.getLevel().getRandom());
        helper.assertTrue(dispenser.getItem(0).is(Items.WATER_BUCKET), "a dispenser works without a player");
        DispenserMenu menu = new DispenserMenu(8, player.getInventory(), dispenser);
        player.containerMenu = menu;
        menu.clicked(0, 0, ClickType.PICKUP, player);
        menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(owned(player, Items.WATER_BUCKET) == 0, "a bucket of locked water should not leave the dispenser");
        helper.succeed();
    }

    private static ServerPlayer dieWith(GameTestHelper helper, boolean keepInventory) {
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.give(player, LOCKED, 2);
        //? if <26 {
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        boolean before = rule.get();
        rule.set(keepInventory, player.level().getServer());
        //?} else {
        /*GameRules rules = helper.getLevel().getGameRules();
        boolean before = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, keepInventory, player.level().getServer());
        *///?}
        try {
            player.setHealth(0.0F);
            player.die(player.damageSources().genericKill());
            // The packet, not PlayerList.respawn: only it hands the connection over to the new player.
            player.connection.handleClientCommand(
                    new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));
            return player.level().getServer().getPlayerList().getPlayer(player.getUUID());
        } finally {
            //? if <26 {
            rule.set(before, player.level().getServer());
            //?} else {
            /*rules.set(GameRules.KEEP_INVENTORY, before, player.level().getServer());
            *///?}
        }
    }

    private static MerchantMenu openTrade(ServerPlayer player, Item price, Item sold) {
        ClientSideMerchant merchant = new ClientSideMerchant(player);
        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemCost(price), new ItemStack(sold), 9, 1, 0.0F));
        merchant.overrideOffers(offers);
        player.openMenu(new SimpleMenuProvider((id, inventory, buyer) -> new MerchantMenu(id, inventory, merchant), Component.empty()));
        return (MerchantMenu) player.containerMenu;
    }

    //? if <26 {
    private static ItemStack bundleOf(Item item) {
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(item, 2))));
    //?} else {
    /*private static ItemStack bundleOf(Item... items) {
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(
                Stream.of(items).map(item -> new ItemStackTemplate(item, 2)).toList()));
    *///?}
        return bundle;
    }

    /** Another name and an enchantment glint: a lock goes by item, not by what the stack looks like. */
    private static ItemStack disguised(Item item) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Stick"));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    private static void fillWithDirt(ServerPlayer player) {
        //? if <26 {
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
        //?} else {
        /*for (int slot = 0; slot < player.getInventory().getNonEquipmentItems().size(); slot++) {
        *///?}
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
    }

    /** In the inventory or on the cursor. */
    private static int owned(ServerPlayer player, Item item) {
        ItemStack carried = player.containerMenu.getCarried();
        return E2eSupport.count(player, item) + (carried.is(item) ? carried.getCount() : 0);
    }

    /** Walks over every item around the player. Returns how many are still there. */
    private static int touchAll(GameTestHelper helper, ServerPlayer player) {
        int left = 0;
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(
                ItemEntity.class, new AABB(player.blockPosition()).inflate(3))) {
            entity.setPickUpDelay(0);
            entity.playerTouch(player);
            left += entity.isAlive() ? 1 : 0;
        }
        return left;
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}
