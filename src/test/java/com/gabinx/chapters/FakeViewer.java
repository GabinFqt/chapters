package com.gabinx.chapters;

import com.gabinx.chapters.logic.RecipeHider;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A recipe viewer that hides recipes by identity, like JEI, and counts what it is asked. */
public final class FakeViewer implements RecipeHider.Viewer<String, String, FakeViewer.FakeRecipe> {
    /** Two recipes with the same outputs are equal, and still two recipes. */
    public record FakeRecipe(List<String> outputs) {
    }

    private final Map<String, List<FakeRecipe>> recipes = new LinkedHashMap<>();
    private final Map<String, List<FakeRecipe>> byOutput = new HashMap<>();
    private final Map<FakeRecipe, String> types = new IdentityHashMap<>();
    private final Set<FakeRecipe> hidden = Collections.newSetFromMap(new IdentityHashMap<>());

    public boolean canReadOutputs = true;
    /** Kept by a real viewer from one start to the next. */
    public Set<String> completeLocks = new HashSet<>();
    public boolean mayHaveUnlistedRecipes = true;
    private int stepsBeforeCompleteLocks = 3;
    /** Locks that {@link #outputs} leaves out. */
    public final Set<String> notFoundByPass = new HashSet<>();
    public int lookups;
    public int passes;

    public FakeRecipe add(String type, String... outputs) {
        FakeRecipe recipe = addUnlisted(type, outputs);
        recipes.get(type).add(recipe);
        return recipe;
    }

    /** A recipe that is given only to somebody who asks for one of its outputs, and is not in its category. */
    public FakeRecipe addUnlisted(String type, String... outputs) {
        FakeRecipe recipe = new FakeRecipe(Arrays.asList(outputs));
        recipes.computeIfAbsent(type, key -> new ArrayList<>());
        types.put(recipe, type);
        for (String output : outputs) {
            byOutput.computeIfAbsent(output, key -> new ArrayList<>()).add(recipe);
        }
        return recipe;
    }

    /** What KubeJS or another plugin does. */
    public void hideByOther(FakeRecipe recipe) {
        hidden.add(recipe);
    }

    public boolean shows(FakeRecipe recipe) {
        return !hidden.contains(recipe);
    }

    public int hiddenCount() {
        return hidden.size();
    }

    @Override
    public boolean canReadOutputs() {
        return canReadOutputs;
    }

    @Override
    public List<String> types() {
        return List.copyOf(recipes.keySet());
    }

    @Override
    public List<FakeRecipe> recipes(String type) {
        return List.copyOf(recipes.get(type));
    }

    @Override
    public Collection<FakeRecipe> visibleRecipes(String type, List<FakeRecipe> asked) {
        return visible(asked);
    }

    private List<FakeRecipe> visible(List<FakeRecipe> all) {
        return all.stream().filter(this::shows).toList();
    }

    @Override
    public Collection<String> outputs(String type, FakeRecipe recipe) {
        return recipe.outputs().stream().filter(this::isFoundByPass).toList();
    }

    @Override
    public boolean isFoundByPass(String lock) {
        return !notFoundByPass.contains(lock);
    }

    @Override
    public void lookUp(String lock, RecipeHider.Finds<String, String, FakeRecipe> finds) {
        lookups++;
        for (FakeRecipe recipe : byOutput.getOrDefault(lock, List.of())) {
            finds.found(types.get(recipe), List.of(recipe), () -> visible(List.of(recipe)), found -> lock);
        }
    }

    @Override
    public void hide(String type, Collection<FakeRecipe> found) {
        hidden.addAll(found);
    }

    @Override
    public void show(String type, Collection<FakeRecipe> found) {
        found.forEach(hidden::remove);
    }

    @Override
    public void passDone() {
        passes++;
    }

    @Override
    public void lookUpUnlisted(String lock, RecipeHider.Finds<String, String, FakeRecipe> finds) {
        lookUp(lock, finds);
    }

    @Override
    public boolean mayHaveUnlistedRecipes() {
        return mayHaveUnlistedRecipes;
    }

    @Override
    public Set<String> completeLocks() {
        return stepsBeforeCompleteLocks-- > 0 ? null : completeLocks;
    }
}
