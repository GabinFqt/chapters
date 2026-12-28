package com.gabinx.chapters.e2e.gametest;

import com.gabinx.chapters.compat.RecipeHash;
import com.google.common.hash.HashCode;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The JEI side skips the layout of a recipe whose hash it knows, so a wrong hash would show or hide a wrong recipe. */
@GameTestHolder("chapters")
@PrefixGameTestTemplate(false)
public class RecipeHashGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void recipeHash_followsTheContent(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RecipeHash firstLogin = new RecipeHash(registries);
        RecipeHash secondLogin = new RecipeHash(registries);
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            HashCode hash = firstLogin.of(holder.value());
            helper.assertTrue(hash != null, holder.id() + " should have a hash");
            helper.assertTrue(hash.equals(secondLogin.of(holder.value())), holder.id() + " should keep its hash");
        }
        HashCode diamond = firstLogin.of(smithing(new ItemStack(Items.DIAMOND)));
        helper.assertTrue(diamond.equals(secondLogin.of(smithing(new ItemStack(Items.DIAMOND)))),
                "another object with the same content should have the same hash");
        helper.assertTrue(!diamond.equals(firstLogin.of(smithing(new ItemStack(Items.EMERALD)))),
                "another result should change the hash");
        helper.succeed();
    }

    private static SmithingTransformRecipe smithing(ItemStack result) {
        return new SmithingTransformRecipe(Ingredient.of(Items.PAPER), Ingredient.of(Items.STICK), Ingredient.of(Items.STONE), result);
    }
}
