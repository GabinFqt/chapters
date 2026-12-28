package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.compat.kubejs.bindings.PlayerStagesBinding;
import com.gabinx.chapters.compat.kubejs.bindings.ChaptersEventsBinding;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptManager;
import net.neoforged.neoforge.common.NeoForge;

public final class ChaptersKubeJSPlugin implements KubeJSPlugin {
    @Override
    public void init() {
        ChaptersKubeEvents.forwardFrom(NeoForge.EVENT_BUS);
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        registry.register(ChaptersKubeEvents.GROUP);
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        // Replaces the plain binding of the event group: KubeJS always adds its own bindings first.
        bindings.add("ChaptersEvents", new ChaptersEventsBinding());
        bindings.add("PlayerStages", new PlayerStagesBinding());
    }

    @Override
    public void beforeScriptsLoaded(ScriptManager manager) {
        if (manager.scriptType.isServer()) {
            ChaptersKubeJSBridge.onServerScriptsLoading();
        }
    }

    @Override
    public void afterScriptsLoaded(ScriptManager manager) {
        if (manager.scriptType.isServer()) {
            ChaptersKubeJSBridge.onServerScriptsLoaded(!manager.scriptType.console.errors.isEmpty());
        }
    }
}
