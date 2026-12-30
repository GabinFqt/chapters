package com.gabinx.chapters.stage;

import com.gabinx.chapters.api.extension.ExtraSlots;
import com.gabinx.chapters.api.extension.StageEffects;
import com.gabinx.chapters.api.extension.StageSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * What was plugged into the core, by the packages above it and by other mods. {@link EffectiveStages} holds the one thing
 * there can only be one of. Mods are constructed on several threads, and read on others.
 */
public final class Extensions {
    private static final List<ExtraSlots> SLOTS = new CopyOnWriteArrayList<>();
    private static final List<StageEffects> EFFECTS = new CopyOnWriteArrayList<>();
    private static final List<StageSource> SOURCES = new CopyOnWriteArrayList<>();
    /** Each gives the stages that it changed since it was last asked, or {@code null}. */
    private static final List<Supplier<StageManager.RuntimeStages>> SCRIPTS = new CopyOnWriteArrayList<>();
    /** Locks that another mod says do nothing. */
    private static final List<String> NOT_ENFORCED = new CopyOnWriteArrayList<>();
    private static volatile boolean closed;

    private static final StageEffects ALL_EFFECTS = new StageEffects() {
        @Override
        public void sendStages(ServerPlayer player) {
            EFFECTS.forEach(effects -> effects.sendStages(player));
        }

        @Override
        public void sendStageChange(ServerPlayer player, ResourceLocation stage, boolean added) {
            EFFECTS.forEach(effects -> effects.sendStageChange(player, stage, added));
        }

        @Override
        public void broadcastLocks() {
            EFFECTS.forEach(StageEffects::broadcastLocks);
        }

        @Override
        public void enforceLocks(ServerPlayer player) {
            EFFECTS.forEach(effects -> effects.enforceLocks(player));
        }
    };

    private Extensions() {
    }

    public static void add(ExtraSlots slots) {
        requireOpen();
        SLOTS.add(slots);
    }

    public static void add(StageEffects effects) {
        requireOpen();
        EFFECTS.add(effects);
    }

    public static void add(StageSource source) {
        requireOpen();
        SOURCES.add(source);
    }

    /** For scripts, which define stages one by one and with mistakes of their own to report. */
    public static void addScripts(Supplier<StageManager.RuntimeStages> scripts) {
        requireOpen();
        SCRIPTS.add(scripts);
    }

    /** At any time: a mod often only sees what is missing once the game has loaded. */
    public static void reportNotEnforced(String what) {
        NOT_ENFORCED.add(what);
    }

    public static List<String> notEnforced() {
        return NOT_ENFORCED;
    }

    public static List<ExtraSlots> slots() {
        return SLOTS;
    }

    static StageEffects effects() {
        return ALL_EFFECTS;
    }

    static List<StageSource> sources() {
        return SOURCES;
    }

    static List<Supplier<StageManager.RuntimeStages>> scripts() {
        return SCRIPTS;
    }

    /** Once every mod is constructed. An extension that comes later always fails, and not only sometimes. */
    public static void close() {
        closed = true;
    }

    static void requireOpen() {
        if (closed) {
            throw new IllegalStateException("Chapters: too late to register an extension, do it in the constructor of your mod");
        }
    }
}
