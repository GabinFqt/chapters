package com.gabinx.chapters;

import com.gabinx.chapters.FakeViewer.FakeRecipe;
import com.gabinx.chapters.logic.RecipeHider;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeHiderTest {
    private long now;
    private final FakeViewer viewer = new FakeViewer();
    /** The clock moves by one at each look, so a slice does {@code budget} steps. */
    private final RecipeHider<String, String, FakeRecipe> hider = new RecipeHider<>(viewer, 3, () -> now++);

    private int finish() {
        int slices = 0;
        while (hider.isBusy()) {
            hider.runSlice();
            slices++;
        }
        return slices;
    }

    /** Enough other recipes for one lock to be looked up rather than searched for in all of them. */
    private void addFreeRecipes() {
        for (int i = 0; i < 1_000; i++) {
            viewer.add("free", "free_" + i);
        }
    }

    @Test
    void oneLockIsLookedUpAndManyAreFoundInOnePass() {
        addFreeRecipes();
        FakeRecipe single = viewer.add("crafting", "single");
        hider.hide(List.of("single"));
        finish();
        assertFalse(viewer.shows(single));
        assertEquals(1, viewer.lookups);
        assertEquals(0, viewer.passes);

        List<String> many = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            many.add("free_" + i);
        }
        hider.hide(many);
        finish();
        assertEquals(501, viewer.hiddenCount());
        assertEquals(1, viewer.lookups, "no lookup for each of the 500");
        assertEquals(1, viewer.passes);
    }

    @Test
    void aViewerThatCannotTellTheOutputsIsAskedForEachLock() {
        viewer.canReadOutputs = false;
        FakeRecipe a = viewer.add("crafting", "a");
        FakeRecipe b = viewer.add("crafting", "b");
        hider.hide(List.of("a", "b"));
        finish();
        assertFalse(viewer.shows(a) || viewer.shows(b));
        assertEquals(2, viewer.lookups);
    }

    @Test
    void hidingAndShowingAreBothSpreadOverSlices() {
        List<String> locks = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            locks.add("item_" + i);
            viewer.add("crafting", "item_" + i);
        }
        hider.hide(locks);
        hider.runSlice();
        assertTrue(viewer.hiddenCount() < 100, "one slice should not do everything");
        assertTrue(finish() > 1);
        assertEquals(100, viewer.hiddenCount());

        hider.show(locks);
        hider.runSlice();
        assertTrue(viewer.hiddenCount() > 0, "one slice should not show everything");
        assertTrue(finish() > 1);
        assertEquals(0, viewer.hiddenCount());
    }

    @Test
    void aStepLongerThanTheBudgetStillComesToAnEnd() {
        RecipeHider<String, String, FakeRecipe> slow = new RecipeHider<>(viewer, 3, () -> now += 1_000);
        FakeRecipe recipe = viewer.add("crafting", "a");
        slow.hide(List.of("a"));
        for (int i = 0; i < 10 && slow.isBusy(); i++) {
            slow.runSlice();
        }
        assertFalse(slow.isBusy());
        assertFalse(viewer.shows(recipe));
    }

    @Test
    void aRecipeHiddenBySomebodyElseStaysHiddenAfterTheUnlock() {
        FakeRecipe others = viewer.add("crafting", "planks");
        FakeRecipe twin = viewer.add("crafting", "planks");
        viewer.hideByOther(others);
        hider.hide(List.of("planks"));
        finish();
        assertEquals(1, viewer.passes);
        assertFalse(viewer.shows(twin));
        hider.show(List.of("planks"));
        finish();
        assertTrue(viewer.shows(twin));
        assertFalse(viewer.shows(others));
    }

    /** An id lock and an output lock on one recipe, taken away in both orders. */
    @Test
    void aRecipeFoundAtOnceIsAlsoHeldByItsOutput() {
        FakeRecipe recipe = viewer.add("crafting", "a");
        for (String first : List.of("id", "a")) {
            hider.hideNow(List.of("id"), finds -> finds.found("crafting", List.of(recipe), () -> List.of(recipe), r -> "id"));
            assertFalse(viewer.shows(recipe), "no slice is needed");
            hider.hide(List.of("a"));
            finish();
            hider.show(List.of(first));
            finish();
            assertFalse(viewer.shows(recipe));
            hider.show(List.of("id", "a"));
            finish();
            assertTrue(viewer.shows(recipe));
        }
    }

    /**
     * The locks change at any moment, also in the middle of a pass or of an unlock. Whatever the order, the viewer ends
     * with the recipes of the last locks hidden, and nothing else.
     */
    @Test
    void anyOrderOfChangesEndsWithTheLastLocks() {
        for (int seed = 0; seed < 300; seed++) {
            Random random = new Random(seed);
            FakeViewer some = new FakeViewer();
            List<FakeRecipe> all = new ArrayList<>();
            Set<FakeRecipe> hiddenByOther = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
            for (int i = 0; i < 60; i++) {
                FakeRecipe recipe = some.add("type_" + i % 3, "item_" + random.nextInt(12), "item_" + random.nextInt(12));
                all.add(recipe);
                if (random.nextInt(10) == 0) {
                    some.hideByOther(recipe);
                    hiddenByOther.add(recipe);
                }
            }
            // Some seeds only look up, some mostly pass over everything.
            some.canReadOutputs = seed % 4 != 0;
            RecipeHider<String, String, FakeRecipe> changing = new RecipeHider<>(some, 1 + random.nextInt(8), () -> now++);
            Set<String> locked = new HashSet<>();
            for (int change = 0; change < 30; change++) {
                Set<String> hide = new HashSet<>();
                Set<String> show = new HashSet<>();
                for (int i = random.nextInt(10); i >= 0; i--) {
                    String lock = "item_" + random.nextInt(12);
                    if (hide.contains(lock) || show.contains(lock)) {
                        continue;
                    }
                    (locked.contains(lock) ? show : hide).add(lock);
                }
                locked.addAll(hide);
                locked.removeAll(show);
                changing.show(show);
                changing.hide(hide);
                for (int slice = random.nextInt(6); slice > 0; slice--) {
                    changing.runSlice();
                }
            }
            while (changing.isBusy()) {
                changing.runSlice();
            }
            for (FakeRecipe recipe : all) {
                boolean expected = !hiddenByOther.contains(recipe) && recipe.outputs().stream().noneMatch(locked::contains);
                assertEquals(expected, some.shows(recipe), "seed " + seed + ", " + recipe + ", locked " + locked);
            }
        }
    }
}
