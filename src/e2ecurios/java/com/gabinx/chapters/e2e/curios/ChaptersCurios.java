package com.gabinx.chapters.e2e.curios;

import com.gabinx.chapters.e2e.gametest.DirectTest;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/** Dev-only mod loaded by the {@code curiosGameTestServer} run, the only one with Curios and Sophisticated Backpacks. */
@Mod(ChaptersCurios.MOD_ID)
public final class ChaptersCurios {
    public static final String MOD_ID = "chapters_curios";

    public ChaptersCurios(IEventBus modBus) {
        modBus.addListener(ChaptersCurios::registerInstances);
    }

    private static void registerInstances(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment =
                event.registerEnvironment(id("all"), new TestEnvironmentDefinition.AllOf(List.of()));
        register(event, environment, "slot_refuses", 40, CuriosGameTests::lockedItem_doesNotFitInASlot);
        register(event, environment, "slot_empties", 40, CuriosGameTests::wornLockedItem_isTakenOff);
        register(event, environment, "backpack_screen", 40, BackpackGameTests::backpack_isCheckedWhenAScreenCloses);
        register(event, environment, "backpack_worn", 40, BackpackGameTests::wornBackpack_isCheckedWhenAStageIsLost);
        register(event, environment, "backpack_pickup", 40, BackpackGameTests::pickupUpgrade_leavesALockedItem);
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
