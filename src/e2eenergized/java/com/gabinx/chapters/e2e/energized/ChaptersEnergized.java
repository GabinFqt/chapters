package com.gabinx.chapters.e2e.energized;

import com.gabinx.chapters.e2e.gametest.DirectTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/** Dev-only mod loaded by the {@code energizedGameTestServer} run, the only one with Energized Power. */
@Mod(ChaptersEnergized.MOD_ID)
public final class ChaptersEnergized {
    public static final String MOD_ID = "chapters_energized";

    public ChaptersEnergized(IEventBus modBus) {
        modBus.addListener(ChaptersEnergized::registerInstances);
    }

    private static void registerInstances(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment =
                event.registerEnvironment(id("all"), new TestEnvironmentDefinition.AllOf(List.of()));
        register(event, environment, "hooks", 40, MachineGameTests::everyHookFoundItsPlace);
        register(event, environment, "crusher", 600, MachineGameTests::crusher_followsTheStagesOfItsOwner);
        register(event, environment, "one_owner", 40, MachineGameTests::answerForOneOwner_staysWithTheirMachine);
        register(event, environment, "next_recipe", 40, MachineGameTests::lockedFirstRecipe_leavesTheNextOne);
        register(event, environment, "lookup_that_throws", 40, MachineGameTests::lookupThatThrows_leavesTheGateClosed);
        register(event, environment, "lookup_of_another_thread", 100, MachineGameTests::lookupOfAnotherThread_doesNotTouchTheTick);
        // Alone: it hears every tick of the level.
        Holder<TestEnvironmentDefinition<?>> after =
                event.registerEnvironment(id("after"), new TestEnvironmentDefinition.AllOf(List.of()));
        register(event, after, "lookup_after_the_machines", 60, MachineGameTests::lookupAfterTheMachines_hasNoOwner);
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
