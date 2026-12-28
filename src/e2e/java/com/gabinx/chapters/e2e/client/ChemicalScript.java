package com.gabinx.chapters.e2e.client;

import com.gabinx.chapters.compat.jei.ChaptersJeiModPlugin;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.registry.EmiStackList;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

import static com.gabinx.chapters.e2e.client.E2eClientHarness.check;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.command;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.settle;
import static com.gabinx.chapters.e2e.client.E2eClientHarness.until;

/**
 * The hidden / visible rows for Mekanism chemicals, with the stages of {@code src/e2emek}. Runs twice in CI: with JEI,
 * and with EMI. Everything else is in the scripts without Mekanism.
 */
final class ChemicalScript {
    private static final ResourceLocation HYDROGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen");
    /** Only in the {@code @mekanism} stage, which has hideInJei off. */
    private static final ResourceLocation OXYGEN = ResourceLocation.fromNamespaceAndPath("mekanism", "oxygen");
    /** Locked through the tag {@code #mekanism:dirty}. */
    private static final ResourceLocation DIRTY_IRON = ResourceLocation.fromNamespaceAndPath("mekanism", "dirty_iron");

    private ChemicalScript() {
    }

    /** One of the two recipe viewers. The classes of the other one are not on the classpath. */
    private interface Viewer {
        /** False while recipes of locked content are still being hidden. */
        boolean settled();

        boolean listed(ResourceLocation chemical);

        /** Some visible recipe has the chemical as an output. */
        boolean made(ResourceLocation chemical);
    }

    static void build(boolean emi) {
        Viewer viewer = emi ? new Emi() : new Jei();
        until("mek.settled", viewer::settled, "recipes of locked chemicals should be hidden soon after joining");
        check("mek.1", () -> !viewer.listed(HYDROGEN), "locked hydrogen should be hidden");
        check("mek.2", () -> !viewer.made(HYDROGEN), "recipes that make locked hydrogen should be hidden");
        check("mek.3", () -> !viewer.listed(DIRTY_IRON), "a chemical locked by its tag should be hidden");
        check("mek.4", () -> viewer.listed(OXYGEN), "a locked chemical with hideInJei off should be visible");

        command("chapters add @s chapters_mek:hydrogen");
        settle();
        check("mek.add.1", () -> viewer.listed(HYDROGEN), "hydrogen should appear with its stage");
        check("mek.add.2", () -> viewer.made(HYDROGEN), "recipes that make hydrogen should appear with its stage");
        check("mek.add.3", () -> !viewer.listed(DIRTY_IRON), "another stage's chemical should stay hidden");

        command("chapters remove @s chapters_mek:hydrogen");
        settle();
        until("mek.remove.settled", viewer::settled, "recipes of locked hydrogen should be hidden soon");
        check("mek.remove", () -> !viewer.listed(HYDROGEN) && !viewer.made(HYDROGEN), "hydrogen should hide again");
    }

    private static final class Jei implements Viewer {
        @Override
        public boolean settled() {
            return !ChaptersJeiModPlugin.hasPendingOutputs();
        }

        @Override
        public boolean listed(ResourceLocation chemical) {
            return runtime().getIngredientManager().getAllIngredients(type()).stream()
                    .anyMatch(stack -> chemical.equals(MekanismAPI.CHEMICAL_REGISTRY.getKey(stack.getChemical())));
        }

        @Override
        public boolean made(ResourceLocation chemical) {
            var recipes = runtime().getRecipeManager();
            var focus = runtime().getJeiHelpers().getFocusFactory().createFocus(
                    RecipeIngredientRole.OUTPUT, type(), new ChemicalStack(MekanismAPI.CHEMICAL_REGISTRY.get(chemical), 1000));
            return runtime().getJeiHelpers().getAllRecipeTypes()
                    .anyMatch(category -> recipes.createRecipeLookup(category).limitFocus(List.of(focus)).get().findAny().isPresent());
        }

        private static IJeiRuntime runtime() {
            return ChaptersJeiModPlugin.runtimeOrNull();
        }

        private static IIngredientType<ChemicalStack> type() {
            IIngredientType<ChemicalStack> type =
                    runtime().getIngredientManager().<ChemicalStack>getIngredientTypeChecked(ChemicalStack.class).orElse(null);
            if (type == null) {
                throw new IllegalStateException("Mekanism registered no chemicals in JEI");
            }
            return type;
        }
    }

    private static final class Emi implements Viewer {
        @Override
        public boolean settled() {
            return EmiProbes.ready();
        }

        @Override
        public boolean listed(ResourceLocation chemical) {
            return EmiStackList.filteredStacks.stream().anyMatch(stack -> is(stack, chemical));
        }

        @Override
        public boolean made(ResourceLocation chemical) {
            return EmiApi.getRecipeManager().getRecipes().stream()
                    .anyMatch(recipe -> recipe.getOutputs().stream().anyMatch(output -> is(output, chemical)));
        }

        /** By key as well: Mekanism also has a fluid called hydrogen. */
        private static boolean is(EmiStack stack, ResourceLocation chemical) {
            return MekanismAPI.CHEMICAL_REGISTRY.get(chemical).equals(stack.getKey());
        }
    }
}
