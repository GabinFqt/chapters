package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ClientStageView;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

public final class ClientStageCache {
    private ClientStageCache() {
    }

    public static synchronized void set(Set<ResourceLocation> stages) {
        ClientStageMirror.VIEW.setStages(stages);
    }

    public static synchronized void add(ResourceLocation stage) {
        ClientStageMirror.VIEW.addStage(stage);
    }

    public static synchronized void remove(ResourceLocation stage) {
        ClientStageMirror.VIEW.removeStage(stage);
    }

    public static synchronized Set<ResourceLocation> snapshot() {
        return ClientStageMirror.VIEW.snapshotStages();
    }

    /**
     * Forgets the stages and the lock indices of the server the client leaves. The next one sends its own a moment
     * after the world shows, and until then nothing may be locked by the rules of the last one.
     */
    public static synchronized void forgetServer() {
        ClientStageMirror.VIEW = new ClientStageView();
    }

    /** Lock rule for the local player, without the copy {@link #snapshot} makes. */
    public static boolean isLocked(Set<ResourceLocation> definingStages) {
        return ClientStageMirror.VIEW.isLocked(definingStages);
    }
}
