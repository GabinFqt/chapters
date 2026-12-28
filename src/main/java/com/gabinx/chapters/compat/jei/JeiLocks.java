package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.logic.BudgetedQueue;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.HiddenChange;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What Chapters hides in one JEI runtime, and when. JEI makes a new runtime at each start and forgets what was hidden
 * in the last one, so this object goes with it.
 * <p>
 * Ingredients leave JEI at once. Finding the recipes that output them takes longer and is spread over client ticks.
 */
final class JeiLocks {
    /** Render thread time spent on recipe lookups in one client tick. */
    private static final long LOOKUP_BUDGET_NANOS = 8_000_000L;

    private final IJeiRuntime runtime;
    private final Map<ContentKind, JeiContent<?>> contents;
    private final JeiRecipes recipes;
    /** Locked content whose output recipes are not hidden yet. */
    private final BudgetedQueue<Lock> outputsToHide = new BudgetedQueue<>(LOOKUP_BUDGET_NANOS);
    private ClientStageView.Hidden applied = ClientStageView.Hidden.NOTHING;

    JeiLocks(IJeiRuntime runtime) {
        this.runtime = runtime;
        this.contents = JeiContents.of(runtime);
        this.recipes = new JeiRecipes(runtime);
    }

    IJeiRuntime runtime() {
        return runtime;
    }

    boolean hasRecipesToHide() {
        return !outputsToHide.isEmpty();
    }

    void apply(ClientStageView.Hidden next) {
        HiddenChange change = HiddenChange.between(applied, next);

        contents.forEach((kind, content) -> content.show(change.toShow().of(kind)));
        List<Lock> released = locks(change.toShow());
        released.forEach(outputsToHide::remove);
        recipes.release(released);

        recipes.findIds(change.toHide().of(ContentKind.RECIPE));
        recipes.hideFound();
        contents.forEach((kind, content) -> content.hide(change.toHide().of(kind)));
        for (Lock lock : locks(change.toHide())) {
            // Recipe ids were matched directly above.
            if (lock.kind() != ContentKind.RECIPE) {
                outputsToHide.add(lock);
            }
        }
        applied = next;

        // A normal stage change fits in this first slice, so it is complete in the same tick.
        hideSomeOutputs();
    }

    void hideSomeOutputs() {
        outputsToHide.runSlice(lock -> recipes.findOutputs(lock, outputFoci(lock)));
        recipes.hideFound();
    }

    private List<IFocus<?>> outputFoci(Lock lock) {
        JeiContent<?> content = contents.get(lock.kind());
        return content == null ? List.of() : content.outputFoci(lock.id());
    }

    private static List<Lock> locks(ClientStageView.Hidden hidden) {
        List<Lock> locks = new ArrayList<>();
        hidden.ids().forEach((kind, ids) -> {
            for (ResourceLocation id : ids) {
                locks.add(new Lock(kind, id));
            }
        });
        return locks;
    }
}
