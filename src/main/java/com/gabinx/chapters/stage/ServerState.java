package com.gabinx.chapters.stage;

import java.util.Map;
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
    private final Map<Part<?>, Object> parts = new ConcurrentHashMap<>();

    private ServerState() {
    }

    public static ServerState current() {
        ServerState state = current;
        return state != null ? state : create();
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

    /** One object per server, made when it is first asked for. Keep the part in a constant. */
    public static <T> Part<T> part(Supplier<T> make) {
        return new Part<>(make);
    }

    public static final class Part<T> {
        private final Supplier<T> make;

        private Part(Supplier<T> make) {
            this.make = make;
        }

        /** The one of the current server. Do not keep it. */
        @SuppressWarnings("unchecked")
        public T get() {
            Map<Part<?>, Object> parts = current().parts;
            Object value = parts.get(this);
            return (T) (value != null ? value : parts.computeIfAbsent(this, key -> make.get()));
        }
    }
}
