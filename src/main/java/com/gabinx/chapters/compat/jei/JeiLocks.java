package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.ViewerWork;
import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.HiddenChange;
import mezz.jei.api.runtime.IJeiRuntime;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * What Chapters hides in one JEI runtime, and when. JEI makes a new runtime at each start and forgets what was hidden
 * in the last one, so this object goes with it.
 * <p>
 * Only the difference with the last locks is applied. Locked ingredients leave JEI at once. What takes longer is spread
 * over client ticks: finding their recipes, and putting unlocked content back.
 */
final class JeiLocks {
    /** Ids of one kind put back in one client tick. JEI needs some milliseconds for that many. */
    private static final int SHOWN_PER_TICK = 1_000;

    private final IJeiRuntime runtime;
    private final Map<ContentKind, JeiContent<?>> contents;
    private final JeiRecipes recipes;
    private ClientStageView.Hidden applied = ClientStageView.Hidden.NOTHING;
    /** The work in progress. */
    @Nullable
    private ViewerWork.Clock clock;
    @Nullable
    private ViewerWork last;

    JeiLocks(IJeiRuntime runtime) {
        this.runtime = runtime;
        this.contents = JeiContents.of(runtime);
        this.recipes = new JeiRecipes(runtime, contents);
    }

    IJeiRuntime runtime() {
        return runtime;
    }

    /** The last change that JEI fully shows, or {@code null}. */
    @Nullable
    ViewerWork lastWork() {
        return last;
    }

    boolean isBusy() {
        return recipes.isBusy() || contents.values().stream().anyMatch(JeiContent::hasMoreToShow);
    }

    void apply(ClientStageView.Hidden next) {
        if (next.equals(applied)) {
            // Respawn sends everything again, and a stage may only lock travel.
            return;
        }
        HiddenChange change = HiddenChange.between(applied, next);
        if (clock == null) {
            clock = new ViewerWork.Clock();
        }
        clock.time(() -> {
            contents.forEach((kind, content) -> content.show(change.toShow().of(kind)));
            recipes.show(change.toShow());
            // Before the ingredients go: JEI itself leaves out some recipes of an ingredient that is gone.
            recipes.hideIds(change.toHide().of(ContentKind.RECIPE));
            contents.forEach((kind, content) -> content.hide(change.toHide().of(kind)));
            recipes.hideOutputs(change.toHide());
            // A normal stage change fits in this first slice, so it is complete in the same tick.
            slice();
        });
        applied = next;
        stopWhenDone();
    }

    /** One slice. Called at each client tick. */
    void work() {
        if (clock != null) {
            clock.time(this::slice);
            stopWhenDone();
        }
    }

    private void slice() {
        contents.values().forEach(content -> content.showSome(SHOWN_PER_TICK));
        recipes.work();
    }

    private void stopWhenDone() {
        if (isBusy()) {
            return;
        }
        last = clock.stop();
        clock = null;
        Chapters.LOGGER.debug("JEI matches the locks: {} ms of work, at most {} ms in one go, {} ms in all",
                last.workNanos() / 1_000_000L, last.longestNanos() / 1_000_000L, last.totalNanos() / 1_000_000L);
    }
}
