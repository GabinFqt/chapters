package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * Which blocks remember who placed them, and who that is. The game's own machines are the first in the list.
 * <p>
 * One rule says for whom a machine works, for the stations of the game, Mekanism and Create alike:
 * <ol>
 * <li>It makes what the player who <b>placed</b> it may make.</li>
 * <li>It also makes what the last player who <b>used it by hand</b> with a stage that it lacked may make. So a player
 * with the stage is never stopped by a machine that somebody else placed.</li>
 * <li>When nobody knows who placed it, it makes everything.</li>
 * <li>A player takes out of its result slot only what they may make themselves, whoever it worked for.</li>
 * </ol>
 * The first three are {@link #refuses}, the last one is {@code MachineResults}. In a menu where the player crafts
 * themselves, such as a smithing table or the crafting terminal of AE2, only that player counts.
 */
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
        if (!player.isFakePlayer()) {
            remember(player);
            setOwner(machine, player.getUUID());
            return;
        }
        // A machine that places another one. It holds no stages: as an owner it would lock the other one for good.
        UUID owner = FakePlayers.ownerOf(player);
        if (owner != null) {
            setOwner(machine, owner);
        }
    }

    private static void setOwner(BlockEntity machine, UUID owner) {
        machine.setData(ChaptersRegistries.MACHINE_OWNER, owner);
        machine.removeData(ChaptersRegistries.MACHINE_USER);
        OwnerRevision.next();
    }

    private static void remember(ServerPlayer player) {
        OwnerStages.get(player.server).remember(
                player.getUUID(), player.getData(ChaptersRegistries.PLAYER_STAGES).view());
    }

    /** For a click on the machine. Keeps the player when they have a stage that nobody has brought to it yet. */
    public static void onUsedBy(BlockEntity machine, ServerPlayer player) {
        UUID placer = ownerOf(machine);
        UUID user = machine.getExistingDataOrNull(ChaptersRegistries.MACHINE_USER);
        if (player.getUUID().equals(placer) || player.getUUID().equals(user)) {
            return;
        }
        Set<ResourceLocation> ofPlacer = stagesOf(player.server, placer);
        Set<ResourceLocation> ofUser = stagesOf(player.server, user);
        for (ResourceLocation stage : EffectiveStages.view(player)) {
            if (!ofPlacer.contains(stage) && !ofUser.contains(stage)) {
                remember(player);
                machine.setData(ChaptersRegistries.MACHINE_USER, player.getUUID());
                OwnerRevision.next();
                return;
            }
        }
    }

    private static Set<ResourceLocation> stagesOf(MinecraftServer server, @Nullable UUID player) {
        Set<ResourceLocation> stages = player == null ? null : EffectiveStages.view(server, player);
        return stages == null ? Set.of() : stages;
    }

    /**
     * Whether the machine may not do something: see the rule above.
     *
     * @param placer {@code null} when nobody knows
     * @param locked whether it is locked for the player with this id
     */
    public static boolean refuses(BlockEntity machine, @Nullable UUID placer, Predicate<UUID> locked) {
        if (placer == null || !locked.test(placer)) {
            return false;
        }
        UUID user = machine.getExistingDataOrNull(ChaptersRegistries.MACHINE_USER);
        return user == null || locked.test(user);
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
