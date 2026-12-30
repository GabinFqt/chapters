package com.gabinx.chapters.e2e.mek;

import com.gabinx.chapters.compat.mekanism.MekanismChemicalIndex;
import com.gabinx.chapters.compat.mekanism.MekanismJeiChemicals;
import com.gabinx.chapters.e2e.E2eSupport;
import dev.emi.emi.network.FillRecipeC2SPacket;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.recipe_viewer.emi.ChemicalEmiStack;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mekanism.common.registries.MekanismChemicals;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.gabinx.chapters.e2e.mek.MekFixtures.mekanism;

/**
 * What Chapters expects of Mekanism's own JEI and EMI ingredients, checked on the real classes. The hiding itself needs
 * a client: see {@code ChemicalScript}.
 */
@GameTestHolder("chapters_mek")
@PrefixGameTestTemplate(false)
public class RecipeViewerGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void jei_chemicalsAreFoundByTheirClass(GameTestHelper helper) {
        helper.assertTrue(MekanismJEI.TYPE_CHEMICAL.getIngredientClass() == ChemicalStack.class,
                "Chapters asks JEI for the ingredient type of ChemicalStack");
        Object stack = MekanismJeiChemicals.stackOf(mekanism("hydrogen"));
        helper.assertTrue(stack instanceof ChemicalStack chemical && chemical.is(MekanismChemicals.HYDROGEN),
                "the stack of a locked id should hold that chemical");
        helper.assertValueEqual(MekanismJeiChemicals.idOf(stack), mekanism("hydrogen"), "id of a hydrogen stack");
        helper.assertValueEqual(MekanismJEI.CHEMICAL_STACK_HELPER.getResourceLocation((ChemicalStack) stack),
                mekanism("hydrogen"), "id that Mekanism gives to JEI");
        helper.assertTrue(MekanismJeiChemicals.stackOf(mekanism("no_such_chemical")) == null, "an unknown id has no stack");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void emi_chemicalsAreFoundByTheirKey(GameTestHelper helper) {
        ChemicalEmiStack stack = new ChemicalEmiStack(MekFixtures.bucketOf(MekanismChemicals.HYDROGEN));
        helper.assertTrue(MekanismChemicalIndex.isChemical(stack.getKey()), "the key of an EMI stack should be a chemical");
        helper.assertValueEqual(stack.getId(), mekanism("hydrogen"), "id that Mekanism gives to EMI");
        helper.succeed();
    }

    /**
     * Attempt: spend a locked item before the inventory drop with the "+" button of EMI. Its packet moves stacks
     * without a slot click, and only this run has EMI on the server.
     */
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void emi_fillDoesNotTakeLockedIngredients(GameTestHelper helper) {
        ServerPlayer player = MekFixtures.join(helper);
        E2eSupport.giveAndTick(player, Items.PRISMARINE_SHARD, 4);
        fillFromFirstHotbarSlot(player);
        helper.assertTrue(player.inventoryMenu.getSlot(1).getItem().isEmpty(), "locked shards should not enter the grid");
        helper.assertTrue(E2eSupport.count(player, Items.PRISMARINE_SHARD) == 0, "they should be thrown out first");
        E2eSupport.grant(player, MekFixtures.id("prismarine"));
        E2eSupport.giveAndTick(player, Items.PRISMARINE_SHARD, 4);
        fillFromFirstHotbarSlot(player);
        helper.assertTrue(player.inventoryMenu.getSlot(0).getItem().is(Items.PRISMARINE), "unlocked shards should craft");
        helper.succeed();
    }

    /** What EMI sends to fill the 2x2 grid. */
    private static void fillFromFirstHotbarSlot(ServerPlayer player) {
        InventoryMenu menu = player.inventoryMenu;
        ItemStack shard = new ItemStack(Items.PRISMARINE_SHARD);
        new FillRecipeC2SPacket(menu, 0, List.of(menu.getSlot(InventoryMenu.USE_ROW_SLOT_START)), menu.slots.subList(1, 5),
                menu.getSlot(0), List.of(shard.copy(), shard.copy(), shard.copy(), shard.copy())).apply(player);
    }
}
