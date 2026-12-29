package com.gabinx.chapters.e2e.bare;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

import java.util.List;

/** Dev-only mod loaded by the {@code bareGameTestServer} run. 26.1 registers tests as instances, not annotations. */
@Mod(ChaptersBare.MOD_ID)
public final class ChaptersBare {
    public static final String MOD_ID = "chapters_bare";

    public ChaptersBare(IEventBus modBus) {
        modBus.addListener(ChaptersBare::registerInstances);
    }

    private static void registerInstances(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment =
                event.registerEnvironment(id("bare"), new TestEnvironmentDefinition.AllOf(List.of()));
        instance(event, environment, "tags_from_first_start", BareGameTests::tags_lockFromFirstStart);
        instance(event, environment, "bad_stage_file", BareGameTests::badStageFile_isSkippedAlone);
        instance(event, environment, "broken_file_told_once", BareGameTests::brokenFile_isToldOnceTheServerRuns);
        instance(event, environment, "problems_command", BareGameTests::problemsCommand_tellsWhatTheLoadFound);
    }

    @FunctionalInterface
    private interface Test {
        void run(GameTestHelper helper) throws Exception;
    }

    private static void instance(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> environment,
            String path,
            Test function
    ) {
        event.registerTest(
                id(path),
                new DirectTest(path, function, new TestData<>(environment, id("empty"), 40, 0, true, Rotation.NONE)));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    /** In-memory test. Nothing encodes it, so the codec is only here to satisfy the type. */
    private static final class DirectTest extends GameTestInstance {
        private final String name;
        private final Test function;

        private DirectTest(
                String name, Test function, TestData<Holder<TestEnvironmentDefinition<?>>> info) {
            super(info);
            this.name = name;
            this.function = function;
        }

        @Override
        public void run(GameTestHelper helper) {
            try {
                function.run(helper);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public MapCodec<? extends GameTestInstance> codec() {
            throw new UnsupportedOperationException(name + " is not synced to clients");
        }

        @Override
        protected MutableComponent typeDescription() {
            return Component.literal(name);
        }
    }
}
