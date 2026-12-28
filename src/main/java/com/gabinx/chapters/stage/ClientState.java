package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ClientStageView;

/**
 * What the client knows about the server it is connected to: the stages of the local player and the locks. Read through
 * {@link ClientStageCache} and {@link ClientStageIndices}. Replaced as a whole when the client leaves, like
 * {@link ServerState} on the other side.
 */
final class ClientState {
    private static volatile ClientStageView view = new ClientStageView();

    private ClientState() {
    }

    static ClientStageView view() {
        return view;
    }

    static void drop() {
        view = new ClientStageView();
    }
}
