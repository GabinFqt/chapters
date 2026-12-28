package com.gabinx.chapters.compat;

import com.gabinx.chapters.stage.ServerState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The id of a recipe whose machine only kept the recipe itself. Built on the first question after the recipes have
 * changed, in one pass, and asked only while something is locked for crafting. Server thread only.
 */
public final class RecipeIds {
    private static final ServerState.Part<RecipeIds> OF_THE_SERVER = ServerState.part(RecipeIds::new);

    private Object source = List.of();
    private int size;
    private Map<Recipe<?>, ResourceLocation> ids = Map.of();

    public RecipeIds() {
    }

    /** {@code null} for a recipe that a mod made up while the game runs. */
    @Nullable
    public static ResourceLocation of(MinecraftServer server, Recipe<?> recipe) {
        return OF_THE_SERVER.get().find(server.getRecipeManager().getRecipes(), recipe);
    }

    /** @param recipes the list to look in: the same object as long as its content is the same */
    @Nullable
    public ResourceLocation find(Collection<? extends RecipeHolder<?>> recipes, Recipe<?> recipe) {
        if (recipes != source || recipes.size() != size) {
            Map<Recipe<?>, ResourceLocation> found = new IdentityHashMap<>(recipes.size());
            for (RecipeHolder<?> holder : recipes) {
                found.put(holder.value(), holder.id());
            }
            source = recipes;
            size = recipes.size();
            ids = found;
        }
        return ids.get(recipe);
    }
}
