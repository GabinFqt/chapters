package com.gabinx.chapters.compat.emi;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentKind;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.registry.EmiRecipes;
import dev.emi.emi.registry.EmiStackList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.MapCloningRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the filters on EMI's real classes, without its screens. */
class EmiFilterTest {
    private static final EmiStack DIAMOND = EmiStack.of(Items.DIAMOND);
    private static final EmiStack STICK = EmiStack.of(Items.STICK);
    private static final EmiStack CRAFTING_TABLE = EmiStack.of(Items.CRAFTING_TABLE);

    private HiddenEmiContent hidden = HiddenEmiContent.NONE;

    @AfterEach
    void resetEmi() {
        EmiStackList.stacks = List.of();
        EmiRecipes.byWorkstation = new HashMap<>();
    }

    @Test
    void anItemLockLeavesAFluidWithTheSameIdVisible() {
        HiddenEmiContent items = new HiddenEmiContent(
                new ClientStageView.Hidden(Map.of(ContentKind.ITEM, Set.of(id("minecraft:water")), ContentKind.CHEMICAL, Set.of(id("minecraft:water")))),
                key -> false);
        HiddenEmiContent fluids = new HiddenEmiContent(
                new ClientStageView.Hidden(Map.of(ContentKind.FLUID, Set.of(id("minecraft:water")))), key -> false);

        assertFalse(items.hides(EmiStack.of(Fluids.WATER)));
        assertTrue(fluids.hides(EmiStack.of(Fluids.WATER)));
    }

    @Test
    void aChemicalIsHiddenOnlyWhenItsKeyIsAChemical() {
        ClientStageView.Hidden ids =
                new ClientStageView.Hidden(Map.of(ContentKind.CHEMICAL, Set.of(id("mekanism:hydrogen"))));
        EmiStack hydrogen = new OtherStack("hydrogen", id("mekanism:hydrogen"));

        assertTrue(new HiddenEmiContent(ids, key -> "hydrogen".equals(key)).hides(hydrogen));
        assertFalse(new HiddenEmiContent(ids, key -> false).hides(hydrogen));
    }

    @Test
    void aRecipeIsHiddenByAnyLockedOutput() {
        lockItem("minecraft:diamond");

        assertTrue(hidden.hides(new FakeRecipe(id("test:machine"), null, STICK, DIAMOND)));
        assertFalse(hidden.hides(new FakeRecipe(id("test:machine"), null, STICK)));
    }

    @Test
    void aLockedRecipeIdIsFoundBehindTheIdMadeUpForAJeiRecipe() {
        lockRecipe("test:alloy");
        ResourceLocation madeUp = ResourceLocation.fromNamespaceAndPath("jei", "/test/alloy");

        assertTrue(hidden.hides(new FakeRecipe(id("test:alloy"), null, STICK)));
        assertTrue(hidden.hides(new FakeRecipe(madeUp, id("test:alloy"), STICK)));
        assertFalse(hidden.hides(new FakeRecipe(madeUp, id("test:other"), STICK)));
        assertFalse(hidden.hides(new FakeRecipe(null, null, STICK)));
    }

    @Test
    void theRecipeManagerFollowsTheStagesAndStillFindsSavedRecipesById() {
        EmiRecipe diamond = new FakeRecipe(id("test:diamond"), null, DIAMOND);
        EmiRecipe stick = new FakeRecipe(id("test:stick"), null, STICK);
        EmiRecipeManager manager = new FilteredRecipeManager(new FakeManager(List.of(diamond, stick)), () -> hidden);

        lockItem("minecraft:diamond");
        assertEquals(List.of(stick), manager.getRecipes());
        assertEquals(List.of(stick), manager.getRecipesByInput(STICK));
        assertEquals(List.of(stick), manager.getRecipesByOutput(DIAMOND));
        assertEquals(List.of(CRAFTING_TABLE), manager.getWorkstations(null));
        assertSame(diamond, manager.getRecipe(id("test:diamond")));

        hidden = HiddenEmiContent.NONE;
        assertEquals(List.of(diamond, stick), manager.getRecipes());
        assertEquals(List.of(DIAMOND, CRAFTING_TABLE), manager.getWorkstations(null));
    }

    @Test
    void emiCanStillFillTheWorkstationMapWhileRecipesAreHidden() {
        EmiRecipe diamond = new FakeRecipe(id("test:diamond"), null, DIAMOND);
        EmiRecipe stick = new FakeRecipe(id("test:stick"), null, STICK);
        lockItem("minecraft:diamond");
        EmiInternals.filterWorkstations(() -> hidden);
        Map<EmiStack, List<EmiRecipe>> installed = EmiRecipes.byWorkstation;
        EmiInternals.filterWorkstations(() -> hidden);
        assertSame(installed, EmiRecipes.byWorkstation, "a second EMI load must not wrap the map again");

        // What EmiRecipes.Manager does, twice per load.
        EmiRecipes.byWorkstation.computeIfAbsent(CRAFTING_TABLE, s -> new ArrayList<>()).add(diamond);
        EmiRecipes.byWorkstation.computeIfAbsent(CRAFTING_TABLE, s -> new ArrayList<>()).add(stick);

        assertEquals(List.of(stick), EmiRecipes.byWorkstation.getOrDefault(CRAFTING_TABLE, List.of()));
        assertEquals(List.of(), EmiRecipes.byWorkstation.getOrDefault(STICK, List.of()));
        hidden = HiddenEmiContent.NONE;
        assertEquals(List.of(diamond, stick), EmiRecipes.byWorkstation.getOrDefault(CRAFTING_TABLE, List.of()));
    }

    /** Fails with the first EMI version that Chapters would have to reload at each stage change. */
    @Test
    void thisEmiHasEverythingTheFilterNeeds() {
        assertEquals(List.of(), EmiInternals.missing());
    }

    @Test
    void aListWithNothingHiddenInItIsNotCopied() {
        List<EmiStack> all = List.of(STICK, CRAFTING_TABLE);
        lockItem("minecraft:diamond");
        assertSame(all, hidden.visibleStacks(all));
    }

    @Test
    void aListThatEmiReplacedIsNotOverwritten() {
        List<EmiStack> old = List.of(DIAMOND, STICK);
        List<EmiStack> rebuilt = List.of(DIAMOND, STICK, CRAFTING_TABLE);
        lockItem("minecraft:diamond");

        EmiStackList.stacks = rebuilt;
        assertFalse(EmiInternals.replaceIndex(old, hidden.visibleStacks(old)));
        assertSame(rebuilt, EmiStackList.stacks);

        assertTrue(EmiInternals.replaceIndex(rebuilt, hidden.visibleStacks(rebuilt)));
        assertEquals(List.of(STICK, CRAFTING_TABLE), EmiStackList.stacks);
    }

    @Test
    void theRecipeManagerIsWrappedOnce() {
        EmiInternals.filterRecipes(() -> hidden);
        EmiRecipeManager wrapped = EmiRecipes.manager;
        assertNotNull(((FilteredRecipeManager) wrapped).full());

        EmiInternals.filterRecipes(() -> hidden);
        assertSame(wrapped, EmiRecipes.manager);
    }

    private void lockItem(String item) {
        hidden = new HiddenEmiContent(new ClientStageView.Hidden(Map.of(ContentKind.ITEM, Set.of(id(item)))), key -> false);
    }

    private void lockRecipe(String recipe) {
        hidden = new HiddenEmiContent(new ClientStageView.Hidden(Map.of(ContentKind.RECIPE, Set.of(id(recipe)))), key -> false);
    }

    /** Every query answers every recipe: only the filter is under test. */
    private record FakeManager(List<EmiRecipe> recipes) implements EmiRecipeManager {
        @Override
        public List<EmiRecipeCategory> getCategories() {
            return List.of();
        }

        @Override
        public List<EmiIngredient> getWorkstations(EmiRecipeCategory category) {
            return List.of(DIAMOND, CRAFTING_TABLE);
        }

        @Override
        public List<EmiRecipe> getRecipes() {
            return recipes;
        }

        @Override
        public List<EmiRecipe> getRecipes(EmiRecipeCategory category) {
            return recipes;
        }

        @Override
        public EmiRecipe getRecipe(ResourceLocation id) {
            return recipes.stream().filter(recipe -> id.equals(recipe.getId())).findFirst().orElse(null);
        }

        @Override
        public List<EmiRecipe> getRecipesByInput(EmiStack stack) {
            return recipes;
        }

        @Override
        public List<EmiRecipe> getRecipesByOutput(EmiStack stack) {
            return recipes;
        }
    }

    private static final class FakeRecipe implements EmiRecipe {
        private final ResourceLocation id;
        private final ResourceLocation backingId;
        private final List<EmiStack> outputs;

        private FakeRecipe(ResourceLocation id, ResourceLocation backingId, EmiStack... outputs) {
            this.id = id;
            this.backingId = backingId;
            this.outputs = List.of(outputs);
        }

        @Override
        public EmiRecipeCategory getCategory() {
            return null;
        }

        @Override
        public ResourceLocation getId() {
            return id;
        }

        @Override
        public RecipeHolder<?> getBackingRecipe() {
            return backingId == null ? null : new RecipeHolder<>(backingId, new MapCloningRecipe(CraftingBookCategory.MISC));
        }

        @Override
        public List<EmiIngredient> getInputs() {
            return List.of();
        }

        @Override
        public List<EmiStack> getOutputs() {
            return outputs;
        }

        @Override
        public int getDisplayWidth() {
            return 0;
        }

        @Override
        public int getDisplayHeight() {
            return 0;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
        }
    }

    /** A stack that is neither an item nor a fluid, like Mekanism's. */
    private static final class OtherStack extends EmiStack {
        private final Object key;
        private final ResourceLocation id;

        private OtherStack(Object key, ResourceLocation id) {
            this.key = key;
            this.id = id;
        }

        @Override
        public EmiStack copy() {
            return new OtherStack(key, id);
        }

        @Override
        public boolean isEmpty() {
            return false;
        }

        @Override
        public net.minecraft.core.component.DataComponentPatch getComponentChanges() {
            return net.minecraft.core.component.DataComponentPatch.EMPTY;
        }

        @Override
        public Object getKey() {
            return key;
        }

        @Override
        public ResourceLocation getId() {
            return id;
        }

        @Override
        public List<net.minecraft.network.chat.Component> getTooltipText() {
            return List.of();
        }

        @Override
        public net.minecraft.network.chat.Component getName() {
            return net.minecraft.network.chat.Component.empty();
        }

        @Override
        public void render(net.minecraft.client.gui.GuiGraphics draw, int x, int y, float delta, int flags) {
        }
    }
}
