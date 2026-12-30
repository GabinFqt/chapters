package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.compat.RecipeHash;
import com.google.common.hash.HashCode;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

//? if <26 {
import java.util.ArrayList;
import java.util.Collection;
//?}

/**
 * The locks for which JEI gives no recipe outside its categories, kept from one login to the next. They hold as long as
 * the server sends the same recipes: a mod makes the recipes that it only gives for one item from those, or from
 * nothing that changes while the game runs.
 */
final class JeiCompleteLocks {
    /** Until the game closes. {@code recipes} is a hash of every recipe of the server. */
    private record Known(long recipes, Set<Lock> locks) {
    }

    @Nullable
    private static Known last;

    private final Iterator<RecipeHolder<?>> toRead;
    private final RecipeHash hash;
    private long sum;
    /** One recipe has no hash, so nobody can tell whether the recipes are the same. */
    private boolean unknown;

    //? if <26 {
    JeiCompleteLocks(Collection<RecipeHolder<?>> recipes, RecipeHash hash) {
        this.toRead = new ArrayList<>(recipes).iterator();
    //?} else {
    /*JeiCompleteLocks(Iterator<RecipeHolder<?>> recipes, RecipeHash hash) {
        this.toRead = recipes;
    *///?}
        this.hash = hash;
    }

    /** Reads one recipe. {@code null} until all are read. */
    @Nullable
    Set<Lock> step() {
        if (toRead.hasNext()) {
            RecipeHolder<?> recipe = toRead.next();
            HashCode content = hash.of(recipe.value());
            if (content == null) {
                unknown = true;
            } else {
                // They come in no fixed order.
                sum += RecipeHash.mix(recipe.id().hashCode(), content.asLong());
            }
            return null;
        }
        if (unknown) {
            return new HashSet<>();
        }
        if (last == null || last.recipes != sum) {
            last = new Known(sum, new HashSet<>());
        }
        return last.locks;
    }
}
