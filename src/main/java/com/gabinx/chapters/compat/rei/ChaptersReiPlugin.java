package com.gabinx.chapters.compat.rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.plugins.PluginManager;
import me.shedaniel.rei.api.common.registry.ReloadStage;
import me.shedaniel.rei.forge.REIPluginClient;

/**
 * Loaded only when REI scans for {@link REIPluginClient}.
 * <p>
 * REI loads in two stages, on its own thread: the entries, then the recipes. It makes some recipes from its entries, so
 * {@link ChaptersReiView} takes the locked ones out of the list once both are done.
 */
@REIPluginClient
public final class ChaptersReiPlugin implements REIClientPlugin {
    @Override
    public void registerDisplays(DisplayRegistry registry) {
        registry.registerVisibilityPredicate(new LockedRecipes());
    }

    /** REI gives the plugin to two of its managers, so this comes more than once, always before REI touches its lists. */
    @Override
    public void preStage(PluginManager<REIClientPlugin> manager, ReloadStage stage) {
        ChaptersReiView.onReiLoading(stage == ReloadStage.START);
    }

    /** More than once too, always after every manager is done. */
    @Override
    public void postStage(PluginManager<REIClientPlugin> manager, ReloadStage stage) {
        if (stage == ReloadStage.END) {
            ChaptersReiView.onReiLoaded();
        }
    }
}
