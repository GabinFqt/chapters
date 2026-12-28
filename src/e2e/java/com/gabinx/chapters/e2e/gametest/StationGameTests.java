package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eStages;
import com.gabinx.chapters.e2e.E2eSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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

    @GameTest(template = "empty", batch = "chapters", timeoutTicks = 40)
    public static void furnace_remembersItsOwnerWhoLeft(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        ServerPlayer without = E2ePlayers.join(helper, false).player();
        BlockPos lockedPos = E2eSupport.placeAs(helper, without, Items.FURNACE, MACHINE_POS);
        ServerPlayer with = E2ePlayers.join(helper, false).player();
        BlockPos openPos = E2eSupport.placeAs(helper, with, Items.FURNACE, MACHINE_POS.above(2));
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

    private static ItemStack smithNetheriteHoe(ServerPlayer player) {
        SmithingMenu menu = new SmithingMenu(43, player.getInventory(), access(player));
        menu.getSlot(SmithingMenu.TEMPLATE_SLOT).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        menu.getSlot(SmithingMenu.BASE_SLOT).set(new ItemStack(Items.DIAMOND_HOE));
        menu.getSlot(SmithingMenu.ADDITIONAL_SLOT).set(new ItemStack(Items.NETHERITE_INGOT));
        return menu.getSlot(SmithingMenu.RESULT_SLOT).getItem();
    }

    private static ItemStack cutCopper(ServerPlayer player, String recipe) {
        StonecutterMenu menu = new StonecutterMenu(44, player.getInventory(), access(player));
        menu.getSlot(StonecutterMenu.INPUT_SLOT).set(new ItemStack(Items.COPPER_BLOCK));
        ResourceLocation id = ResourceLocation.withDefaultNamespace(recipe);
        for (int i = 0; i < menu.getNumRecipes(); i++) {
            if (menu.getRecipes().get(i).id().equals(id)) {
                menu.clickMenuButton(player, i);
                return menu.getSlot(StonecutterMenu.RESULT_SLOT).getItem();
            }
        }
        throw new IllegalStateException("the stonecutter should still list " + id);
    }

    private static void pulse(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().getBlockState(pos).tick(helper.getLevel(), pos, helper.getLevel().getRandom());
    }

    private static ItemStack preview(CrafterBlockEntity crafter, ServerPlayer viewer) {
        return crafter.createMenu(45, viewer.getInventory(), viewer).getSlot(45).getItem();
    }

    private static ContainerLevelAccess access(ServerPlayer player) {
        return ContainerLevelAccess.create(player.serverLevel(), player.blockPosition());
    }
}
