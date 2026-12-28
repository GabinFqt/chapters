package com.gabinx.chapters.loot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.jetbrains.annotations.Nullable;

/** Who caused a loot roll. */
public final class LootPlayer {
    private LootPlayer() {
    }

    /**
     * The player who killed the mob, themselves, with a projectile or through their pet. Else the one who fishes, opens
     * the chest, breaks the block, or gets the reward.
     *
     * @return {@code null} when no player had a part in it: a hopper, a mob that killed another, a piglin that barters
     */
    @Nullable
    public static ServerPlayer of(LootContext context) {
        // The game has already found the owner of a wolf for this one.
        ServerPlayer player = playerIn(context.getOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER));
        if (player == null) {
            player = playerIn(context.getOptionalParameter(LootContextParams.ATTACKING_ENTITY));
        }
        return player != null ? player : playerIn(context.getOptionalParameter(LootContextParams.THIS_ENTITY));
    }

    /** A fishing hook or a lit TNT stands for the player it comes from. */
    @Nullable
    private static ServerPlayer playerIn(@Nullable Entity entity) {
        if (entity instanceof ServerPlayer player) {
            return player;
        }
        return entity instanceof TraceableEntity traceable && traceable.getOwner() instanceof ServerPlayer owner ? owner : null;
    }
}
