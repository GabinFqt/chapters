package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.logic.UnknownOwner;
import net.minecraft.resources.ResourceLocation;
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
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * Which blocks remember who placed them, and who that is.
 * <p>
 * One rule says for whom a machine works, for the stations of the game, Mekanism, Create, and the machines of any other
 * mod ({@link GenericGate}) alike:
 * <ol>
 * <li>It makes what the player who <b>placed</b> it may make.</li>
 * <li>It also makes what the last player who <b>used it by hand</b> with a stage that it lacked may make. So a player
 * with the stage is never stopped by a machine that somebody else placed. Used means that its screen opened or that
 * something went from the hand into it, and the pack can turn this rule off.</li>
 * <li>When nobody knows who placed it, it makes everything, unless the pack gives such machines to the nearest player:
 * see {@link #resolve}.</li>
 * <li>A player takes out of its result slot only what they may make themselves, whoever it worked for. Only where
 * Chapters knows that slot: a machine that {@link GenericGate} covers does not say which one it is.</li>
 * </ol>
 * The first three are {@link #refuses}, the last one is {@code MachineResults}. In a menu where the player crafts
 * themselves, such as a smithing table or the crafting terminal of AE2, only that player counts. A machine that acts as
 * a player follows the same owner: see {@link FakePlayers}.
 */
public final class MachineOwners {
    /** Those of other mods that ask by themselves whether they may craft. */
    private static final List<Predicate<BlockEntity>> MACHINES = new CopyOnWriteArrayList<>();
    /** For machines of several blocks: from one of them to the one that holds the machine. */
    private static final List<UnaryOperator<BlockEntity>> WHOLES = new CopyOnWriteArrayList<>();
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

    /**
     * For a mod with machines of several blocks. Called while mods are constructed.
     *
     * @param toWhole gives the block that ticks for a part of a machine, and any other block back as it is
     */
    public static void addWholes(UnaryOperator<BlockEntity> toWhole) {
        WHOLES.add(toWhole);
    }

    /** The block that remembers the owner and the user, for any block of a machine. */
    public static BlockEntity wholeOf(BlockEntity part) {
        BlockEntity whole = part;
        for (UnaryOperator<BlockEntity> toWhole : WHOLES) {
            whole = toWhole.apply(whole);
        }
        return whole;
    }

    /** Asked when a player places a block, never on a tick. */
    public static boolean isTracked(BlockEntity block) {
        return block instanceof AbstractFurnaceBlockEntity
                || block instanceof CrafterBlockEntity
                || block instanceof BrewingStandBlockEntity
                || asksItself(block);
    }

    /** Whether the owner and the users of the block are kept: it is tracked, or a machine of any mod that may be asked for. */
    public static boolean remembers(BlockEntity block) {
        return isTracked(block) || GenericGate.mayGate(block);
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
        OwnerStages.get(player.level().getServer()).remember(
                player.getUUID(), player.getData(ChaptersRegistries.PLAYER_STAGES).view());
    }

    /** For a player who has really used it. Keeps them when they have a stage that nobody has brought to it yet. */
    public static void onUsedBy(BlockEntity machine, ServerPlayer player) {
        if (!ChaptersConfig.machinesWorkForLastUser()) {
            return;
        }
        UUID placer = ownerOf(machine);
        UUID user = machine.getExistingDataOrNull(ChaptersRegistries.MACHINE_USER);
        if (player.getUUID().equals(placer) || player.getUUID().equals(user)) {
            return;
        }
        Set<ResourceLocation> ofPlacer = stagesOf(player.level().getServer(), placer);
        Set<ResourceLocation> ofUser = stagesOf(player.level().getServer(), user);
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
     * Whether the machine may not do something: see the rule above. One that is refused hears of it when the stages of
     * these players change: see {@link RefusedMachines}.
     *
     * @param placer {@code null} when nobody knows
     * @param locked whether it is locked for the player with this id
     */
    public static boolean refuses(BlockEntity machine, @Nullable UUID placer, Predicate<UUID> locked) {
        if (placer == null || !locked.test(placer)) {
            return false;
        }
        UUID user = ChaptersConfig.machinesWorkForLastUser()
                ? machine.getExistingDataOrNull(ChaptersRegistries.MACHINE_USER) : null;
        if (user != null && !locked.test(user)) {
            return false;
        }
        RefusedMachines.add(machine, placer, user);
        return true;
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
