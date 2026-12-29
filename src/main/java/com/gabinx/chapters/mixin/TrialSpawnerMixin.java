package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.EntityHandler;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * A trial spawner takes every mob it made for one to defeat, even when another mod keeps it out of the world. So a
 * locked one is refused like a bad place, before it is made, and the spawner waits.
 */
@Mixin(TrialSpawner.class)
public abstract class TrialSpawnerMixin {
    @Guards("keeping locked entities out of trial spawners")
    @ModifyExpressionValue(
            method = "spawnMob",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/SpawnPlacements;checkSpawnRules(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)Z"
            )
    )
    private boolean chapters$refuseLockedSpawn(
            boolean fits,
            @Local(argsOnly = true) ServerLevel level,
            @Local(argsOnly = true) BlockPos pos,
            @Local Optional<EntityType<?>> type) {
        return fits && !EntityHandler.refusesSpawnAt(level, pos.getX(), pos.getY(), pos.getZ(), type.orElseThrow());
    }
}
