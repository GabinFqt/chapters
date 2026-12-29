package com.gabinx.chapters.e2e.lithium;

import com.gabinx.chapters.e2e.gametest.DirectTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/** Dev-only mod loaded by the {@code lithiumGameTestServer} run, the only one with Lithium. */
@Mod(ChaptersLithium.MOD_ID)
public final class ChaptersLithium {
    public static final String MOD_ID = "chapters_lithium";

    public ChaptersLithium(IEventBus modBus) {
        modBus.addListener(ChaptersLithium::registerInstances);
    }

    private static void registerInstances(RegisterGameTestsEvent event) {
        // One environment for each kind of test: they change the options and the stages of the whole server.
        Holder<TestEnvironmentDefinition<?>> own = environment(event, "own");
        Holder<TestEnvironmentDefinition<?>> teams = environment(event, "teams");
        register(event, environment(event, "hooks"), "hooks", 40, SleepingStationGameTests::everyHookFoundItsPlace);
        register(event, own, "own_stage", 200, SleepingStationGameTests::stations_startWithTheStageOfTheirOwner);
        register(event, own, "own_stage_after_a_login", 200, SleepingStationGameTests::stations_startWhenTheirOwnerComesBackToAStage);
        register(event, teams, "team_stage", 200, SleepingStationGameTests::stations_startWithTheStageOfATeam);
        register(event, teams, "team_stage_while_away", 200, SleepingStationGameTests::stations_startWithTheStageOfATeamThatIsAway);
        register(event, environment(event, "others"), "stage_of_somebody_else", 200, SleepingStationGameTests::furnace_startsWithAStageThatItsOwnerDidNotGet);
        register(event, environment(event, "locks"), "lock_that_goes", 200, SleepingStationGameTests::furnace_startsWhenTheLockGoes);
    }

    private static Holder<TestEnvironmentDefinition<?>> environment(RegisterGameTestsEvent event, String name) {
        return event.registerEnvironment(id(name), new TestEnvironmentDefinition.AllOf(List.of()));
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
