package com.gabinx.chapters.e2e.client;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

//? if <26 {
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.world.item.EnchantedBookItem;
//?} else {
/*import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
*///?}

/** Reads JEI visibility. Hidden ingredients and recipes are what the player would not see. */
public final class JeiProbes {
    private JeiProbes() {
    }

    public static boolean ready() {
        return E2eJeiPlugin.runtime() != null;
    }

    public static boolean itemVisible(Item item) {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        if (runtime == null) {
            return false;
        }
        return runtime.getJeiHelpers().getIngredientVisibility().isIngredientVisible(VanillaTypes.ITEM_STACK, new ItemStack(item));
    }

    static boolean potionVisible(Holder<Potion> potion) {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        return runtime != null && runtime.getJeiHelpers().getIngredientVisibility()
                .isIngredientVisible(VanillaTypes.ITEM_STACK, PotionContents.createItemStack(Items.POTION, potion));
    }

    static ItemStack book(ResourceKey<Enchantment> enchantment, int level) {
        //? if <26 {
        var holder = Minecraft.getInstance().level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getHolderOrThrow(enchantment);
        //?} else {
        /*var holder = Minecraft.getInstance().level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(enchantment);
        *///?}
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, level));
    }

    static boolean bookVisible(ResourceKey<Enchantment> enchantment, int level) {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        return runtime != null && runtime.getJeiHelpers().getIngredientVisibility()
                .isIngredientVisible(VanillaTypes.ITEM_STACK, book(enchantment, level));
    }

    static boolean brewingVisible(Holder<Potion> potion) {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        if (runtime == null) {
            return false;
        }
        var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(
                RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, PotionContents.createItemStack(Items.POTION, potion));
        return runtime.getRecipeManager().createRecipeLookup(RecipeTypes.BREWING).limitFocus(List.of(focus)).get()
                .findAny().isPresent();
    }

    public static boolean fluidVisible(Fluid fluid) {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        if (runtime == null) {
            return false;
        }
        return runtime.getJeiHelpers().getIngredientVisibility().isIngredientVisible(NeoForgeTypes.FLUID_STACK, new FluidStack(fluid, 1000));
    }

    /** True when the item is in the list the player scrolls, not only marked visible. */
    public static boolean itemListed(Item item) {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        if (runtime == null) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return runtime.getIngredientFilter().getFilteredItemStacks().stream()
                .anyMatch(stack -> id.equals(BuiltInRegistries.ITEM.getKey(stack.getItem())));
    //? if <26 {
    }

    /** Types in JEI's search bar. */
    public static void search(String text) {
        E2eJeiPlugin.runtime().getIngredientFilter().setFilterText(text);
    //?}
    }

    public static boolean craftingRecipeVisible(ResourceLocation recipeId, Item output) {
        return recipeVisible(RecipeTypes.CRAFTING, recipeId, output);
    }

    public static boolean smithingRecipeVisible(ResourceLocation recipeId, Item output) {
        return recipeVisible(RecipeTypes.SMITHING, recipeId, output);
    }

    public static boolean spyglassRecipeVisible() {
        return craftingRecipeVisible(ResourceLocation.fromNamespaceAndPath("minecraft", "spyglass"), Items.SPYGLASS);
    }

    /** Nether quartz ore still smelts while quartz itself stays listed ({@code hideInJei: false}). */
    public static boolean quartzSmeltingVisible() {
        return recipeVisible(RecipeTypes.SMELTING, ResourceLocation.fromNamespaceAndPath("minecraft", "quartz"), Items.QUARTZ);
    }

    /** The recipe exists in JEI, and it is still hidden by {@link E2eJeiPlugin}. */
    public static boolean otherModsRecipeStillHidden() {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        if (runtime == null) {
            return false;
        }
        boolean known = runtime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING).includeHidden().get()
                .anyMatch(holder -> E2eJeiPlugin.HIDDEN_BY_OTHER.equals(holder.id()));
        boolean visible = runtime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING).get()
                .anyMatch(holder -> E2eJeiPlugin.HIDDEN_BY_OTHER.equals(holder.id()));
        return known && !visible;
    }

    /** Looked up without a focus: what the player sees when browsing the machine's category. */
    static boolean machineRecipeVisible(E2eJeiPlugin.MachineRecipe recipe) {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        return runtime != null && runtime.getRecipeManager().createRecipeLookup(E2eJeiPlugin.MACHINE).get()
                .anyMatch(recipe::equals);
    }

    /** Asked for by its output, the only way to get this recipe. */
    static boolean unlistedRecipeVisible() {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        if (runtime == null) {
            return false;
        }
        var focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.PRISMARINE_SHARD));
        return runtime.getRecipeManager().createRecipeLookup(E2eJeiPlugin.MACHINE).limitFocus(List.of(focus)).get()
                .anyMatch(recipe -> recipe == E2eJeiPlugin.UNLISTED);
    }

    //? if <26 {
    private static boolean recipeVisible(RecipeType<?> type, ResourceLocation recipeId, Item output) {
    //?} else {
    /*private static boolean recipeVisible(IRecipeType<?> type, ResourceLocation recipeId, Item output) {
    *///?}
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        if (runtime == null) {
            return false;
        }
        var focus = runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(output));
        return runtime.getRecipeManager()
                .createRecipeLookup(type)
                .limitFocus(List.of(focus))
                .get()
                .anyMatch(holder -> holder instanceof net.minecraft.world.item.crafting.RecipeHolder<?> recipe
                        && recipeId.equals(recipe.id()));
    }
}
