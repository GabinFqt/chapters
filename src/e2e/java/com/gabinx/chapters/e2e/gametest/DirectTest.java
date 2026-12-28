package com.gabinx.chapters.e2e.gametest;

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
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** In-memory test, in the empty structure of its own namespace. */
public final class DirectTest extends GameTestInstance {
    private final Identifier id;
    private final Body body;

    @FunctionalInterface
    public interface Body {
        void run(GameTestHelper helper) throws Exception;
    }

    private DirectTest(Identifier id, Body body, TestData<Holder<TestEnvironmentDefinition<?>>> info) {
        super(info);
        this.id = id;
        this.body = body;
    }

    public static void register(
            RegisterGameTestsEvent event,
            Holder<TestEnvironmentDefinition<?>> environment,
            Identifier id,
            int ticks,
            Body body
    ) {
        event.registerTest(id, new DirectTest(
                id, body, new TestData<>(environment, id.withPath("empty"), ticks, 0, true, Rotation.NONE)));
    }

    @Override
    public void run(GameTestHelper helper) {
        try {
            body.run(helper);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(id.toString(), e);
        }
    }

    /** Nothing encodes it, so this is only here to satisfy the type. */
    @Override
    public MapCodec<? extends GameTestInstance> codec() {
        throw new UnsupportedOperationException(id + " is not synced to clients");
    }

    @Override
    protected MutableComponent typeDescription() {
        return Component.literal(id.toString());
    }
}
