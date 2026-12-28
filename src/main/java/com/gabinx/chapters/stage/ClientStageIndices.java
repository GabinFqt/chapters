package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentCatalog;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Set;

/**
 * Server-authoritative snapshot of the lock index, mirrored on the logical client.
 * Delegates storage to a shared {@link ClientStageView} used also by {@link ClientStageCache}.
 */
public final class ClientStageIndices {
    private ClientStageIndices() {
    }

    public static void replace(LockIndex next) {
        ClientStageMirror.VIEW.replaceIndex(next);
    }

    /** What the recipe viewer hides for the mirrored stages; see {@link ClientStageView#hidden}. */
    public static ClientStageView.Hidden hidden(ContentCatalog catalog) {
        return ClientStageMirror.VIEW.hidden(catalog);
    }

    /** See {@link LockIndex#stages(ContentKind)}. Empty for a kind that is not sent to clients. */
    public static Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind) {
        return ClientStageMirror.VIEW.index().stages(kind);
    }

    /** See {@link LockIndex#stages(ContentKind, Restriction)}. */
    public static Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind, Restriction flag) {
        return ClientStageMirror.VIEW.index().stages(kind, flag);
    }
}
