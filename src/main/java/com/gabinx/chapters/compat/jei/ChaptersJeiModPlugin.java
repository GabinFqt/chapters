package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.compat.RecipeViewerCompat;
import com.gabinx.chapters.compat.ViewerWork;
import com.gabinx.chapters.logic.ClientStageView;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The way in from JEI and from the rest of the mod. It holds the {@link JeiLocks} of the JEI runtime in use, and does
 * nothing while there is none: on the title screen, before JEI has started, or when EMI replaces JEI.
 * <p>
 * Loaded only when JEI is installed.
 */
@JeiPlugin
public final class ChaptersJeiModPlugin implements IModPlugin {
    @Nullable
    private static JeiLocks current;

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "chapters_main");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        use(new JeiLocks(runtime));
        // The stages and the locks may have come before JEI was ready.
        RecipeViewerCompat.refresh();
    }

    @Override
    public void onRuntimeUnavailable() {
        use(null);
    }

    private static synchronized void use(@Nullable JeiLocks next) {
        current = next;
    }

    public static synchronized void onLockedContentChanged(ClientStageView.Hidden next) {
        if (current != null) {
            current.apply(next);
        }
    }

    public static synchronized void onClientTick(ClientTickEvent.Post event) {
        if (current != null) {
            current.work();
        }
    }

    /** True while JEI does not match the locks yet: the rest follows, a slice per client tick. */
    public static synchronized boolean hasPendingOutputs() {
        return current != null && current.isBusy();
    }

    /** The last change of the locks that this JEI fully shows, or {@code null}. For the client harness. */
    @Nullable
    public static synchronized ViewerWork lastWork() {
        return current == null ? null : current.lastWork();
    }

    /** True while recipes that no JEI category lists may still have to be hidden. Slower, and nobody waits for it. */
    public static synchronized boolean hasPendingChecks() {
        return current != null && current.isChecking();
    }

    /** The last time these checks came to an end, or {@code null}. For the client harness. */
    @Nullable
    public static synchronized ViewerWork lastCheck() {
        return current == null ? null : current.lastCheck();
    }

    /** {@code null} while JEI is not running. */
    @Nullable
    public static synchronized IJeiRuntime runtimeOrNull() {
        return current == null ? null : current.runtime();
    }
}
