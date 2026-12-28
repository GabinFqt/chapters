package com.gabinx.chapters.compat.ftb;

import com.gabinx.chapters.stage.ClientStageCache;
import net.minecraft.resources.ResourceLocation;

import java.util.Set;

/**
 * What {@link ChaptersStageProvider} says on a client. A Stage Barrier of FTB Quests asks there, every few ticks, whether
 * to let the local player through. Free of FTB classes, so that a unit test can load it.
 */
public final class ClientStageAnswer {
    private ClientStageAnswer() {
    }

    /** @param isLocalPlayer a client only knows its own stages, so it answers "no" for everybody else */
    public static boolean has(boolean isLocalPlayer, ResourceLocation stage) {
        return isLocalPlayer && !ClientStageCache.isLocked(Set.of(stage));
    }
}
