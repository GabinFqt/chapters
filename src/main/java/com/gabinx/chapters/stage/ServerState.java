package com.gabinx.chapters.stage;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Everything the mod keeps in memory about one server. A game client opens several worlds in one run, and nothing of the
 * last one may count in the next: when a server stops, {@link #drop} lets go of this object, and there is no list of
 * things to empty.
 * <p>
 * A server's life starts before the server: its datapacks and scripts are read first. So the object is made by the first
 * who asks for it after the last one was dropped.
 * <p>
 * The classes above the core keep their own part in it, through {@link #part}. What belongs to the whole run of the game
 * stays in static fields: registries, constants, and what is plugged in while the mod is constructed.
 */
public final class ServerState {
    private static volatile ServerState current;

    private final StageManager stages = new StageManager();
    private final TickingMachine tickingMachine = new TickingMachine();
    private volatile Set<ResourceLocation> serverStages = Set.of();
    private final Map<Part<?>, Object> parts = new ConcurrentHashMap<>();

    private ServerState() {
    }

    public static ServerState current() {
        ServerState state = current;
        return state != null ? state : create();
    }

    /** For what runs on clients too, and must not make a state there: {@code null} when there is none. */
    @Nullable
    static ServerState currentOrNull() {
        return current;
    }

    private static synchronized ServerState create() {
        if (current == null) {
            current = new ServerState();
        }
        return current;
    }

    /** The server has stopped. */
    public static synchronized void drop() {
        current = null;
    }

    /** The stages and what they lock. */
    public StageManager stages() {
        return stages;
    }

    /** A field and not a {@link #part}: it is read for every block entity that ticks. */
    TickingMachine tickingMachine() {
        return tickingMachine;
    }

    /** See {@link ServerStages}. A field too: every lock check reads it. */
    Set<ResourceLocation> serverStages() {
        return serverStages;
    }

    void setServerStages(Set<ResourceLocation> stages) {
        serverStages = stages;
    }

    /** One object per server, made when it is first asked for. Keep the part in a constant. */
    public static <T> Part<T> part(Supplier<T> make) {
        return new Part<>(make, () -> current().parts);
    }

    /** Also what {@link ClientState} uses, for its connection. */
    public static final class Part<T> {
        private final Supplier<T> make;
        private final Supplier<Map<Part<?>, Object>> home;

        Part(Supplier<T> make, Supplier<Map<Part<?>, Object>> home) {
            this.make = make;
            this.home = home;
        }

        /** The one of the current server or connection. Do not keep it. */
        @SuppressWarnings("unchecked")
        public T get() {
            Map<Part<?>, Object> parts = home.get();
            Object value = parts.get(this);
            return (T) (value != null ? value : parts.computeIfAbsent(this, key -> make.get()));
        }
    }
}
