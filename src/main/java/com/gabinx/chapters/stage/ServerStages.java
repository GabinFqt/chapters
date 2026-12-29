package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.StageDefinition;
import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The stages that the server owns: those marked {@code global}, once somebody has got them. They are saved with the
 * world. {@link EffectiveStages} puts them next to the stages of each player, so nothing is written to anybody, and a
 * player or a team that comes later has them too. {@link StageChanges} is the one that changes them.
 */
public final class ServerStages extends SavedData {
    static final Codec<ServerStages> CODEC = Identifier.CODEC.listOf().fieldOf("stages").codec()
            .xmap(ServerStages::new, saved -> List.copyOf(saved.stages));
    private static final SavedDataType<ServerStages> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "server_stages"), ServerStages::new, CODEC);

    private final Set<Identifier> stages = new LinkedHashSet<>();

    ServerStages() {
    }

    private ServerStages(List<Identifier> saved) {
        stages.addAll(saved);
    }

    private static ServerStages get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    /** Runs on each lock check: a field, and a set that never changes. */
    public static Set<Identifier> view() {
        ServerState state = ServerState.currentOrNull();
        return state == null ? Set.of() : state.serverStages();
    }

    /** Whether the stage, once granted, goes to the server. One that no file or script defines never does. */
    public static boolean isGlobal(Identifier stage) {
        return StageManager.get().get(stage).map(StageDefinition::global).orElse(false);
    }

    /** Before anybody can log in. */
    public static void onServerStarted(ServerStartedEvent event) {
        get(event.getServer()).show();
    }

    static boolean add(MinecraftServer server, Identifier stage) {
        ServerStages owned = get(server);
        return owned.stages.add(stage) && owned.changed();
    }

    static boolean remove(MinecraftServer server, Identifier stage) {
        ServerStages owned = get(server);
        return owned.stages.remove(stage) && owned.changed();
    }

    private boolean changed() {
        setDirty();
        show();
        return true;
    }

    private void show() {
        ServerState.current().setServerStages(Set.copyOf(stages));
    }
}
