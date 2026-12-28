package com.gabinx.chapters.compat.kubejs;

import com.gabinx.chapters.api.event.StageEvent;
import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventTargetType;
import dev.latvian.mods.kubejs.event.TargetedEventHandler;
import dev.latvian.mods.kubejs.player.KubePlayerEvent;
import dev.latvian.mods.rhino.type.TypeInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;

/**
 * Passes {@link StageEvent} on to server scripts. Only loaded through the KubeJS plugin.
 */
public final class ChaptersKubeEvents {
    /**
     * Same name as the binding scripts use. KubeJS clears the listeners of registered groups before it loads scripts;
     * the binding it makes for the group is replaced by ours, which has {@code defineStage} next to the events.
     */
    static final EventGroup GROUP = EventGroup.of("ChaptersEvents");

    private static final EventTargetType<ResourceLocation> STAGE_ID = EventTargetType.create(ResourceLocation.class)
            .transformer(ChaptersKubeEvents::stageId)
            .describeType(TypeInfo.of(ResourceLocation.class));

    public static final TargetedEventHandler<ResourceLocation> STAGE_ADDED =
            GROUP.server("stageAdded", () -> StageKubeEvent.class).supportsTarget(STAGE_ID);
    public static final TargetedEventHandler<ResourceLocation> STAGE_REMOVED =
            GROUP.server("stageRemoved", () -> StageKubeEvent.class).supportsTarget(STAGE_ID);

    private ChaptersKubeEvents() {
    }

    static void forwardFrom(IEventBus bus) {
        bus.addListener((StageEvent.Added event) -> post(STAGE_ADDED, event));
        bus.addListener((StageEvent.Removed event) -> post(STAGE_REMOVED, event));
    }

    private static void post(TargetedEventHandler<ResourceLocation> handler, StageEvent event) {
        if (handler.hasListeners(event.getStage())) {
            handler.post(new StageKubeEvent(event), event.getStage());
        }
    }

    /** Throws on a wrong id: KubeJS would take {@code null} as "every stage". */
    private static Object stageId(Object raw) {
        ResourceLocation id = ResourceLocation.tryParse(String.valueOf(raw));
        if (id == null) {
            throw new IllegalArgumentException("'" + raw + "' is not a stage id");
        }
        return id;
    }

    /** What a script receives: {@code event.player}, {@code event.stage}, {@code event.fromTeam}. */
    public static final class StageKubeEvent implements KubePlayerEvent {
        private final StageEvent event;

        StageKubeEvent(StageEvent event) {
            this.event = event;
        }

        @Override
        public ServerPlayer getEntity() {
            return event.getEntity();
        }

        public String getStage() {
            return event.getStage().toString();
        }

        public boolean isFromTeam() {
            return event.isFromTeam();
        }
    }
}
