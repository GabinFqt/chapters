package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.compat.RecipeSlots;
import com.gabinx.chapters.message.client.LockIcon;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

//? if <26 {
import java.util.Optional;
//?}

/**
 * The recipe slots of JEI, for the mixins on them. JEI holds what a slot accepts as {@code ITypedIngredient}, before
 * 19.76 as an {@code Optional} of it, and in one place as the bare stack: {@link #item} reads all three.
 */
public final class JeiSlots {
    private JeiSlots() {
    }

    public static <T> List<T> shown(List<T> accepted) {
        return RecipeSlots.shown(accepted, JeiSlots::item);
    }

    public static <T> List<T> sorted(List<T> accepted) {
        return RecipeSlots.sorted(accepted, JeiSlots::item);
    }

    public static void addCount(ITooltipBuilder tooltip, List<?> accepted) {
        Component count = RecipeSlots.count(accepted, JeiSlots::item);
        if (count != null) {
            tooltip.add(count);
        }
    }

    /** JEI has moved the origin to the item. */
    //? if <26 {
    public static void darkenLocked(GuiGraphics graphics, ITypedIngredient<?> ingredient, int x, int y) {
        if (RecipeSlots.isLocked(item(ingredient))) {
            LockIcon.darken(graphics, x, y);
    //?} else {
    /*public static void darkenLocked(GuiGraphics graphics, Object ingredient) {
        if (RecipeSlots.isLocked(item(ingredient))) {
            LockIcon.darken(graphics, 0, 0);
    *///?}
        }
    }

    @Nullable
    private static ItemStack item(@Nullable Object accepted) {
        if (accepted instanceof ItemStack stack) {
            return stack;
        }
        //? if <26 {
        if (accepted instanceof Optional<?> maybe) {
            return maybe.isPresent() ? item(maybe.get()) : null;
        }
        //?}
        return accepted instanceof ITypedIngredient<?> typed ? typed.getIngredient(VanillaTypes.ITEM_STACK).orElse(null) : null;
    }
}
