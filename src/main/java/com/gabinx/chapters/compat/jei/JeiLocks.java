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
 * Only the difference with the last locks is applied, a slice of {@link #BUDGET_NANOS} per client tick. A normal stage
 * change fits in the first slice. After a login on a large pack it takes some ticks: first the locked recipe ids, then
 * the locked items, which leave the list of JEI in batches, then the recipes that make them.
 */
final class JeiLocks {
    /** Render thread time in one client tick. One call to JEI can go over it, never by much: see {@link JeiContent}. */
    private static final long BUDGET_NANOS = 8_000_000L;

    private final IJeiRuntime runtime;
    private final Map<ContentKind, JeiContent<?>> contents;
    private final JeiRecipes recipes;
    private ClientStageView.Hidden applied = ClientStageView.Hidden.NOTHING;
    /** The work in progress. */
    @Nullable
    private ViewerWork.Clock clock;
    @Nullable
    private ViewerWork last;
    /** The same for the recipes that no category of JEI lists, which come after. */
    @Nullable
    private ViewerWork.Clock checkClock;
    @Nullable
    private ViewerWork lastCheck;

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

    /** The last time that JEI was asked about every item hidden by a pass, or {@code null}. */
    @Nullable
    ViewerWork lastCheck() {
        return lastCheck;
    }

    boolean isChecking() {
        return recipes.isChecking();
    }

    boolean isBusy() {
        return recipes.isBusy() || contents.values().stream().anyMatch(JeiContent::isBusy);
    }

    void apply(ClientStageView.Hidden next) {
        if (next.equals(applied)) {
            // Respawn sends everything again, and a stage may only lock travel.
            return;
        }
        if (clock == null) {
            clock = new ViewerWork.Clock();
        }
        clock.time(() -> {
            long started = System.nanoTime();
            HiddenChange change = HiddenChange.between(applied, next);
            recipes.follow(change);
            contents.values().forEach(content -> content.follow(change, next));
            slice(started);
        });
        applied = next;
        stopWhenDone();
    }

    /** One slice. Called at each client tick. */
    void work() {
        if (clock != null) {
            clock.time(() -> slice(System.nanoTime()));
            stopWhenDone();
        } else if (recipes.isChecking()) {
            if (checkClock == null) {
                checkClock = new ViewerWork.Clock();
            }
            checkClock.time(recipes::check);
            if (!recipes.isChecking()) {
                lastCheck = checkClock.stop();
                checkClock = null;
                log("JEI was asked about each locked item", lastCheck);
            }
        }
    }

    /** Steps until the budget is spent. At least one, so that slow work still comes to an end. */
    private void slice(long started) {
        long left = started + BUDGET_NANOS - System.nanoTime();
        do {
            step(left);
            left = started + BUDGET_NANOS - System.nanoTime();
        } while (left > 0 && isBusy());
    }

    private void step(long nanosLeft) {
        if (recipes.hasToPrepare()) {
            recipes.prepare();
            return;
        }
        if (recipes.hasIdsToHide()) {
            // Before the ingredients go: JEI itself leaves out some recipes of an ingredient that is gone.
            recipes.hideSomeIds();
            return;
        }
        JeiContent<?> content = firstBusy();
        if (content != null) {
            content.work(nanosLeft);
        } else {
            recipes.work(nanosLeft);
        }
    }

    @Nullable
    private JeiContent<?> firstBusy() {
        for (JeiContent<?> content : contents.values()) {
            if (content.isBusy()) {
                return content;
            }
        }
        return null;
    }

    private void stopWhenDone() {
        if (isBusy()) {
            return;
        }
        last = clock.stop();
        clock = null;
        log("JEI matches the locks", last);
    }

    private static void log(String what, ViewerWork work) {
        Chapters.LOGGER.debug("{}: {} ms of work, at most {} ms in one go, {} ms in all",
                what, work.workNanos() / 1_000_000L, work.longestNanos() / 1_000_000L, work.totalNanos() / 1_000_000L);
    }
}
