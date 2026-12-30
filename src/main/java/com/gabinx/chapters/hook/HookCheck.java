package com.gabinx.chapters.hook;

import net.neoforged.fml.loading.FMLEnvironment;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * Tells at startup which locks have no hook in the game. Every injector of the mod is optional, so another mod that
 * rewrites the same method costs one lock instead of the whole game; without this, nobody would know which.
 * <p>
 * The mixin plugin hands over each class it has changed, and {@link #reportMissing} looks for the calls to our
 * handlers in them once mod loading has gone far enough. Nothing runs after that.
 * <p>
 * Not in the mixin package, whose classes the game may not load, and free of any game class.
 */
public final class HookCheck {
    private static final Logger LOGGER = LoggerFactory.getLogger("chapters");

    /**
     * One injector: the method of the mixin, and the lock that does not work without it.
     *
     * @param display whether it only shows something to the player: see {@link Guards#display}
     */
    public record Hook(String handler, String lock, boolean display) {
        public Hook(String handler, String lock) {
            this(handler, lock, false);
        }
    }

    /** One mixin, the class it changes, and the mod that class comes from ({@code null} when it is always there). */
    public record HookedClass(String mixin, String target, String mod, List<Hook> hooks) {
        /** Such a class only exists on a client. */
        boolean isDisplay() {
            return !hooks.isEmpty() && hooks.stream().allMatch(Hook::display);
        }
    }

    /** Read once, when somebody asks. */
    private static final class Declared {
        private static final List<HookedClass> ALL = MixinHooks.read(HookCheck.class.getClassLoader());
    }

    /** Changed classes by the simple name of the mixin. MixinExtras may still work on them after the plugin is told. */
    private static final Map<String, ClassNode> APPLIED = new ConcurrentHashMap<>();

    private static volatile List<Hook> missingAtStartup = List.of();
    private static volatile List<String> notShown = List.of();

    private HookCheck() {
    }

    /** Every mixin of {@code chapters.mixins.json}, with the {@link Guards} of its injectors. */
    public static List<HookedClass> all() {
        return Declared.ALL;
    }

    /** The mod that a mixin is for, by its class name. {@code null} for the game itself. */
    public static String modOf(String mixinClassName) {
        return MixinHooks.modOf(mixinClassName);
    }

    /** From the mixin plugin, each time a mixin of the mod has been applied. */
    public static void applied(String mixinClassName, ClassNode target) {
        APPLIED.put(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1), target);
    }

    /** Loads the hooked classes, which applies their mixins, then writes one warning for each hook that is missing. */
    public static void reportMissing(Predicate<String> isModLoaded) {
        List<Hook> found = new ArrayList<>();
        Set<String> shown = new HashSet<>();
        Set<String> lost = new TreeSet<>();
        for (HookedClass hooked : all()) {
            if (hooked.mod() != null && !isModLoaded.test(hooked.mod())) {
                continue;
            }
            //? if <26 {
            if (hooked.isDisplay() && !FMLEnvironment.dist.isClient()) {
            //?} else {
            /*if (hooked.isDisplay() && !FMLEnvironment.getDist().isClient()) {
            *///?}
                continue;
            }
            load(hooked.target());
            List<Hook> missing = missing(hooked, APPLIED.remove(hooked.mixin()));
            for (Hook hook : hooked.hooks()) {
                if (hook.display()) {
                    (missing.contains(hook) ? lost : shown).add(hook.lock());
                }
            }
            for (Hook hook : missing) {
                if (hook.display()) {
                    continue;
                }
                LOGGER.warn(
                        "Lock not enforced: {}. {}.{} found no place in {}, which another mod probably changes",
                        hook.lock(), hooked.mixin(), hook.handler(), hooked.target());
                found.add(hook);
            }
        }
        missingAtStartup = List.copyOf(found);
        // Two of them may do the same for two versions of a mod: one is enough.
        lost.removeAll(shown);
        lost.forEach(what -> LOGGER.info("Not shown with this version of the mod: {}", what));
        notShown = List.copyOf(lost);
    }

    /** What {@link #reportMissing} found no place for among the hooks that only show something. No lock depends on it. */
    public static List<String> notShown() {
        return notShown;
    }

    /** Whether every hook of these mixins has its place in the game, once {@link #reportMissing} has looked. */
    public static boolean areInPlace(String... mixins) {
        for (String mixin : mixins) {
            HookedClass hooked = all().stream().filter(known -> known.mixin().equals(mixin)).findFirst().orElseThrow();
            if (hooked.hooks().stream().anyMatch(missingAtStartup::contains)) {
                return false;
            }
        }
        return true;
    }

    /** What {@link #reportMissing} warned about. */
    public static List<Hook> missingAtStartup() {
        return missingAtStartup;
    }

    private static void load(String className) {
        try {
            Class.forName(className, false, HookCheck.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            LOGGER.debug("{} does not exist", className);
        }
    }

    /** @param target the class after its mixins, {@code null} when ours was not applied at all */
    public static List<Hook> missing(HookedClass hooked, ClassNode target) {
        List<Hook> missing = new ArrayList<>();
        for (Hook hook : hooked.hooks()) {
            if (target == null || !isCalled(target, hook.handler())) {
                missing.add(hook);
            }
        }
        return missing;
    }

    /** Mixin merges a handler into the class whether it found a place for it or not: only a call to it counts. */
    private static boolean isCalled(ClassNode target, String handler) {
        for (MethodNode method : target.methods) {
            if (isNamed(method.name, handler)) {
                continue;
            }
            for (AbstractInsnNode instruction : method.instructions) {
                if (instruction instanceof MethodInsnNode call && isNamed(call.name, handler)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Mixin and MixinExtras put a prefix or an ending of their own around the name, always with a {@code $} between. */
    private static boolean isNamed(String method, String handler) {
        return ("$" + method + "$").contains("$" + handler + "$");
    }
}
