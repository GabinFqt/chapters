package com.gabinx.chapters.e2e;

import com.gabinx.chapters.api.event.StageEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/** Records the stage events of the given players while it is open, and refuses changes on request. */
public final class StageEventLog implements AutoCloseable {
    private final Set<ServerPlayer> players;
    private final List<String> lines = new ArrayList<>();
    private final List<Consumer<?>> listeners = new ArrayList<>();
    public boolean refuse;

    public StageEventLog(ServerPlayer... players) {
        this.players = Set.of(players);
        listen(StageEvent.Added.class, event -> record("added", event));
        listen(StageEvent.Removed.class, event -> record("removed", event));
        listen(StageEvent.Adding.class, event -> {
            record("adding", event);
            event.setCanceled(refuse);
        });
        listen(StageEvent.Removing.class, event -> {
            record("removing", event);
            event.setCanceled(refuse);
        });
    }

    public static String line(String kind, ServerPlayer player, ResourceLocation stage, boolean fromTeam) {
        return kind + " " + stage.getPath() + " " + player.getGameProfile().getName() + (fromTeam ? " team" : "");
    }

    /** Lines since the last call, sorted: the order between party members is not promised. */
    public List<String> drain() {
        List<String> drained = lines.stream().sorted().toList();
        lines.clear();
        return drained;
    }

    private void record(String kind, StageEvent event) {
        if (players.contains(event.getEntity())) {
            lines.add(line(kind, event.getEntity(), event.getStage(), event.isFromTeam()));
        }
    }

    private <E extends StageEvent> void listen(Class<E> type, Consumer<E> listener) {
        Consumer<E> scoped = event -> {
            if (players.contains(event.getEntity())) {
                listener.accept(event);
            }
        };
        listeners.add(scoped);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, scoped);
    }

    @Override
    public void close() {
        listeners.forEach(NeoForge.EVENT_BUS::unregister);
    }
}
