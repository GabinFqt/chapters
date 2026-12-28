package com.gabinx.chapters.logic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/**
 * Hides the recipes of locked content in a recipe viewer, and shows them again, a slice of work at a time.
 * <p>
 * There are two ways to find the recipes that output something. {@link Viewer#lookUp} asks for one lock: exact, and
 * right for the few locks of a normal stage change, but thousands of them take seconds. A pass reads the outputs of
 * every recipe once, whatever the number of locks. {@link #worthAPass} picks the cheaper one.
 * <p>
 * A viewer may know recipes that it leaves out of its categories and only gives when asked for their output. A pass
 * cannot see them, so where {@link Viewer#mayHaveUnlistedRecipes} says so, each lock of a pass is looked up afterwards,
 * when there is nothing else to do. A lock for which this finds nothing new is remembered: see
 * {@link Viewer#completeLocks}.
 * <p>
 * {@code L} is a lock, {@code T} a recipe category and {@code R} a recipe. Locks and categories are used as hash keys,
 * recipes are compared by identity like the viewer does: two of them may share an id. Not thread safe.
 */
public final class RecipeHider<L, T, R> {
    /**
     * What one lookup costs, counted in recipes read by a pass. The first pass often has to build the layout of a
     * recipe to know its outputs. The next ones find them in the viewer's memory.
     */
    private static final int RECIPES_PER_LOOKUP_FIRST = 10;
    private static final int RECIPES_PER_LOOKUP_LATER = 100;

    /** The recipe viewer. */
    public interface Viewer<L, T, R> {
        /** False when this viewer cannot tell the outputs of a recipe: then every lock is looked up. */
        boolean canReadOutputs();

        List<T> types();

        /** Every recipe of the category, hidden ones too. */
        List<R> recipes(T type);

        /**
         * The recipes of the category that a player can see now.
         *
         * @param asked the recipes that matter, in the order of {@link #recipes}. Any other may be left out
         */
        Collection<R> visibleRecipes(T type, List<R> asked);

        /** The locks that would hide this recipe because of what it outputs. */
        Collection<L> outputs(T type, R recipe);

        /** Reports the recipes that output the content of this lock, hidden ones too. */
        void lookUp(L lock, Finds<L, T, R> finds);

        void hide(T type, Collection<R> recipes);

        void show(T type, Collection<R> recipes);

        /** False for a lock that {@link #outputs} never names: it is always looked up. */
        boolean isFoundByPass(L lock);

        /** Every recipe has been read once. */
        void passDone();

        /** False when every recipe is in the list of its category, so that a pass misses none. */
        boolean mayHaveUnlistedRecipes();

        /** Like {@link #lookUp}, and may leave out the recipes that are in the list of their category. */
        void lookUpUnlisted(L lock, Finds<L, T, R> finds);

        /**
         * The locks whose recipes a pass is known to find all, for the recipes that the viewer has now. The hider adds
         * those it learns. {@code null} while the viewer still works out whether what it knew is true for these recipes:
         * it does one small step at each call.
         */
        Set<L> completeLocks();
    }

    /** Receives recipes that some locks must hide. */
    public interface Finds<L, T, R> {
        /**
         * @param recipes hidden ones too: a recipe that is already hidden for one lock needs the others on record
         * @param visible those of {@code recipes} that a player can see now, asked only when it matters
         */
        void found(T type, List<? extends R> recipes, Supplier<? extends Collection<? extends R>> visible,
                Function<? super R, L> lockOf);
    }

    private final Viewer<L, T, R> viewer;
    private final LongSupplier clock;

    /** Every recipe Chapters hides, and why. Nothing else may be shown again. */
    private final RecipeHideLedger<L, Entry<T, R>> ledger = new RecipeHideLedger<>();
    /** The locks that hide something now. The queues below bring the viewer there. */
    private final Set<L> hidden = new HashSet<>();
    private final Set<L> toShow = new LinkedHashSet<>();
    private final Set<L> toHide = new LinkedHashSet<>();
    /** The same for the locks that a pass does not find. */
    private final Set<L> toLookUp = new LinkedHashSet<>();
    /** Hidden by a pass, and not looked up yet. */
    private final Set<L> toCheck = new LinkedHashSet<>();
    /** Locked again before their recipes were shown: what a lookup finds for them is not news, and proves nothing. */
    private final Set<L> neverReleased = new HashSet<>();
    /** Told to the viewer at the end of a slice, once for all. */
    private final Map<T, Set<R>> freed = new LinkedHashMap<>();
    private final Map<T, Set<R>> held = new LinkedHashMap<>();

    private Pass pass;
    private boolean passedOnce;
    private int recipeCount = -1;
    /** See {@link Viewer#completeLocks}. */
    private Set<L> complete;

    public RecipeHider(Viewer<L, T, R> viewer, LongSupplier clock) {
        this.viewer = viewer;
        this.clock = clock;
    }

    /** These locks are gone. Their recipes come back over the next slices, unless another lock holds them. */
    public void show(Collection<L> locks) {
        for (L lock : locks) {
            hidden.remove(lock);
            toHide.remove(lock);
            toLookUp.remove(lock);
            toCheck.remove(lock);
            toShow.add(lock);
        }
    }

    /** These locks are new. The recipes that output their content are hidden over the next slices. */
    public void hide(Collection<L> locks) {
        for (L lock : locks) {
            want(lock);
            (viewer.isFoundByPass(lock) ? toHide : toLookUp).add(lock);
            if (ledger.knows(lock)) {
                neverReleased.add(lock);
            } else {
                neverReleased.remove(lock);
            }
        }
    }

    /** These locks are new, and {@code finder} knows their recipes at once. */
    public void hideNow(Collection<L> locks, Consumer<Finds<L, T, R>> finder) {
        locks.forEach(this::want);
        finder.accept(this::hold);
        flushHeld();
    }

    private void want(L lock) {
        hidden.add(lock);
        toShow.remove(lock);
    }

    /** True while the categories of the viewer do not match the locks yet. */
    public boolean isBusy() {
        return pass != null || !toShow.isEmpty() || !toHide.isEmpty() || !toLookUp.isEmpty();
    }

    /** True while recipes that no category lists may still have to be hidden. */
    public boolean isChecking() {
        return !toCheck.isEmpty();
    }

    /** Works until the budget is spent. At least one step, so that slow work still comes to an end. */
    public void runSlice(long budgetNanos) {
        if (isBusy()) {
            runSlice(budgetNanos, this::isBusy, this::step);
        }
    }

    /** The same for the lookups after a pass, once {@link #isBusy} is over. They can wait. */
    public void runCheckSlice(long budgetNanos) {
        if (!isBusy() && isChecking()) {
            runSlice(budgetNanos, this::isChecking, this::check);
        }
    }

    private void runSlice(long budget, BooleanSupplier hasMore, Runnable step) {
        long started = clock.getAsLong();
        do {
            step.run();
        } while (hasMore.getAsBoolean() && clock.getAsLong() - started < budget);
        flushFreed();
        flushHeld();
    }

    private void check() {
        if (complete == null) {
            complete = viewer.completeLocks();
            return;
        }
        L lock = poll(toCheck);
        if (complete.contains(lock)) {
            return;
        }
        boolean[] foundMore = new boolean[1];
        viewer.lookUpUnlisted(lock, (type, recipes, visible, lockOf) -> {
            for (R recipe : recipes) {
                foundMore[0] |= !ledger.holds(lock, new Entry<>(type, recipe));
            }
            hold(type, recipes, visible, lockOf);
        });
        if (!foundMore[0] && !neverReleased.contains(lock)) {
            complete.add(lock);
        }
    }

    private void step() {
        if (!toShow.isEmpty()) {
            for (Entry<T, R> free : ledger.release(List.of(poll(toShow)))) {
                add(freed, free.type, free.recipe);
            }
            return;
        }
        // Before anything is hidden: a freed recipe that the viewer still hides would look hidden by somebody else.
        flushFreed();
        if (pass != null) {
            pass.step();
        } else if (worthAPass()) {
            // It meets the recipes of every lock, those that wait included.
            if (viewer.mayHaveUnlistedRecipes()) {
                toCheck.addAll(toHide);
            }
            toHide.clear();
            pass = new Pass(viewer.types().iterator());
        } else {
            L lock = poll(toHide.isEmpty() ? toLookUp : toHide);
            viewer.lookUp(lock, this::hold);
        }
    }

    private boolean worthAPass() {
        if (toHide.isEmpty() || !viewer.canReadOutputs()) {
            return false;
        }
        if (recipeCount < 0) {
            recipeCount = 0;
            for (T type : viewer.types()) {
                recipeCount += viewer.recipes(type).size();
            }
        }
        long perLookup = passedOnce ? RECIPES_PER_LOOKUP_LATER : RECIPES_PER_LOOKUP_FIRST;
        return toHide.size() * perLookup > recipeCount;
    }

    /**
     * Records the recipes in the ledger and notes those that must be hidden now. One that is hidden and not in the
     * ledger was hidden by somebody else (KubeJS, another plugin): it is left alone, now and on unlock.
     */
    private void hold(T type, List<? extends R> recipes, Supplier<? extends Collection<? extends R>> visible,
            Function<? super R, L> lockOf) {
        Set<R> seen = null;
        for (R recipe : recipes) {
            Entry<T, R> entry = new Entry<>(type, recipe);
            if (!ledger.holds(entry)) {
                if (seen == null) {
                    seen = identitySet();
                    seen.addAll(visible.get());
                }
                if (!seen.contains(recipe)) {
                    continue;
                }
            }
            hold(lockOf.apply(recipe), entry);
        }
    }

    private void hold(L lock, Entry<T, R> entry) {
        if (ledger.hold(lock, entry)) {
            add(held, entry.type, entry.recipe);
        }
    }

    private void flushFreed() {
        if (freed.isEmpty()) {
            return;
        }
        freed.forEach(viewer::show);
        freed.clear();
    }

    private void flushHeld() {
        held.forEach(viewer::hide);
        held.clear();
    }

    /**
     * Reads the outputs of every recipe, one recipe per step. At the end of a category it asks once which of the recipes
     * to hide are visible: that can be slow for a viewer.
     */
    private final class Pass {
        private final Iterator<T> types;
        private Iterator<R> recipes = Collections.emptyIterator();
        private T type;
        /** Recipes of the category that make locked content and that no lock holds yet, with this content. */
        private final Map<Entry<T, R>, List<L>> found = new LinkedHashMap<>();

        private Pass(Iterator<T> types) {
            this.types = types;
        }

        private void step() {
            if (recipes.hasNext()) {
                read(recipes.next());
            } else if (!found.isEmpty()) {
                holdFound();
            } else if (types.hasNext()) {
                type = types.next();
                recipes = viewer.recipes(type).iterator();
            } else {
                pass = null;
                passedOnce = true;
                viewer.passDone();
            }
        }

        private void read(R recipe) {
            List<L> locks = null;
            for (L lock : viewer.outputs(type, recipe)) {
                if (hidden.contains(lock)) {
                    if (locks == null) {
                        locks = new ArrayList<>(1);
                    }
                    locks.add(lock);
                }
            }
            if (locks == null) {
                return;
            }
            Entry<T, R> entry = new Entry<>(type, recipe);
            if (ledger.holds(entry)) {
                hold(locks, entry);
            } else {
                found.put(entry, locks);
            }
        }

        private void holdFound() {
            Set<R> visible = identitySet();
            visible.addAll(viewer.visibleRecipes(type, found.keySet().stream().map(Entry::recipe).toList()));
            found.forEach((entry, locks) -> {
                if (visible.contains(entry.recipe)) {
                    hold(locks, entry);
                }
            });
            found.clear();
        }

        /** Asks each lock again: a stage may have come since the recipe was read. */
        private void hold(List<L> locks, Entry<T, R> entry) {
            for (L lock : locks) {
                if (hidden.contains(lock)) {
                    RecipeHider.this.hold(lock, entry);
                }
            }
        }
    }

    private static <E> E poll(Set<E> waiting) {
        Iterator<E> entries = waiting.iterator();
        E entry = entries.next();
        entries.remove();
        return entry;
    }

    private static <T, R> void add(Map<T, Set<R>> batch, T type, R recipe) {
        batch.computeIfAbsent(type, key -> identitySet()).add(recipe);
    }

    /** JEI's unhide tests every hidden recipe against the collection it is given, so that one must be a fast set. */
    private static <E> Set<E> identitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    /** A recipe of one category. */
    private record Entry<T, R>(T type, R recipe) {
        @Override
        public boolean equals(Object obj) {
            return obj instanceof Entry<?, ?> other && recipe == other.recipe && type.equals(other.type);
        }

        @Override
        public int hashCode() {
            return 31 * type.hashCode() + System.identityHashCode(recipe);
        }
    }
}
