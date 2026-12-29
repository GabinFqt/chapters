package com.gabinx.chapters.e2e.ae2;

import com.gabinx.chapters.e2e.gametest.DirectTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/** Dev-only mod loaded by the {@code ae2GameTestServer} run, the only one with AE2. */
@Mod(ChaptersAe2.MOD_ID)
public final class ChaptersAe2 {
    public static final String MOD_ID = "chapters_ae2";

    public ChaptersAe2(IEventBus modBus) {
        modBus.addListener(ChaptersAe2::registerInstances);
    }

    private static void registerInstances(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment =
                event.registerEnvironment(id("all"), new TestEnvironmentDefinition.AllOf(List.of()));
        register(event, environment, "hooks", 40, Ae2GameTests::everyHookFoundItsPlace);
        register(event, environment, "terminal", 200, Ae2GameTests::terminal_refusesALockedRecipeAndKeepsTheIngredients);
        register(event, environment, "inscriber", 400, Ae2GameTests::inscriber_followsTheStagesOfItsOwner);
        register(event, environment, "transform_report", 40, Ae2GameTests::lockedTransformRecipes_areReported);
        register(event, environment, "autocrafting_plan", 600, Ae2AutocraftingGameTests::network_doesNotPlanALockedRecipe);
        register(event, environment, "autocrafting_assembler", 600, Ae2AutocraftingGameTests::assembler_refusesWhatItsOwnerMayNotCraft);
        register(event, environment, "autocrafting_own_pattern", 400, Ae2AutocraftingGameTests::assembler_withItsOwnPattern_waitsForTheStage);
        register(event, environment, "autocrafting_encoding", 200, Ae2AutocraftingGameTests::encodingTerminal_writesNoLockedPattern);
        // Alone: it measures time.
        Holder<TestEnvironmentDefinition<?>> perf =
                event.registerEnvironment(id("perf"), new TestEnvironmentDefinition.AllOf(List.of()));
        register(event, perf, "many_providers", 600, Ae2PerfGameTests::manyProviders_areCheapWhenStagesChange);
    }

    private static void register(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> environment,
            String path,
            int ticks,
            DirectTest.Body body
    ) {
        DirectTest.register(event, environment, id(path), ticks, body);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
