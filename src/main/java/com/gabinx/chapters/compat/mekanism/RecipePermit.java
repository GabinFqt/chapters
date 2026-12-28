package com.gabinx.chapters.compat.mekanism;

import com.gabinx.chapters.compat.MachineRecipe;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.common.recipe.lookup.IRecipeLookupHandler;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Whether a machine of Mekanism may run the recipe it holds, for whoever it works for. Mekanism takes a recipe up once and then
 * works on it tick after tick, so the locks are looked at when it starts and once a second from then on: a stage that is
 * given or taken away counts within a second, and the ticks between cost one comparison. A machine without a recipe, or
 * one that waits for energy or room, asks nothing.
 */
public final class RecipePermit {
    private static final int SAME_ANSWER_TICKS = 20;

    /** What the mixin on {@code CachedRecipe} adds to it. */
    public interface Holder {
        void chapters$setPermit(RecipePermit permit);
    }

    private final IRecipeLookupHandler<?> machine;
    private final MekanismRecipe<?> recipe;
    @Nullable
    private MachineRecipe made;
    private boolean refused;
    private long askAgainAt = Long.MIN_VALUE;

    public RecipePermit(IRecipeLookupHandler<?> machine, MekanismRecipe<?> recipe) {
        this.machine = machine;
        this.recipe = recipe;
    }

    public boolean isRefused() {
        if (MachineRecipe.nothingIsLocked() || !(machine.getLevel() instanceof ServerLevel level)) {
            return false;
        }
        long now = level.getGameTime();
        if (now >= askAgainAt) {
            askAgainAt = now + SAME_ANSWER_TICKS;
            if (made == null) {
                made = MekanismRecipes.describe(level, recipe);
            }
            MachineRecipe recipeMade = made;
            refused = MekanismOwners.refuses(level, machine, player -> recipeMade.isLockedFor(level.getServer(), player));
        }
        return refused;
    }
}
