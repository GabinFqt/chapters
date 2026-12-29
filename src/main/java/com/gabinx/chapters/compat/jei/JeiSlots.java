package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.compat.RecipeSlots;
import com.gabinx.chapters.message.client.LockIcon;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The recipe slots of JEI, for the mixins on them. JEI holds what a slot accepts as {@code ITypedIngredient}, and
 * in its tooltip as the bare stack: {@link #item} reads both.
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
    public static void darkenLocked(GuiGraphicsExtractor graphics, Object ingredient) {
        if (RecipeSlots.isLocked(item(ingredient))) {
            LockIcon.darken(graphics, 0, 0);
        }
    }

    @Nullable
    private static ItemStack item(@Nullable Object accepted) {
        if (accepted instanceof ItemStack stack) {
            return stack;
        }
        return accepted instanceof ITypedIngredient<?> typed ? typed.getIngredient(VanillaTypes.ITEM_STACK).orElse(null) : null;
    }
}
