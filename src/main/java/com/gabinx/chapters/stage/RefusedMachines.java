package com.gabinx.chapters.stage;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * The machines that were refused something, by the player whose stages said so. The game asks a furnace again on every
 * tick. Lithium stops the ticks of one that has nothing to do until its content changes, and a stage changes nothing in
 * it. So when the stages of that player are others, their machines are marked as changed, as a hopper does.
 * <p>
 * Nothing here runs on a tick of its own: a refusal costs two lookups, and {@link OwnerRevision} asks for the rest. Only
 * machines that still exist are kept, and each one comes back here when it is refused again.
 */
public final class RefusedMachines {
    private static final ServerState.Part<RefusedMachines> OF_THE_SERVER = ServerState.part(RefusedMachines::new);

    /** @param stages those that the player had at the first refusal */
    private record Refused(Set<ResourceLocation> stages, Set<BlockEntity> machines) {
    }

    /** Server thread only. */
    private final Map<UUID, Refused> byPlayer = new HashMap<>();
    /** Whether {@link #wake} is in the queue of the server. An option can change on another thread. */
    private final AtomicBoolean asked = new AtomicBoolean();
    private volatile boolean rulesChanged;

    private RefusedMachines() {
    }

    static void add(BlockEntity machine, UUID placer, @Nullable UUID user) {
        if (machine.getLevel() instanceof ServerLevel level) {
            RefusedMachines refused = OF_THE_SERVER.get();
            refused.add(level.getServer(), machine, placer);
            if (user != null) {
                refused.add(level.getServer(), machine, user);
            }
        }
    }

    private void add(MinecraftServer server, BlockEntity machine, UUID player) {
        Refused refused = byPlayer.get(player);
        if (refused == null) {
            refused = new Refused(Set.copyOf(stagesOf(server, player)), Collections.newSetFromMap(new WeakHashMap<>()));
            byPlayer.put(player, refused);
        }
        refused.machines.add(machine);
    }

    private static Set<ResourceLocation> stagesOf(MinecraftServer server, UUID player) {
        Set<ResourceLocation> stages = EffectiveStages.view(server, player);
        return stages == null ? Set.of() : stages;
    }

    /** The stages of somebody may be others. Several changes in one tick are looked at together, once all are made. */
    static void stagesMayHaveChanged() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && OF_THE_SERVER.get().asked.compareAndSet(false, true)) {
            server.tell(new TickTask(server.getTickCount(), RefusedMachines::wake));
        }
    }

    /** The locks or the options are others, so every machine may have another answer. */
    public static void rulesHaveChanged() {
        OF_THE_SERVER.get().rulesChanged = true;
        stagesMayHaveChanged();
    }

    /** Compares the stages of each player who has a refused machine, and touches only the machines of those who changed. */
    public static void wake() {
        RefusedMachines refused = OF_THE_SERVER.get();
        refused.asked.set(false);
        boolean all = refused.rulesChanged;
        refused.rulesChanged = false;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || refused.byPlayer.isEmpty()) {
            return;
        }
        // Out of the map first: a neighbour that hears of the change may be refused something at once.
        List<Set<BlockEntity>> asleep = new ArrayList<>();
        refused.byPlayer.entrySet().removeIf(entry -> {
            Refused ofPlayer = entry.getValue();
            boolean changed = all || !ofPlayer.stages.equals(stagesOf(server, entry.getKey()));
            return ofPlayer.machines.isEmpty() || changed && asleep.add(ofPlayer.machines);
        });
        for (Set<BlockEntity> machines : asleep) {
            for (BlockEntity machine : List.copyOf(machines)) {
                if (!machine.isRemoved()) {
                    machine.setChanged();
                }
            }
        }
    }
}
