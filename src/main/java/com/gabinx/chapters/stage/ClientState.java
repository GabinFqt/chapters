package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ClientStageView;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * What the client knows about the server it is connected to: the stages of the local player and the locks, read through
 * {@link ClientStageCache} and {@link ClientStageIndices}, and the parts that classes above the core keep with
 * {@link #part}. Replaced as a whole when the client leaves, like {@link ServerState} on the other side.
 */
public final class ClientState {
    private static volatile ClientState current = new ClientState();

    private final ClientStageView view = new ClientStageView();
    private final Map<ServerState.Part<?>, Object> parts = new ConcurrentHashMap<>();

    private ClientState() {
    }

    static ClientStageView view() {
        return current.view;
    }

    static void drop() {
        current = new ClientState();
    }

    /** One object per connection, made when it is first asked for. Keep the part in a constant. */
    public static <T> ServerState.Part<T> part(Supplier<T> make) {
        return new ServerState.Part<>(make, () -> current.parts);
    }
}
