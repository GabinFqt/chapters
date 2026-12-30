package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Whom a fake player acts for ({@code fakePlayersFollowOwner}). It has no stage of its own, so without a known owner no
 * lock can apply to it: nothing could ever open one.
 */
public final class FakePlayers {
    /**
     * The last owner that {@link #ownerOf} found. A machine asks many times for one action, about each lock and for the message,
     * and the search goes through the player list, saved data and the block at its place. The answer counts for the same
     * tick, place and {@link OwnerRevision} only: at worst, a machine that was removed keeps its owner until the tick
     * ends. That nobody is known is never kept, because no lock applies then, and a machine placed in the same tick or
     * another {@code machinesWithoutOwner} can change it.
     */
    private static final ServerState.Part<AtomicReference<Found>> LAST = ServerState.part(AtomicReference::new);

    private record Found(
            UUID fake, ResourceKey<Level> level, BlockPos pos, int tick, int revision, UUID owner) {
        boolean isFor(ServerPlayer player, int nowTick, int nowRevision) {
            return tick == nowTick
                    && revision == nowRevision
                    && fake.equals(player.getUUID())
                    && pos.equals(player.blockPosition())
                    && level == player.level().dimension();
        }
    }

    private FakePlayers() {
    }

    /**
     * The real player whose id it carries, as that of a Deployer does. Otherwise the owner of the machine it stands in,
     * found as for its recipes: see {@link MachineOwners}. {@code null} when neither is known.
     */
    @Nullable
    public static UUID ownerOf(ServerPlayer fake) {
        AtomicReference<Found> last = LAST.get();
        Found found = last.get();
        int tick = fake.level().getServer().getTickCount();
        int revision = OwnerRevision.now();
        if (found != null && found.isFor(fake, tick, revision)) {
            return found.owner;
        }
        UUID owner = findOwner(fake);
        if (owner != null) {
            last.set(new Found(
                    fake.getUUID(), fake.level().dimension(), fake.blockPosition(), tick, revision, owner));
        }
        return owner;
    }

    @Nullable
    private static UUID findOwner(ServerPlayer fake) {
        UUID id = fake.getUUID();
        MachineOwners.keepStagesOf(fake.level().getServer(), id);
        if (EffectiveStages.view(fake.level().getServer(), id) != null) {
            return id;
        }
        BlockPos pos = fake.blockPosition();
        // Without this, the question could load a chunk.
        BlockEntity machine = fake.level().isLoaded(pos) ? fake.level().getBlockEntity(pos) : null;
        if (machine == null) {
            return null;
        }
        UUID owner = MachineOwners.ownerOf(machine);
        return owner == null && MachineOwners.remembers(machine) ? MachineOwners.adopt(machine) : owner;
    }

    /** The stages it is judged by, or {@code null} for a real player and for a fake one that no lock stops. */
    @Nullable
    static Set<ResourceLocation> stagesBehind(Player player) {
        if (!player.isFakePlayer() || !(player instanceof ServerPlayer fake) || !ChaptersConfig.fakePlayersFollowOwner()) {
            return null;
        }
        UUID owner = ownerOf(fake);
        return owner == null ? null : EffectiveStages.view(fake.level().getServer(), owner);
    }
}
