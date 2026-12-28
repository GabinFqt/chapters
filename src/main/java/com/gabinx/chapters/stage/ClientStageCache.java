package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.LockRules;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

public final class ClientStageCache {
    private ClientStageCache() {
    }

    public static synchronized void set(Set<ResourceLocation> stages) {
        ClientState.view().setStages(stages);
    }

    public static synchronized void add(ResourceLocation stage) {
        ClientState.view().addStage(stage);
    }

    public static synchronized void remove(ResourceLocation stage) {
        ClientState.view().removeStage(stage);
    }

    public static synchronized Set<ResourceLocation> snapshot() {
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
    public static Set<ResourceLocation> stagesToGain(Set<ResourceLocation> definingStages) {
        return ClientState.view().stagesToGain(definingStages);
    }

    /** Lock rule for the local player, without the copy {@link #snapshot} makes. */
    public static boolean isLocked(Set<ResourceLocation> definingStages) {
        return ClientState.view().isLocked(definingStages);
    }
}
