package com.gabinx.chapters.stage;

import com.gabinx.chapters.ChaptersConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * Whom a fake player acts for ({@code fakePlayersFollowOwner}). It has no stage of its own, so without a known owner no
 * lock can apply to it: nothing could ever open one.
 */
public final class FakePlayers {
    private FakePlayers() {
    }

    /**
     * The real player whose id it carries, as that of a Deployer does. Otherwise the owner of the machine it stands in,
     * found as for its recipes: see {@link MachineOwners}. {@code null} when neither is known.
     */
    @Nullable
    public static UUID ownerOf(ServerPlayer fake) {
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
    static Set<Identifier> stagesBehind(Player player) {
        if (!player.isFakePlayer() || !(player instanceof ServerPlayer fake) || !ChaptersConfig.fakePlayersFollowOwner()) {
            return null;
        }
        UUID owner = ownerOf(fake);
        return owner == null ? null : EffectiveStages.view(fake.level().getServer(), owner);
    }
}
