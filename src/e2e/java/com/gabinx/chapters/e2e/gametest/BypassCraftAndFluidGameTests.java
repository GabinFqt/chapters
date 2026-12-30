package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

//? if <26 {
import net.minecraft.world.item.crafting.RecipeHolder;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import java.util.ArrayList;
*///?}

/**
 * A player who wants a locked recipe or a locked fluid and tries every way in that does not need the stage. What stays
 * possible is listed in the wiki page Limits.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class BypassCraftAndFluidGameTests {
    /** Attempt: let the recipe book fill the 2x2 grid, then shift-click the result. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void recipeBook_doesNotCraftLockedOutput(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.give(player, Items.BIRCH_LOG, 4);
        clickRecipe(player, "birch_planks");
        AbstractContainerMenu menu = player.inventoryMenu;
        helper.assertTrue(menu.getSlot(1).getItem().is(Items.BIRCH_LOG), "the recipe book should fill the grid");
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "a locked output should not show");
        E2eSupport.takeResult(menu, player, ClickType.QUICK_MOVE);
        helper.assertTrue(E2eSupport.count(player, Items.BIRCH_PLANKS) == 0, "a locked output should not be crafted");
        helper.succeed();
    }

    /** Attempt: spend a locked item before the inventory drop. The recipe book fills the grid without a slot click. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void recipeBook_doesNotTakeLockedIngredients(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.giveAndTick(player, Items.PRISMARINE_SHARD, 4);
        clickRecipe(player, "prismarine");
        helper.assertTrue(player.inventoryMenu.getSlot(1).getItem().isEmpty(), "locked shards should not enter the grid");
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.giveAndTick(player, Items.PRISMARINE_SHARD, 4);
        clickRecipe(player, "prismarine");
        helper.assertTrue(player.inventoryMenu.getSlot(0).getItem().is(Items.PRISMARINE), "unlocked shards should craft");
        helper.succeed();
    }

    /** Attempt: the same with the "+" button of JEI, whose packets move stacks without a slot click. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void jeiTransfer_doesNotTakeLockedIngredients(GameTestHelper helper) {
        if (!ModList.get().isLoaded("jei")) {
            // Client runs without JEI still register this class: there is no JEI packet to send.
            helper.succeed();
            return;
        }
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        E2eSupport.giveAndTick(player, Items.PRISMARINE_SHARD, 4);
        JeiTransferPackets.transferFirstHotbarSlot(player);
        helper.assertTrue(player.inventoryMenu.getSlot(1).getItem().isEmpty(), "locked shards should not enter the grid");
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "they should be thrown out first");
        E2eSupport.grant(player, E2eStages.FULL_PRISMARINE);
        E2eSupport.giveAndTick(player, Items.PRISMARINE_SHARD, 4);
        JeiTransferPackets.transferFirstHotbarSlot(player);
        helper.assertTrue(player.inventoryMenu.getSlot(0).getItem().is(Items.PRISMARINE), "unlocked shards should craft");
        helper.succeed();
    }

    /** Attempt: keep the result of a station on screen while the stage goes away, then take it. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void staleStationResult_isRefusedAndCostsNothing(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ContainerLevelAccess access = ContainerLevelAccess.create((ServerLevel) player.level(), player.blockPosition());

        E2eSupport.grant(player, E2eStages.STATIONS);
        SmithingMenu smithing = new SmithingMenu(43, player.getInventory(), access);
        smithing.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        smithing.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_HOE));
        smithing.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(new ItemStack(Items.NETHERITE_INGOT));
        checkStaleResult(helper, player, smithing, SmithingMenu.RESULT_SLOT, SmithingMenu.BASE_SLOT);

        E2eSupport.grant(player, E2eStages.STATIONS);
        StonecutterMenu stonecutter = new StonecutterMenu(44, player.getInventory(), access);
        stonecutter.getSlot(StonecutterMenu.INPUT_SLOT).set(new ItemStack(Items.COPPER_BLOCK));
        ResourceLocation cut = ResourceLocation.withDefaultNamespace("cut_copper_from_copper_block_stonecutting");
        //? if <26 {
        for (int i = 0; i < stonecutter.getNumRecipes(); i++) {
            if (stonecutter.getRecipes().get(i).id().equals(cut)) {
        //?} else {
        /*for (int i = 0; i < stonecutter.getNumberOfVisibleRecipes(); i++) {
            if (stonecutter.getVisibleRecipes().entries().get(i).recipe().recipe()
                    .filter(shown -> shown.id().identifier().equals(cut)).isPresent()) {
        *///?}
                stonecutter.clickMenuButton(player, i);
            }
        }
        checkStaleResult(helper, player, stonecutter, StonecutterMenu.RESULT_SLOT, StonecutterMenu.INPUT_SLOT);
        helper.succeed();
    }

    private static void checkStaleResult(
            GameTestHelper helper, ServerPlayer player, AbstractContainerMenu menu, int resultSlot, int inputSlot) {
        player.containerMenu = menu;
        ItemStack result = menu.getSlot(resultSlot).getItem().copy();
        helper.assertFalse(result.isEmpty(), "the stage should open the recipe");
        E2eSupport.revoke(player, E2eStages.STATIONS);
        for (ClickType type : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW)) {
            menu.clicked(resultSlot, 0, type, player);
        }
        helper.assertTrue(menu.getCarried().isEmpty() && E2eSupport.count(player, result.getItem()) == 0,
                result + " should not be taken once its recipe is locked");
        helper.assertFalse(menu.getSlot(inputSlot).getItem().isEmpty(), "a refused take should keep the ingredients");
        E2eSupport.grant(player, E2eStages.STATIONS);
        menu.clicked(resultSlot, 0, ClickType.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(result.getItem()), result + " should be taken with the stage");
        menu.setCarried(ItemStack.EMPTY);
        E2eSupport.revoke(player, E2eStages.STATIONS);
    }

    /** Attempt: a friend with the stage loads the furnace of a player without it, and a hopper waits for the output. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void furnaceOfPlayerWithoutStage_staysShutForAFriend(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper, false).player();
        ServerPlayer friend = E2ePlayers.join(helper, false).player();
        E2eSupport.grant(friend, E2eStages.STATIONS);
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.FURNACE, new BlockPos(4, 3, 4));
        helper.getLevel().setBlock(pos.below(), Blocks.HOPPER.defaultBlockState(), 3);
        HopperBlockEntity hopper = (HopperBlockEntity) helper.getLevel().getBlockEntity(pos.below());

        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "only the owner's stages should count");
        HopperBlockEntity.suckInItems(helper.getLevel(), hopper);
        helper.assertTrue(hopper.isEmpty(), "a locked furnace should have nothing for a hopper");
        E2eSupport.grant(owner, E2eStages.STATIONS);
        E2eSupport.smeltCactus(helper, pos);
        HopperBlockEntity.suckInItems(helper.getLevel(), hopper);
        helper.assertTrue(hopper.countItem(Items.GREEN_DYE) == 1, "an open furnace should feed the hopper");
        helper.succeed();
    }

    /** Attempt: take the water out of a waterlogged block, or pour it into a dry one. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void waterloggedBlock_doesNotGiveOrTakeLockedWater(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        BlockPos slab = new BlockPos(2, 2, 4);
        BlockState dry = Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        BlockState wet = dry.setValue(SlabBlock.WATERLOGGED, true);

        helper.setBlock(slab, wet);
        useAhead(player, new ItemStack(Items.BUCKET));
        helper.assertTrue(helper.getBlockState(slab) == wet && player.getMainHandItem().is(Items.BUCKET),
                "a bucket should not empty a waterlogged block");
        helper.setBlock(slab, dry);
        useAhead(player, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(helper.getBlockState(slab) == dry, "a water bucket should not waterlog a block");

        E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
        useAhead(player, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(helper.getBlockState(slab) == wet, "unlocked water should waterlog the block");
        helper.succeed();
    }

    /** Attempt: a glass bottle instead of a bucket, on a source and on a cauldron, and a water bottle into a cauldron. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void glassBottle_doesNotMoveLockedWater(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        ItemStack waterBottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        BlockState water = Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2);
        BlockPos source = new BlockPos(2, 2, 4);
        BlockPos cauldron = new BlockPos(4, 1, 3);
        helper.setBlock(source, Blocks.WATER);

        useAhead(player, new ItemStack(Items.GLASS_BOTTLE));
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "a bottle should not fill from locked water");
        helper.setBlock(cauldron, water);
        useOn(helper, player, new ItemStack(Items.GLASS_BOTTLE), cauldron);
        helper.assertTrue(helper.getBlockState(cauldron) == water, "a bottle should not take locked water from a cauldron");
        useOn(helper, player, waterBottle.copy(), cauldron);
        helper.assertTrue(helper.getBlockState(cauldron) == water, "a water bottle should not top up a cauldron");
        helper.setBlock(cauldron, Blocks.CAULDRON);
        useOn(helper, player, waterBottle.copy(), cauldron);
        helper.assertTrue(helper.getBlockState(cauldron).is(Blocks.CAULDRON), "a water bottle should not fill a cauldron");

        E2eSupport.grant(player, E2eStages.WATER_TRANSFER);
        useAhead(player, new ItemStack(Items.GLASS_BOTTLE));
        helper.assertTrue(player.getMainHandItem().is(Items.POTION), "a bottle should fill from unlocked water");
        useOn(helper, player, waterBottle.copy(), cauldron);
        helper.assertTrue(helper.getBlockState(cauldron).is(Blocks.WATER_CAULDRON), "unlocked water should fill the cauldron");
        useOn(helper, player, new ItemStack(Items.GLASS_BOTTLE), cauldron);
        helper.assertTrue(helper.getBlockState(cauldron).is(Blocks.CAULDRON), "a bottle should take unlocked water back");
        helper.succeed();
    }

    /** What a click in the recipe book sends, with shift held. */
    private static void clickRecipe(ServerPlayer player, String recipe) {
        //? if <26 {
        RecipeHolder<?> holder = player.level().getServer().getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace(recipe)).orElseThrow();
        player.awardRecipes(List.of(holder));
        player.connection.handlePlaceRecipe(
                new ServerboundPlaceRecipePacket(player.containerMenu.containerId, holder, true));
        //?} else {
        /*ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, ResourceLocation.withDefaultNamespace(recipe));
        RecipeManager recipes = player.level().getServer().getRecipeManager();
        player.awardRecipes(List.of(recipes.byKey(key).orElseThrow()));
        List<RecipeDisplayEntry> shown = new ArrayList<>();
        recipes.listDisplaysForRecipe(key, shown::add);
        player.connection.handlePlaceRecipe(
                new ServerboundPlaceRecipePacket(player.containerMenu.containerId, shown.getFirst().id(), true));
        *///?}
    }

    /** The joined player stands at relative (2, 1, 2): looking +Z, a block at (2, 2, 4) is at eye height. */
    private static void useAhead(ServerPlayer player, ItemStack stack) {
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.setYHeadRot(0.0F);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItem(player, player.level(), stack, InteractionHand.MAIN_HAND);
    }

    private static void useOn(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos relative) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos pos = helper.absolutePos(relative);
        player.gameMode.useItemOn(
                player, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }
}
