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
    /** The clock moves by one at each look, so a slice does {@link #BUDGET} steps. */
    private static final int BUDGET = 3;
    private final RecipeHider<String, String, FakeRecipe> hider = new RecipeHider<>(viewer, () -> now++);

    private int finish() {
        int slices = 0;
        while (hider.isBusy()) {
            hider.runSlice(BUDGET);
            slices++;
        }
        return slices;
    }

    private static void slice(RecipeHider<?, ?, ?> hider, int budget, int checkBudget) {
        if (hider.isBusy()) {
            hider.runSlice(budget);
        } else {
            hider.runCheckSlice(checkBudget);
        }
    }

    private static void finishAll(RecipeHider<?, ?, ?> hider) {
        while (hider.isBusy() || hider.isChecking()) {
            slice(hider, BUDGET, 2);
        }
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
    void aLockThatAPassDoesNotFindIsLookedUpNextToIt() {
        viewer.notFoundByPass.add("variant");
        FakeRecipe variant = viewer.add("crafting", "variant");
        FakeRecipe item = viewer.add("crafting", "a");
        hider.hide(List.of("variant", "a"));
        finish();
        assertFalse(viewer.shows(variant) || viewer.shows(item));
        assertEquals(1, viewer.passes);
        assertEquals(1, viewer.lookups);
    }

    @Test
    void hidingAndShowingAreBothSpreadOverSlices() {
        List<String> locks = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            locks.add("item_" + i);
            viewer.add("crafting", "item_" + i);
        }
        hider.hide(locks);
        hider.runSlice(BUDGET);
        assertTrue(viewer.hiddenCount() < 100, "one slice should not do everything");
        assertTrue(finish() > 1);
        assertEquals(100, viewer.hiddenCount());

        hider.show(locks);
        hider.runSlice(BUDGET);
        assertTrue(viewer.hiddenCount() > 0, "one slice should not show everything");
        assertTrue(finish() > 1);
        assertEquals(0, viewer.hiddenCount());
    }

    @Test
    void aStepLongerThanTheBudgetStillComesToAnEnd() {
        RecipeHider<String, String, FakeRecipe> slow = new RecipeHider<>(viewer, () -> now += 1_000);
        FakeRecipe recipe = viewer.add("crafting", "a");
        slow.hide(List.of("a"));
        for (int i = 0; i < 10 && slow.isBusy(); i++) {
            slow.runSlice(BUDGET);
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

    @Test
    void aRecipeThatNoCategoryListsIsHiddenAfterThePass() {
        FakeRecipe listed = viewer.add("crafting", "a");
        FakeRecipe unlisted = viewer.addUnlisted("crafting", "a", "b");
        hider.hide(List.of("a"));
        finish();
        assertEquals(1, viewer.passes);
        assertFalse(viewer.shows(listed));
        assertTrue(viewer.shows(unlisted), "a pass cannot see it");
        assertTrue(hider.isChecking());

        finishAll(hider);
        assertFalse(viewer.shows(unlisted));
        hider.show(List.of("a"));
        finishAll(hider);
        assertTrue(viewer.shows(listed) && viewer.shows(unlisted));
    }

    @Test
    void nothingIsLookedUpWhenEveryRecipeIsListed() {
        viewer.mayHaveUnlistedRecipes = false;
        viewer.add("crafting", "a");
        hider.hide(List.of("a"));
        finish();
        assertFalse(hider.isChecking());
        assertEquals(1, viewer.hiddenCount());
    }

    @Test
    void anItemUnlockedBeforeItsCheckIsNotLookedUp() {
        viewer.add("crafting", "a");
        FakeRecipe unlisted = viewer.addUnlisted("crafting", "a");
        hider.hide(List.of("a"));
        finish();
        hider.show(List.of("a"));
        finishAll(hider);
        assertTrue(viewer.shows(unlisted));
        assertEquals(0, viewer.lookups);
    }

    /** The second login with the same recipes: only the items that have unlisted recipes are asked for. */
    @Test
    void theNextStartOnlyLooksUpWhatAPassMisses() {
        List<String> locks = List.of("a", "b", "c");
        hideAtLogin(viewer, locks);
        assertEquals(3, viewer.lookups);

        FakeViewer next = new FakeViewer();
        next.completeLocks = viewer.completeLocks;
        FakeRecipe unlisted = hideAtLogin(next, locks);
        assertEquals(1, next.lookups);
        assertFalse(next.shows(unlisted));
        assertEquals(4, next.hiddenCount());
    }

    private FakeRecipe hideAtLogin(FakeViewer started, List<String> locks) {
        locks.forEach(lock -> started.add("crafting", lock));
        FakeRecipe unlisted = started.addUnlisted("crafting", "b");
        RecipeHider<String, String, FakeRecipe> login = new RecipeHider<>(started, () -> now++);
        login.hide(locks);
        finishAll(login);
        return unlisted;
    }

    /**
     * The locks change at any moment, also in the middle of a pass, of its checks or of an unlock. Whatever the order,
     * the viewer ends with the recipes of the last locks hidden, listed or not, and nothing else. That is also what
     * looking up every lock gives, which is all that Chapters did before it had passes.
     */
    @Test
    void anyOrderOfChangesHidesTheSameRecipesAsLookingUpEveryLock() {
        int passes = 0;
        for (int seed = 0; seed < 300; seed++) {
            Changes withPasses = new Changes(seed, true);
            Changes lookupsOnly = new Changes(seed, false);
            assertEquals(lookupsOnly.visible(), withPasses.visible(), "seed " + seed);
            assertEquals(lookupsOnly.expected(), lookupsOnly.visible(), "seed " + seed);
            assertEquals(0, lookupsOnly.viewer.passes);
            passes += withPasses.viewer.passes;
            // Remembered for the next login, so a wrong one would leave a recipe visible there.
            for (String complete : withPasses.viewer.completeLocks) {
                assertTrue(withPasses.unlisted.stream().noneMatch(recipe -> recipe.outputs().contains(complete)), "seed " + seed);
            }
        }
        assertTrue(passes > 300, "the passes should be tested: " + passes);
    }

    /** The same random recipes and changes for the same seed. */
    private static final class Changes {
        private final FakeViewer viewer = new FakeViewer();
        private final List<FakeRecipe> recipes = new ArrayList<>();
        private final List<FakeRecipe> unlisted = new ArrayList<>();
        private final Set<Integer> hiddenByOther = new HashSet<>();
        private final Set<String> locked = new HashSet<>();
        private long now;

        private Changes(int seed, boolean canReadOutputs) {
            Random random = new Random(seed);
            viewer.canReadOutputs = canReadOutputs;
            if (seed % 3 == 0) {
                viewer.notFoundByPass.addAll(List.of("item_0", "item_1"));
            }
            for (int i = 0; i < 60; i++) {
                String type = "type_" + i % 3;
                String[] outputs = {"item_" + random.nextInt(12), "item_" + random.nextInt(12)};
                if (random.nextInt(15) == 0) {
                    recipes.add(viewer.addUnlisted(type, outputs));
                    unlisted.add(recipes.get(i));
                } else {
                    recipes.add(viewer.add(type, outputs));
                }
                if (random.nextInt(10) == 0) {
                    viewer.hideByOther(recipes.get(i));
                    hiddenByOther.add(i);
                }
            }
            int budget = 1 + random.nextInt(8);
            int checkBudget = 1 + random.nextInt(4);
            RecipeHider<String, String, FakeRecipe> hider = new RecipeHider<>(viewer, () -> now++);
            for (int change = 0; change < 30; change++) {
                Set<String> hide = new HashSet<>();
                Set<String> show = new HashSet<>();
                for (int i = random.nextInt(10); i >= 0; i--) {
                    String lock = "item_" + random.nextInt(12);
                    (locked.contains(lock) ? show : hide).add(lock);
                }
                locked.addAll(hide);
                locked.removeAll(show);
                hider.show(show);
                hider.hide(hide);
                for (int slice = random.nextInt(30); slice > 0; slice--) {
                    slice(hider, budget, checkBudget);
                }
            }
            finishAll(hider);
        }

        private List<Boolean> visible() {
            return recipes.stream().map(viewer::shows).toList();
        }

        private List<Boolean> expected() {
            List<Boolean> expected = new ArrayList<>();
            for (int i = 0; i < recipes.size(); i++) {
                expected.add(!hiddenByOther.contains(i) && recipes.get(i).outputs().stream().noneMatch(locked::contains));
            }
            return expected;
        }
    }
}
