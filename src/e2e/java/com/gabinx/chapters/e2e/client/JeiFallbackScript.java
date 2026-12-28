package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import com.gabinx.chapters.event.LoadingProblems;
import com.gabinx.chapters.logic.ClientStageView;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.world.item.Items;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

import static com.gabinx.chapters.e2e.client.HarnessSteps.check;
import static com.gabinx.chapters.e2e.client.HarnessSteps.settle;
import static com.gabinx.chapters.e2e.client.HarnessSteps.step;
import static com.gabinx.chapters.e2e.client.HarnessSteps.until;

/**
 * A JEI without the private fields that Chapters reads: the real one, behind an object that has only its public methods.
 * The same content has to be hidden, and the player has to be told.
 */
final class JeiFallbackScript {
    private JeiFallbackScript() {
    }

    static void build() {
        showEverything("8D.1");
        check("8D.2", () -> JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && JeiProbes.unlistedRecipeVisible(),
                "without locks, the recipe that JEI only gives for one item should show");
        step(() -> new ChaptersJeiModPlugin().onRuntimeAvailable(withoutFields(E2eJeiPlugin.runtime())));
        settle();
        until("8D.3", () -> !ModInternals.jeiBusy() && !ModInternals.jeiChecking(), 2400,
                "every locked item should have been asked for, through JEI itself");
        check("8D.4", () -> !JeiProbes.itemVisible(Items.PRISMARINE_SHARD) && !JeiProbes.unlistedRecipeVisible(),
                "the slower way should hide the same content");
        check("8D.5", () -> LoadingProblems.slower().stream().anyMatch(line -> line.startsWith("This JEI")),
                "/chapters problems should say that JEI takes the slower way");

        showEverything("8D.6");
        step(() -> new ChaptersJeiModPlugin().onRuntimeAvailable(E2eJeiPlugin.runtime()));
        settle();
        until("8D.7", () -> !ModInternals.jeiBusy() && !JeiProbes.unlistedRecipeVisible(), 600,
                "the usual way should be back");
    }

    /** A runtime takes over from another one only when that one hides nothing: a new JEI starts with everything shown. */
    private static void showEverything(String id) {
        step(() -> ChaptersJeiModPlugin.onLockedContentChanged(ClientStageView.Hidden.NOTHING));
        until(id, () -> !ModInternals.jeiBusy(), 600, "JEI should show everything");
    }

    private static IJeiRuntime withoutFields(IJeiRuntime runtime) {
        IRecipeManager recipes = onlyMethods(IRecipeManager.class, runtime.getRecipeManager(), null);
        return onlyMethods(IJeiRuntime.class, runtime, recipes);
    }

    /** @param recipes the answer of {@code getRecipeManager}, or {@code null} to pass that on like the rest */
    private static <T> T onlyMethods(Class<T> type, T real, IRecipeManager recipes) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, arguments) -> {
            if (recipes != null && method.getName().equals("getRecipeManager")) {
                return recipes;
            }
            try {
                return method.invoke(real, arguments);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }));
    }
}
