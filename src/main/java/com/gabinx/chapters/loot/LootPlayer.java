package com.gabinx.chapters.loot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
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
        ServerPlayer player = playerIn(context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER));
        if (player == null) {
            player = playerIn(context.getParamOrNull(LootContextParams.ATTACKING_ENTITY));
        }
        return player != null ? player : playerIn(context.getParamOrNull(LootContextParams.THIS_ENTITY));
    }

    /** The piglin that gives something for gold here, or {@code null} for any other roll. Its death has a damage source. */
    @Nullable
    static Piglin barteringPiglin(LootContext context) {
        //? if <26 {
        return context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Piglin piglin
                && !context.hasParam(LootContextParams.DAMAGE_SOURCE)
                && !context.hasParam(LootContextParams.ORIGIN) ? piglin : null;
        //?} else {
        /*return context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Piglin piglin
                && !context.hasParameter(LootContextParams.DAMAGE_SOURCE)
                && !context.hasParameter(LootContextParams.ORIGIN) ? piglin : null;
        *///?}
    }

    /** The player a piglin throws its goods to. Without one in sight it throws them anywhere, and nobody bought them. */
    @Nullable
    static ServerPlayer customerOf(Piglin piglin) {
        return piglin.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_PLAYER).orElse(null) instanceof ServerPlayer player
                ? player : null;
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
