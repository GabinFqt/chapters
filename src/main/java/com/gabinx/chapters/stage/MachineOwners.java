package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/** Which blocks remember who placed them, and who that is. The game's own machines are the first in the list. */
public final class MachineOwners {
    private static final List<Predicate<BlockEntity>> MACHINES = new CopyOnWriteArrayList<>(List.of(
            block -> block instanceof AbstractFurnaceBlockEntity
                    || block instanceof CrafterBlockEntity
                    || block instanceof BrewingStandBlockEntity));

    private MachineOwners() {
    }

    /** Called while mods are constructed. */
    public static void track(Predicate<BlockEntity> machines) {
        MACHINES.add(machines);
    }

    /** Asked when a player places a block, never on a tick. */
    public static boolean isTracked(BlockEntity block) {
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
        OwnerStages.get(player.level().getServer()).remember(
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
}
