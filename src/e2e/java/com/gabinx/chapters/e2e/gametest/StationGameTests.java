package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.MachineGate;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import com.gabinx.chapters.logic.UnknownOwner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

//? if >=26 {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeMap;
*///?}

/**
 * Craft locks outside the crafting grid: two menus that know their player, two blocks that know who placed them.
 */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class StationGameTests {
    private static final BlockPos MACHINE_POS = new BlockPos(4, 2, 4);

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void smithing_lockedRecipeHasNoResult(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        helper.assertTrue(smithNetheriteHoe(player).isEmpty(), "a locked smithing recipe should show no result");
        E2eSupport.grant(player, E2eStages.STATIONS);
        helper.assertTrue(smithNetheriteHoe(player).is(Items.NETHERITE_HOE), "the stage should open the smithing recipe");
        helper.succeed();
    }

    /** The result is empty without a word, like that of a wrong recipe. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 60)
    public static void lockedStation_tellsThePlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        E2ePlayers.Joined smith = E2ePlayers.join(helper);
        smithNetheriteHoe(smith.player());
        smith.drainActionBar();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(smith.drainActionBar().equals(List.of("chapters.refused.recipe")), "the smithing table should say it once");
            cutCopper(smith.player(), "cut_copper_from_copper_block_stonecutting");
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(smith.drainActionBar().equals(List.of("chapters.refused.recipe")), "the stonecutter should say it once");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void stonecutter_locksOnlyTheListedRecipe(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        String locked = "cut_copper_from_copper_block_stonecutting";
        helper.assertTrue(cutCopper(player, locked).isEmpty(), "a locked stonecutter recipe should show no result");
        helper.assertTrue(
                cutCopper(player, "cut_copper_slab_from_copper_block_stonecutting").is(Items.CUT_COPPER_SLAB),
                "another recipe of the same block should still cut");
        E2eSupport.grant(player, E2eStages.STATIONS);
        helper.assertTrue(cutCopper(player, locked).is(Items.CUT_COPPER), "the stage should open the stonecutter recipe");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void furnace_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper, false).player();
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.FURNACE, MACHINE_POS);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "a locked output should not smelt");
        ChaptersConfig.LOCK_MACHINES_BY_OWNER.set(false);
        ItemStack optedOut = E2eSupport.smeltCactus(helper, pos).copy();
        ChaptersConfig.LOCK_MACHINES_BY_OWNER.set(true);
        helper.assertTrue(optedOut.is(Items.GREEN_DYE), "lockMachinesByOwner = false should let every furnace smelt");
        E2eSupport.grant(owner, E2eStages.STATIONS);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "the owner's stage should open it");

        helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(pos, Blocks.FURNACE.defaultBlockState(), 3);
        helper.assertTrue(
                E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "a furnace without an owner is never locked");
        helper.succeed();
    }

    /** What a schematic leaves behind, with {@code machinesWithoutOwner = NEAREST_PLAYER}. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void furnaceWithoutOwner_goesToTheNearestPlayer(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer near = E2ePlayers.join(helper, false).player();
        BlockPos pos = helper.absolutePos(MACHINE_POS);
        helper.getLevel().setBlock(pos, Blocks.FURNACE.defaultBlockState(), 3);
        BlockEntity furnace = helper.getLevel().getBlockEntity(pos);
        // Clear of the player that the natural spawn test keeps 150 blocks up, maybe right over this one.
        BlockPos farAway = pos.above(250);
        helper.getLevel().setBlock(farAway, Blocks.FURNACE.defaultBlockState(), 3);
        ChaptersConfig.MACHINES_WITHOUT_OWNER.set(UnknownOwner.NEAREST_PLAYER);
        try {
            helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "the nearest player has no stage");
            helper.assertTrue(near.getUUID().equals(MachineGate.getOwner(furnace)), "and owns the furnace from then on");
            helper.assertTrue(E2eSupport.smeltCactus(helper, farAway).is(Items.GREEN_DYE), "nobody is near this one");
        } finally {
            ChaptersConfig.MACHINES_WITHOUT_OWNER.set(UnknownOwner.ALLOW);
            helper.getLevel().setBlock(farAway, Blocks.AIR.defaultBlockState(), 3);
        }
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).isEmpty(), "the owner stays when the option goes");
        E2eSupport.grant(near, E2eStages.STATIONS);
        helper.assertTrue(E2eSupport.smeltCactus(helper, pos).is(Items.GREEN_DYE), "their stage should open it");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void furnace_remembersItsOwnerWhoLeft(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer without = E2ePlayers.join(helper, false).player();
        BlockPos lockedPos = E2eSupport.placeAs(helper, without, Items.FURNACE, MACHINE_POS);
        ServerPlayer with = E2ePlayers.join(helper, false).player();
        //? if <26 {
        BlockPos openPos = E2eSupport.placeAs(helper, with, Items.FURNACE, MACHINE_POS.above(2));
        //?} else {
        /*BlockPos openPos = E2eSupport.placeAs(helper, with, Items.FURNACE, MACHINE_POS.west(3));
        *///?}
        // Gained after the furnace was placed: only the save at logout can know about it.
        E2eSupport.grant(with, E2eStages.STATIONS);
        E2eSupport.logOut(without);
        E2eSupport.logOut(with);
        helper.assertTrue(E2eSupport.smeltCactus(helper, lockedPos).isEmpty(), "leaving should not open a locked furnace");
        helper.assertTrue(
                E2eSupport.smeltCactus(helper, openPos).is(Items.GREEN_DYE),
                "the furnace of an offline owner with the stage should keep smelting");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void crafter_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper, false).player();
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.CRAFTER, MACHINE_POS);
        CrafterBlockEntity crafter = (CrafterBlockEntity) helper.getLevel().getBlockEntity(pos);
        crafter.setItem(0, new ItemStack(Items.BONE, 2));
        pulse(helper, pos);
        helper.assertTrue(crafter.getItem(0).getCount() == 2, "a locked recipe should not run nor eat its ingredients");
        helper.assertTrue(preview(crafter, owner).isEmpty(), "the preview should be empty while the recipe is locked");
        E2eSupport.grant(owner, E2eStages.STATIONS);
        helper.assertTrue(preview(crafter, owner).is(Items.BONE_MEAL), "the preview should return with the stage");
        pulse(helper, pos);
        helper.assertTrue(crafter.getItem(0).getCount() == 1, "the owner's stage should let the Crafter run");
        helper.succeed();
    }

    /** Two recipes take the same item. The game only finds the first one, also when it is the locked one. */
    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void lockedFirstRecipe_leavesTheNextOne(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper, false).player();
        ItemStack fragment = new ItemStack(Items.DISC_FRAGMENT_5);
        ServerLevel level = helper.getLevel();
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.FURNACE, MACHINE_POS);
        //? if <26 {
        BlockPos crafterPos = E2eSupport.placeAs(helper, owner, Items.CRAFTER, MACHINE_POS.above(2));
        //?} else {
        /*BlockPos crafterPos = E2eSupport.placeAs(helper, owner, Items.CRAFTER, MACHINE_POS.west(3));
        *///?}
        CrafterBlockEntity crafter = (CrafterBlockEntity) level.getBlockEntity(crafterPos);
        crafter.setItem(0, fragment.copyWithCount(3));
        helper.assertTrue(smeltFragment(helper, pos).isEmpty(), "both recipes are locked");
        helper.assertTrue(preview(crafter, owner).isEmpty(), "in the Crafter too");

        RecipeHolder<?> smelted = level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(fragment), level).orElseThrow();
        //? if <26 {
        boolean firstIsA = smelted.id().getPath().endsWith("_a");
        //?} else {
        /*boolean firstIsA = smelted.id().identifier().getPath().endsWith("_a");
        *///?}
        E2eSupport.grant(owner, firstIsA ? E2eStages.TWIN_B : E2eStages.TWIN_A);
        ItemStack made = smeltFragment(helper, pos);
        helper.assertTrue(made.is(firstIsA ? Items.FLINT : Items.BOWL), "the furnace should make the allowed one, made " + made);
        E2eSupport.revoke(owner, firstIsA ? E2eStages.TWIN_B : E2eStages.TWIN_A);

        RecipeHolder<?> crafted = level.getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, crafter.asCraftInput(), level).orElseThrow();
        //? if <26 {
        firstIsA = crafted.id().getPath().endsWith("_a");
        //?} else {
        /*firstIsA = crafted.id().identifier().getPath().endsWith("_a");
        *///?}
        E2eSupport.grant(owner, firstIsA ? E2eStages.TWIN_B : E2eStages.TWIN_A);
        made = preview(crafter, owner);
        helper.assertTrue(made.is(firstIsA ? Items.FLINT : Items.BOWL), "the Crafter should make the allowed one, shows " + made);
        pulse(helper, crafterPos);
        helper.assertTrue(crafter.getItem(0).getCount() == 2, "and it should craft it");
        E2eSupport.grant(owner, firstIsA ? E2eStages.TWIN_A : E2eStages.TWIN_B);
        helper.assertTrue(preview(crafter, owner).is(firstIsA ? Items.BOWL : Items.FLINT), "with both stages, the first one again");
        helper.succeed();
    }

    /** What fits is kept between the ticks, not beyond a change of the recipes, which some mods make without a reload. */
    @GameTest(template = "empty", batch = "chaptersnewrecipes", timeoutTicks = 40)
    public static void refusedFurnace_findsARecipeThatComesLater(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper, false).player();
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.FURNACE, MACHINE_POS);
        helper.assertTrue(smeltFragment(helper, pos).isEmpty(), "both recipes are locked");
        RecipeManager manager = helper.getLevel().getRecipeManager();
        //? if <26 {
        List<RecipeHolder<?>> before = List.copyOf(manager.getRecipes());
        List<RecipeHolder<?>> more = new ArrayList<>(before);
        more.add(new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("chapters_e2e", "late"), new SmeltingRecipe(
                "", CookingBookCategory.MISC, Ingredient.of(Items.DISC_FRAGMENT_5), new ItemStack(Items.CLAY_BALL), 0, 100)));
        try {
            manager.replaceRecipes(more);
        //?} else {
        /*RecipeMap before = manager.recipeMap();
        List<RecipeHolder<?>> more = new ArrayList<>(before.values());
        more.add(new RecipeHolder<>(
                ResourceKey.create(Registries.RECIPE, ResourceLocation.fromNamespaceAndPath("chapters_e2e", "late")),
                new SmeltingRecipe(new Recipe.CommonInfo(true),
                        new AbstractCookingRecipe.CookingBookInfo(CookingBookCategory.MISC, ""),
                        Ingredient.of(Items.DISC_FRAGMENT_5), new ItemStackTemplate(Items.CLAY_BALL), 0, 100)));
        try {
            E2eSupport.setRecipes(manager, RecipeMap.create(more));
        *///?}
            ItemStack made = smeltFragment(helper, pos);
            helper.assertTrue(made.is(Items.CLAY_BALL), "the furnace should make the new one, made " + made);
        } finally {
            //? if <26 {
            manager.replaceRecipes(before);
            //?} else {
            /*E2eSupport.setRecipes(manager, before);
            *///?}
        }
        helper.succeed();
    }

    /** Both recipes take 100 ticks, half as long as the game takes for no recipe. */
    private static ItemStack smeltFragment(GameTestHelper helper, BlockPos pos) {
        AbstractFurnaceBlockEntity furnace = (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(pos);
        furnace.setItem(1, new ItemStack(Items.COAL));
        furnace.setItem(0, new ItemStack(Items.DISC_FRAGMENT_5));
        for (int tick = 0; tick < 110; tick++) {
            AbstractFurnaceBlockEntity.serverTick(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), furnace);
        }
        return furnace.getItem(2);
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void campfire_asksThePlayerWhoCooks(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer player = E2ePlayers.join(helper, false).player();
        BlockPos pos = helper.absolutePos(MACHINE_POS);
        helper.getLevel().setBlock(pos, Blocks.CAMPFIRE.defaultBlockState(), 3);
        helper.assertFalse(cook(helper, player, pos, Items.POTATO), "a locked recipe should not start");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "the player should keep the food");
        E2eSupport.grant(player, E2eStages.STATIONS);
        helper.assertTrue(cook(helper, player, pos, Items.POTATO), "the stage should open the recipe");
        // Every campfire recipe is in e2e_rules, through its recipe type. Only the potato is in the other stage too.
        helper.assertFalse(cook(helper, player, pos, Items.KELP), "a lock on the recipe type should count");
        E2eSupport.grant(player, E2eStages.RULES_FIRST);
        E2eSupport.grant(player, E2eStages.RULES);
        helper.assertTrue(cook(helper, player, pos, Items.KELP), "its stage should open the whole type");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void brewingStand_followsTheStagesOfItsOwner(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper, false).player();
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.BREWING_STAND, MACHINE_POS);
        helper.assertTrue(brew(helper, pos, Items.GUNPOWDER).is(Items.POTION), "a locked output should not brew");
        helper.assertTrue(
                helper.getLevel().getBlockEntity(pos) instanceof BrewingStandBlockEntity stand
                        && stand.getItem(3).is(Items.GUNPOWDER), "and it should not use up the ingredient");
        ItemStack awkward = brew(helper, pos, Items.NETHER_WART);
        helper.assertTrue(awkward.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(Potions.AWKWARD),
                "an output without a lock should brew");
        E2eSupport.grant(owner, E2eStages.STATIONS);
        helper.assertTrue(brew(helper, pos, Items.GUNPOWDER).is(Items.SPLASH_POTION), "the owner's stage should open it");

        helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        helper.getLevel().setBlock(pos, Blocks.BREWING_STAND.defaultBlockState(), 3);
        helper.assertTrue(brew(helper, pos, Items.GUNPOWDER).is(Items.SPLASH_POTION), "a stand without an owner is never locked");
        helper.succeed();
    }

    /** The item is a potion before and after. The lock is on one kind of it. */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void brewingStand_followsALockOnOnePotion(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer owner = E2ePlayers.join(helper, false).player();
        BlockPos pos = E2eSupport.placeAs(helper, owner, Items.BREWING_STAND, MACHINE_POS);
        helper.assertTrue(isPotion(brew(helper, pos, Potions.AWKWARD, Items.BLAZE_POWDER), Potions.AWKWARD),
                "the locked potion should not brew");
        helper.assertTrue(isPotion(brew(helper, pos, Potions.AWKWARD, Items.SUGAR), Potions.SWIFTNESS),
                "another potion should brew");
        E2eSupport.grant(owner, E2eStages.RULES_FIRST);
        E2eSupport.grant(owner, E2eStages.RULES);
        helper.assertTrue(isPotion(brew(helper, pos, Potions.AWKWARD, Items.BLAZE_POWDER), Potions.STRENGTH),
                "the owner's stage should open it");
        helper.succeed();
    }

    private static boolean isPotion(ItemStack stack, Holder<Potion> potion) {
        return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).is(potion);
    }

    /** @return whether the food went on the campfire */
    private static boolean cook(GameTestHelper helper, ServerPlayer player, BlockPos pos, Item food) {
        ItemStack held = new ItemStack(food);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND, hit);
        return held.isEmpty();
    }

    /** Runs a stand with one bottle of water long enough for one brew, and returns the bottle. */
    private static ItemStack brew(GameTestHelper helper, BlockPos pos, Item ingredient) {
        return brew(helper, pos, Potions.WATER, ingredient);
    }

    private static ItemStack brew(GameTestHelper helper, BlockPos pos, Holder<Potion> bottle, Item ingredient) {
        BrewingStandBlockEntity stand = (BrewingStandBlockEntity) helper.getLevel().getBlockEntity(pos);
        stand.setItem(0, PotionContents.createItemStack(Items.POTION, bottle));
        stand.setItem(3, new ItemStack(ingredient));
        stand.setItem(4, new ItemStack(Items.BLAZE_POWDER));
        for (int tick = 0; tick < 410; tick++) {
            BrewingStandBlockEntity.serverTick(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), stand);
        }
        return stand.getItem(0);
    }

    private static ItemStack smithNetheriteHoe(ServerPlayer player) {
        SmithingMenu menu = new SmithingMenu(43, player.getInventory(), access(player));
        open(player, menu, Blocks.SMITHING_TABLE);
        menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_HOE));
        menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(new ItemStack(Items.NETHERITE_INGOT));
        return menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
    }

    private static ItemStack cutCopper(ServerPlayer player, String recipe) {
        StonecutterMenu menu = new StonecutterMenu(44, player.getInventory(), access(player));
        open(player, menu, Blocks.STONECUTTER);
        menu.getSlot(StonecutterMenu.INPUT_SLOT).set(new ItemStack(Items.COPPER_BLOCK));
        ResourceLocation id = ResourceLocation.withDefaultNamespace(recipe);
        //? if <26 {
        for (int i = 0; i < menu.getNumRecipes(); i++) {
            if (menu.getRecipes().get(i).id().equals(id)) {
        //?} else {
        /*for (int i = 0; i < menu.getNumberOfVisibleRecipes(); i++) {
            var shown = menu.getVisibleRecipes().entries().get(i).recipe().recipe();
            if (shown.isPresent() && shown.get().id().identifier().equals(id)) {
        *///?}
                menu.clickMenuButton(player, i);
                return menu.getSlot(StonecutterMenu.RESULT_SLOT).getItem();
            }
        }
        throw new IllegalStateException("the stonecutter should still list " + id);
    }

    /** The game closes the menu of a block that is not there on the next tick. */
    private static void open(ServerPlayer player, AbstractContainerMenu menu, Block block) {
        ((ServerLevel) player.level()).setBlockAndUpdate(player.blockPosition(), block.defaultBlockState());
        player.containerMenu = menu;
    }

    private static void pulse(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().getBlockState(pos).tick(helper.getLevel(), pos, helper.getLevel().getRandom());
    }

    private static ItemStack preview(CrafterBlockEntity crafter, ServerPlayer viewer) {
        return crafter.createMenu(45, viewer.getInventory(), viewer).getSlot(45).getItem();
    }

    private static ContainerLevelAccess access(ServerPlayer player) {
        return ContainerLevelAccess.create((ServerLevel) player.level(), player.blockPosition());
    }
}
