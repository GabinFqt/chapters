package com.gabinx.chapters.e2e.client;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** The slot of {@link SlotScript} in JEI. */
final class JeiSlot implements SlotScript.Viewer {
    private static final Set<Item> ACCEPTED = Set.of(Items.AMETHYST_SHARD, Items.QUARTZ, Items.STICK, Items.STONE);

    @Override
    public void open() {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        runtime.getRecipesGui().show(runtime.getJeiHelpers().getFocusFactory()
                .createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(SlotScript.OUTPUT)));
    }

    /** JEI does not say where a slot is, but it says what is under the pointer. */
    @Override
    public int[] slot() {
        var window = Minecraft.getInstance().getWindow();
        for (int y = 0; y < window.getGuiScaledHeight(); y += 6) {
            for (int x = 0; x < window.getGuiScaledWidth(); x += 6) {
                SlotScript.point(new int[] {x, y});
                if (shown() != null && ACCEPTED.contains(shown())) {
                    return new int[] {x, y};
                }
            }
        }
        return null;
    }

    @Override
    public Item shown() {
        return E2eJeiPlugin.runtime().getRecipesGui().getIngredientUnderMouse(VanillaTypes.ITEM_STACK)
                .map(ItemStack::getItem).orElse(null);
    }

    @Override
    public boolean tooltipTells() {
        IJeiRuntime runtime = E2eJeiPlugin.runtime();
        //? if <26 {
        var recipe = Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING).stream()
                .filter(holder -> holder.id().getPath().equals("e2e_slot_choice")).findFirst().orElseThrow();
        //?} else {
        /*var recipe = runtime.getRecipeManager().createRecipeLookup(RecipeTypes.CRAFTING).get()
                .filter(holder -> holder.id().getPath().equals("e2e_slot_choice")).findFirst().orElseThrow();
        *///?}
        var layout = runtime.getRecipeManager().createRecipeLayoutDrawable(
                runtime.getRecipeManager().getRecipeCategory(RecipeTypes.CRAFTING), recipe,
                runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup()).orElseThrow();
        var slot = (IRecipeSlotDrawable) layout.getRecipeSlotsView().getSlotViews(RecipeIngredientRole.INPUT).stream()
                .filter(view -> view.getAllIngredients().count() == 4).findFirst().orElseThrow();
        List<Object> added = new ArrayList<>();
        slot.getTooltip((ITooltipBuilder) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[] {ITooltipBuilder.class}, (proxy, method, args) -> {
                    if (args != null) {
                        added.addAll(List.of(args));
                    }
                    return method.getReturnType() == List.class ? List.of() : null;
                }));
        return added.stream().filter(Objects::nonNull).anyMatch(SlotScript::countsTwoOfFour);
    }
}
