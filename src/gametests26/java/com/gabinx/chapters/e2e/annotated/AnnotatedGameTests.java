package com.gabinx.chapters.e2e.annotated;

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
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import org.objectweb.asm.Type;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Minecraft 26 registers tests as instances, and no longer finds them by an annotation. This finds every
 * {@link GameTestHolder} of the loaded mods, as NeoForge did, and registers one instance for each {@link GameTest}.
 */
public final class AnnotatedGameTests {
    private AnnotatedGameTests() {
    }

    public static void register(RegisterGameTestsEvent event) {
        // The integrated server sends this registry to its client at login. These instances have no codec, so with them a
        // client would wait on "Loading terrain..." for ever.
        if (!Boolean.getBoolean("chapters.gametests")) {
            return;
        }
        Map<Identifier, Holder<TestEnvironmentDefinition<?>>> batches = new HashMap<>();
        for (Class<?> holder : holders()) {
            String namespace = holder.getAnnotation(GameTestHolder.class).value();
            for (Method method : holder.getDeclaredMethods()) {
                GameTest test = method.getAnnotation(GameTest.class);
                if (test == null) {
                    continue;
                }
                Holder<TestEnvironmentDefinition<?>> batch = batches.computeIfAbsent(
                        Identifier.fromNamespaceAndPath(namespace, test.batch().toLowerCase(Locale.ROOT)),
                        id -> event.registerEnvironment(id, new TestEnvironmentDefinition.AllOf(List.of())));
                Identifier id = Identifier.fromNamespaceAndPath(
                        namespace, (holder.getSimpleName() + "." + method.getName()).toLowerCase(Locale.ROOT));
                event.registerTest(id, new Instance(id, method, new TestData<>(
                        batch, id.withPath(test.template()), test.timeoutTicks(), 0, true, Rotation.NONE)));
            }
        }
    }

    private static List<Class<?>> holders() {
        Type annotation = Type.getType(GameTestHolder.class);
        return ModList.get().getAllScanData().stream()
                .flatMap(scan -> scan.getAnnotations().stream())
                .filter(found -> annotation.equals(found.annotationType()))
                .map(found -> found.clazz().getClassName())
                .distinct()
                .<Class<?>>map(AnnotatedGameTests::load)
                .sorted(Comparator.comparing(Class::getName))
                .toList();
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(name, e);
        }
    }

    private static final class Instance extends GameTestInstance {
        private final Identifier id;
        private final Method test;

        private Instance(Identifier id, Method test, TestData<Holder<TestEnvironmentDefinition<?>>> info) {
            super(info);
            this.id = id;
            this.test = test;
        }

        @Override
        public void run(GameTestHelper helper) {
            try {
                test.invoke(null, helper);
            } catch (InvocationTargetException e) {
                switch (e.getCause()) {
                    case RuntimeException failure -> throw failure;
                    case Error error -> throw error;
                    default -> throw new IllegalStateException(id.toString(), e.getCause());
                }
            } catch (IllegalAccessException e) {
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
}
