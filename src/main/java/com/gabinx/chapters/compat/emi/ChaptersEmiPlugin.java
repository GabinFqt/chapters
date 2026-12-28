package com.gabinx.chapters.compat.emi;

import com.gabinx.chapters.hook.InstalledMods;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiInitRegistry;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;

/**
 * Loaded only when EMI scans for {@link EmiEntrypoint}.
 * <p>
 * With JEI installed too, EMI replaces JEI's screens and skips the JEI plugin of every mod that has an EMI plugin, so
 * {@code ChaptersJeiModPlugin} gets no runtime and stays idle. EMI reads JEI's whole content and hides it once, here.
 */
@EmiEntrypoint
public final class ChaptersEmiPlugin implements EmiPlugin {
    @Override
    public void initialize(EmiInitRegistry registry) {
        if (InstalledMods.isUsable("emi")) {
            ChaptersEmiView.onEmiLoading();
        }
    }

    @Override
    public void register(EmiRegistry registry) {
        if (!InstalledMods.isUsable("emi")) {
            return;
        }
        // EMI must know everything for the filter in ChaptersEmiView to bring it back, so these only act without it.
        registry.removeEmiStacks(stack -> ChaptersEmiView.fullReload() && ChaptersEmiView.hidden().hides(stack));
        registry.removeRecipes(recipe -> ChaptersEmiView.fullReload() && ChaptersEmiView.hidden().hides(recipe));
    }
}
