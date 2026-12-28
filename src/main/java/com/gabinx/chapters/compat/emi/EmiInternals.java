package com.gabinx.chapters.compat.emi;

import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.config.SidebarType;
import dev.emi.emi.registry.EmiRecipes;
import dev.emi.emi.registry.EmiStackList;
import dev.emi.emi.runtime.EmiReloadManager;
import dev.emi.emi.screen.EmiScreenManager;
import dev.emi.emi.search.EmiSearch;
import net.minecraft.client.Minecraft;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The only place that touches EMI outside its public API. EMI's API can hide content while EMI reloads
 * ({@code EmiRegistry.removeEmiStacks}, {@code removeRecipes}) and has nothing to do it later. The lists it draws from
 * are public static fields, with the same names from EMI 1.1.13 to 1.1.24.
 * <p>
 * {@link #missing} looks for each of them once, before the first use, so that a later EMI without one of them makes
 * {@link ChaptersEmiView} use EMI reloads from the start. {@link #reload} needs none of them.
 * <p>
 * EMI writes these fields from its own threads. A compare-and-set makes sure we never put back a list that EMI has
 * replaced in the meantime.
 */
final class EmiInternals {
    private static final List<String> MISSING = new ArrayList<>();

    private static final VarHandle INDEX = field(EmiStackList.class, "stacks", List.class);
    private static final VarHandle RECIPES = field(EmiRecipes.class, "manager", EmiRecipeManager.class);

    static {
        field(EmiRecipes.class, "byWorkstation", Map.class);
        method(EmiStackList.class, "bakeFiltered", void.class);
        method(EmiSearch.class, "update", void.class);
        method(EmiScreenManager.class, "repopulatePanels", void.class, SidebarType.class);
        method(EmiScreenManager.class, "forceRecalculate", void.class);
        method(EmiReloadManager.class, "isLoaded", boolean.class);
    }

    private EmiInternals() {
    }

    /** What this EMI does not have. Nothing below may be called, except {@link #reload}, unless this is empty. */
    static List<String> missing() {
        return List.copyOf(MISSING);
    }

    private static VarHandle field(Class<?> owner, String name, Class<?> type) {
        try {
            return MethodHandles.lookup().findStaticVarHandle(owner, name, type);
        } catch (ReflectiveOperationException | LinkageError e) {
            MISSING.add(owner.getSimpleName() + "." + name);
            return null;
        }
    }

    private static void method(Class<?> owner, String name, Class<?> result, Class<?>... parameters) {
        try {
            MethodHandles.lookup().findStatic(owner, name, MethodType.methodType(result, parameters));
        } catch (ReflectiveOperationException | LinkageError e) {
            MISSING.add(owner.getSimpleName() + "." + name + "()");
        }
    }

    /** False while EMI loads, or when it has no data (title screen, failed load). */
    static boolean loaded() {
        try {
            return EmiReloadManager.isLoaded();
        } catch (NullPointerException e) {
            // EMI reads its thread field twice without a lock, and the thread clears it as its last action.
            return false;
        }
    }

    static List<EmiStack> index() {
        return EmiStackList.stacks;
    }

    static boolean replaceIndex(List<EmiStack> expected, List<EmiStack> next) {
        return INDEX.compareAndSet(expected, next);
    }

    /** Rebuilds the list the player scrolls from the index, minus what the player hid in EMI's edit mode. */
    static void bakeVisibleIndex() {
        EmiStackList.bakeFiltered();
    }

    static void filterRecipes(Supplier<HiddenEmiContent> hidden) {
        EmiRecipeManager current = EmiRecipes.manager;
        if (!(current instanceof FilteredRecipeManager)) {
            RECIPES.compareAndSet(current, new FilteredRecipeManager(current, hidden));
        }
    }

    /** Only from a plugin's {@code initialize}: EMI has just cleared the map and has not filled it yet. */
    static void filterWorkstations(Supplier<HiddenEmiContent> hidden) {
        if (!(EmiRecipes.byWorkstation instanceof FilteredWorkstations)) {
            EmiRecipes.byWorkstation = new FilteredWorkstations(EmiRecipes.byWorkstation, hidden);
        }
    }

    /** Runs the current search again (on EMI's search thread) and redraws the open panels. */
    static void refreshScreens() {
        EmiSearch.update();
        EmiScreenManager.repopulatePanels(SidebarType.INDEX);
        // EMI does this by itself when a screen opens. It also recomputes the craftable list.
        if (Minecraft.getInstance().screen != null) {
            EmiScreenManager.forceRecalculate();
        }
    }

    /** Full EMI reload on EMI's own thread. A call during a reload makes EMI start over once. */
    static void reload() {
        EmiReloadManager.reload();
    }
}
