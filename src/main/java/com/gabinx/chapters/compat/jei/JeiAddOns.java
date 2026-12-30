package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeViewerCompat;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.advanced.IRecipeManagerPlugin;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The recipe manager plugins that other mods gave JEI. Only they may know recipes for one ingredient that are not in
 * the list of their category: JEI lists all of its own.
 * <p>
 * JEI has no call for them, so they are read from its fields, here and nowhere else. When a field is gone, {@link #of}
 * says so and JEI itself is asked. That is the slower way: through JEI, each question also goes to its plugin for
 * firework stars, which walks through every item of the game to answer.
 */
final class JeiAddOns {
    private final List<IRecipeManagerPlugin> plugins;

    private JeiAddOns(List<IRecipeManagerPlugin> plugins) {
        this.plugins = plugins;
    }

    /** {@code null} when this JEI is built in another way. Then JEI itself has to be asked, which is slower. */
    @Nullable
    static JeiAddOns of(IRecipeManager manager) {
        try {
            List<IRecipeManagerPlugin> found = new ArrayList<>();
            for (Object plugin : (List<?>) read(read(read(manager, "internal"), "pluginManager"), "plugins")) {
                // JEI wraps the simple kind of plugin.
                //? if <26 {
                Object owner = plugin.getClass().getSimpleName().equals("TypedRecipeManagerPluginAdapter")
                        ? read(plugin, "plugin")
                        : plugin;
                //?} else {
                /*Object owner = plugin.getClass().getSimpleName().endsWith("RecipeManagerPluginAdapter")
                        ? read(plugin, "plugin")
                        : plugin;
                *///?}
                if (!owner.getClass().getName().startsWith("mezz.jei.")) {
                    Chapters.LOGGER.debug("{} may give JEI recipes that are in no category", owner.getClass().getName());
                    found.add((IRecipeManagerPlugin) plugin);
                }
            }
            return new JeiAddOns(found);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            RecipeViewerCompat.worksSlower("This JEI does not tell which mods add recipes to it."
                    + " After a login, the recipes of locked items take longer to go", e);
            return null;
        }
    }

    private static Object read(Object owner, String name) throws ReflectiveOperationException {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    boolean isEmpty() {
        return plugins.isEmpty();
    }

    /** What the plugins give for these outputs, by category. */
    //? if <26 {
    Map<RecipeType<?>, List<Object>> recipes(IRecipeManager manager, List<IFocus<?>> foci) {
    //?} else {
    /*Map<RecipeType<?>, List<Object>> recipes(List<IFocus<?>> foci) {
    *///?}
        Map<RecipeType<?>, List<Object>> found = new LinkedHashMap<>();
        for (IRecipeManagerPlugin plugin : List.copyOf(plugins)) {
            try {
                for (IFocus<?> focus : foci) {
                    for (RecipeType<?> type : plugin.getRecipeTypes(focus)) {
                        //? if <26 {
                        List<?> recipes = plugin.getRecipes(manager.getRecipeCategory(type), focus);
                        //?} else {
                        /*List<?> recipes = plugin.getRecipes(type, focus);
                        *///?}
                        if (!recipes.isEmpty()) {
                            found.computeIfAbsent(type, key -> new ArrayList<>()).addAll(recipes);
                        }
                    }
                }
            } catch (RuntimeException | LinkageError e) {
                // JEI also stops asking a plugin that fails.
                Chapters.LOGGER.warn("A JEI plugin failed: {}. The recipes that only it gives are not hidden",
                        plugin.getClass().getName(), e);
                plugins.remove(plugin);
            }
        }
        return found;
    }
}
