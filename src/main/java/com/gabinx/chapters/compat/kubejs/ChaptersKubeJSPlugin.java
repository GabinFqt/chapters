package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.compat.kubejs.bindings.ChaptersEventsBinding;
import com.gabinx.chapters.compat.kubejs.bindings.PlayerStagesBinding;
import com.gabinx.chapters.hook.InstalledMods;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ConsoleJS;
import dev.latvian.mods.kubejs.script.ScriptManager;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

import java.util.List;

/** Named in {@code kubejs.plugins.txt}, so only KubeJS loads it. */
public final class ChaptersKubeJSPlugin implements KubeJSPlugin {
    private final boolean usable = InstalledMods.isUsable("kubejs");
    private int errorsBeforeStart;

    @Override
    public void init() {
        if (usable) {
            ChaptersKubeEvents.forwardFrom(NeoForge.EVENT_BUS);
            // KubeJS runs ServerEvents.loaded between the two. What it logs before is about something else, such as recipes.
            NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,
                    (ServerStartingEvent event) -> errorsBeforeStart = ConsoleJS.SERVER.errors.size());
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (ServerStartingEvent event) -> {
                List<String> errors = errors(ConsoleJS.SERVER);
                if (errors.size() > errorsBeforeStart) {
                    ChaptersKubeJSBridge.onStartEventFailed(errors.subList(errorsBeforeStart, errors.size()));
                }
            });
        }
    }

    private static List<String> errors(ConsoleJS console) {
        return console.errors.stream().map(line -> line.getText().strip()).toList();
    }

    @Override
    public void registerEvents(EventGroupRegistry registry) {
        if (usable) {
            registry.register(ChaptersKubeEvents.GROUP);
        }
    }

    @Override
    public void registerBindings(BindingRegistry bindings) {
        if (!usable) {
            return;
        }
        // Replaces the plain binding of the event group: KubeJS always adds its own bindings first.
        bindings.add("ChaptersEvents", new ChaptersEventsBinding());
        bindings.add("PlayerStages", new PlayerStagesBinding());
    }

    @Override
    public void beforeScriptsLoaded(ScriptManager manager) {
        if (usable && manager.scriptType.isServer()) {
            ChaptersKubeJSBridge.onServerScriptsLoading();
        }
    }

    @Override
    public void afterScriptsLoaded(ScriptManager manager) {
        if (usable && manager.scriptType.isServer()) {
            ChaptersKubeJSBridge.onServerScriptsLoaded(errors(manager.scriptType.console));
        }
    }
}
