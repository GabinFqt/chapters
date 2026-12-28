package com.gabinx.chapters.e2e.mek;

import com.gabinx.chapters.compat.mekanism.MekanismChemicalIndex;
import com.gabinx.chapters.compat.mekanism.MekanismJeiChemicals;
import mekanism.api.chemical.ChemicalStack;
import mekanism.client.recipe_viewer.emi.ChemicalEmiStack;
import mekanism.client.recipe_viewer.jei.MekanismJEI;
import mekanism.common.registries.MekanismChemicals;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
}
