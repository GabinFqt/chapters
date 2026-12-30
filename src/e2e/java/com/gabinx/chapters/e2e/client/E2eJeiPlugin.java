package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.e2e.ChaptersE2e;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.List;

//? if <26 {
import mezz.jei.api.recipe.RecipeType;
//?} else {
/*import mezz.jei.api.recipe.types.IRecipeType;
*///?}

/**
 * Stands in for two other mods. One hides a vanilla recipe, the way KubeJS does from {@code onRuntimeAvailable}.
 * The other shows machine recipes that are not a {@code RecipeHolder} and may have several outputs, and keeps one of
 * them out of its category.
 */
@JeiPlugin
public final class E2eJeiPlugin implements IModPlugin {
    /** Its output is locked by {@code chapters:e2e_planks}, so unlocking that stage must not bring it back. */
    static final ResourceLocation HIDDEN_BY_OTHER = ResourceLocation.withDefaultNamespace("oak_planks");

    //? if <26 {
    static final RecipeType<MachineRecipe> MACHINE =
            RecipeType.create(ChaptersE2e.MOD_ID, "machine", MachineRecipe.class);
    //?} else {
    /*static final IRecipeType<MachineRecipe> MACHINE =
            IRecipeType.create(ChaptersE2e.MOD_ID, "machine", MachineRecipe.class);
    *///?}

    static final MachineRecipe FREE = new MachineRecipe(Items.COBBLESTONE, List.of(Items.GRAVEL));
    static final MachineRecipe DIAMOND_BYPRODUCT = new MachineRecipe(Items.COBBLESTONE, List.of(Items.GRAVEL, Items.DIAMOND));
    static final MachineRecipe TWO_LOCKED = new MachineRecipe(Items.SAND, List.of(Items.PRISMARINE_SHARD, Items.DIAMOND));

    /** In no category: JEI only gives it to somebody who asks how to make a prismarine shard. */
    static final MachineRecipe UNLISTED = new MachineRecipe(Items.DIRT, List.of(Items.PRISMARINE_SHARD));

    @Nullable
    private static IJeiRuntime runtime;

    /** {@code null} while JEI is not running. */
    @Nullable
    static IJeiRuntime runtime() {
        return runtime;
    }

    record MachineRecipe(Item input, List<Item> outputs) {
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(ChaptersE2e.MOD_ID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new MachineCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(MACHINE, List.of(FREE, DIAMOND_BYPRODUCT, TWO_LOCKED));
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        registration.addTypedRecipeManagerPlugin(MACHINE, new UnlistedRecipes());
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        E2eJeiPlugin.runtime = runtime;
        var recipes = runtime.getRecipeManager();
        recipes.hideRecipes(RecipeTypes.CRAFTING, recipes.createRecipeLookup(RecipeTypes.CRAFTING).get()
                .filter(holder -> HIDDEN_BY_OTHER.equals(holder.id()))
                .toList());
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    private static final class UnlistedRecipes implements ISimpleRecipeManagerPlugin<MachineRecipe> {
        @Override
        public boolean isHandledInput(ITypedIngredient<?> input) {
            return false;
        }

        @Override
        public boolean isHandledOutput(ITypedIngredient<?> output) {
            return output.getItemStack().filter(stack -> stack.is(Items.PRISMARINE_SHARD)).isPresent();
        }

        @Override
        public List<MachineRecipe> getRecipesForInput(ITypedIngredient<?> input) {
            return List.of();
        }

        @Override
        public List<MachineRecipe> getRecipesForOutput(ITypedIngredient<?> output) {
            return isHandledOutput(output) ? List.of(UNLISTED) : List.of();
        }

        @Override
        public List<MachineRecipe> getAllRecipes() {
            return List.of();
        }
    }

    private static final class MachineCategory implements IRecipeCategory<MachineRecipe> {
        private final IDrawable icon;

        private MachineCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(Items.FURNACE));
        }

        @Override
        //? if <26 {
        public RecipeType<MachineRecipe> getRecipeType() {
        //?} else {
        /*public IRecipeType<MachineRecipe> getRecipeType() {
        *///?}
            return MACHINE;
        }

        @Override
        public Component getTitle() {
            return Component.literal("E2E machine");
        }

        @Override
        public int getWidth() {
            return 80;
        }

        @Override
        public int getHeight() {
            return 18;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MachineRecipe recipe, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 1, 1).addItemStack(new ItemStack(recipe.input()));
            int x = 41;
            for (Item output : recipe.outputs()) {
                builder.addSlot(RecipeIngredientRole.OUTPUT, x, 1).addItemStack(new ItemStack(output));
                x += 18;
            }
        }
    }
}
