package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.LockRules;
import net.minecraft.resources.Identifier;

import java.util.Set;

public final class ClientStageCache {
    private ClientStageCache() {
    }

    public static synchronized void set(Set<Identifier> stages) {
        ClientState.view().setStages(stages);
    }

    public static synchronized void add(Identifier stage) {
        ClientState.view().addStage(stage);
    }

    public static synchronized void remove(Identifier stage) {
        ClientState.view().removeStage(stage);
    }

    public static synchronized Set<Identifier> snapshot() {
        return ClientState.view().snapshotStages();
    }

    /**
     * Forgets the stages and the lock indices of the server the client leaves. The next one sends its own a moment
     * after the world shows, and until then nothing may be locked by the rules of the last one.
     */
    public static synchronized void forgetServer() {
        ClientState.drop();
    }

    /** What to tell the local player who meets content of these stages: see {@link LockRules#stagesToGain}. */
    public static Set<Identifier> stagesToGain(Set<Identifier> definingStages) {
        return ClientState.view().stagesToGain(definingStages);
    }

    /** Lock rule for the local player, without the copy {@link #snapshot} makes. */
    public static boolean isLocked(Set<Identifier> definingStages) {
        return ClientState.view().isLocked(definingStages);
    }
}
