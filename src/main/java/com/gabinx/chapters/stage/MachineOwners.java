package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.logic.UnknownOwner;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/** Which blocks remember who placed them, and who that is. */
public final class MachineOwners {
    /** Those of other mods that ask by themselves whether they may craft. */
    private static final List<Predicate<BlockEntity>> MACHINES = new CopyOnWriteArrayList<>();
    /** As far as a player can be from a machine that nobody knows the owner of, and still be taken for it. */
    private static final double NEAR = 64;
    private static final int SEARCH_AGAIN_TICKS = 20;

    /**
     * When nobody was near a machine without an owner. By identity, and only for machines that still exist. Without it a
     * machine that runs alone would go through the players on every tick.
     */
    private static final ServerState.Part<Map<BlockEntity, Long>> NOBODY_NEAR = ServerState.part(WeakHashMap::new);

    private MachineOwners() {
    }

    /** Called while mods are constructed. */
    public static void track(Predicate<BlockEntity> machines) {
        MACHINES.add(machines);
    }

    /** Asked when a player places a block, never on a tick. */
    public static boolean isTracked(BlockEntity block) {
        return block instanceof AbstractFurnaceBlockEntity
                || block instanceof CrafterBlockEntity
                || block instanceof BrewingStandBlockEntity
                || asksItself(block);
    }

    /** Whether the mod of the block asks before it crafts, so that nobody has to ask for it. */
    static boolean asksItself(BlockEntity block) {
        for (Predicate<BlockEntity> machines : MACHINES) {
            if (machines.test(block)) {
                return true;
            }
        }
        return false;
    }

    /** Makes the player the owner. Their stages are kept too, for when they are offline. */
    public static void setOwner(BlockEntity machine, ServerPlayer player) {
        machine.setData(ChaptersRegistries.MACHINE_OWNER, player.getUUID());
        OwnerStages.get(player.server).remember(
                player.getUUID(), player.getData(ChaptersRegistries.PLAYER_STAGES).view());
        OwnerRevision.next();
    }

    /**
     * For an owner that the machine itself knows, whom nobody gave to {@link #setOwner}: keeps their stages while they are
     * online, or their machines would be free as soon as they leave.
     */
    public static void keepStagesOf(MinecraftServer server, UUID owner) {
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        OwnerStages known = OwnerStages.get(server);
        if (player != null && known.stagesOf(owner) == null) {
            known.remember(owner, player.getData(ChaptersRegistries.PLAYER_STAGES).view());
        }
    }

    /** {@code null} for a machine that no player placed, or that was placed before Chapters tracked it. */
    @Nullable
    public static UUID ownerOf(BlockEntity machine) {
        return machine.getExistingDataOrNull(ChaptersRegistries.MACHINE_OWNER);
    }

    /**
     * Whose stages count for the machine now. The question of every check: for a machine without an owner, the pack can
     * have the nearest player become it, once and for good.
     *
     * @return {@code null} when nobody counts, so that the craft is allowed
     */
    @Nullable
    public static UUID resolve(BlockEntity machine) {
        UUID owner = ownerOf(machine);
        return owner != null ? owner : adopt(machine);
    }

    /**
     * Gives a machine without an owner to the nearest player, when the pack asks for that. While nobody is near it stays
     * without one: the player who happens to be closest in the whole world has nothing to do with it.
     */
    @Nullable
    public static UUID adopt(BlockEntity machine) {
        if (ChaptersConfig.machinesWithoutOwner() != UnknownOwner.NEAREST_PLAYER
                || !(machine.getLevel() instanceof ServerLevel level)) {
            return null;
        }
        Map<BlockEntity, Long> searched = NOBODY_NEAR.get();
        Long last = searched.get(machine);
        long now = level.getGameTime();
        if (last != null && now - last < SEARCH_AGAIN_TICKS) {
            return null;
        }
        Vec3 center = machine.getBlockPos().getCenter();
        // Players in creative mode count, as when they place a machine.
        if (level.getNearestPlayer(center.x, center.y, center.z, NEAR, EntitySelector.NO_SPECTATORS)
                instanceof ServerPlayer player) {
            searched.remove(machine);
            setOwner(machine, player);
            return player.getUUID();
        }
        searched.put(machine, now);
        return null;
    }
}
