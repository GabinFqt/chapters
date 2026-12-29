package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.EntityHandler;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A patrol is made of pillagers only. Its first member decides: when that one has no place, the game gives up. */
@Mixin(PatrolSpawner.class)
public abstract class PatrolSpawnerMixin {
    @Guards("patrols of locked pillagers")
    @ModifyExpressionValue(
            method = "spawnPatrolMember",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/monster/PatrollingMonster;checkPatrollingMonsterSpawnRules(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)Z"
            )
    )
    private boolean chapters$refuseLockedSpawn(
            boolean fits, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos pos) {
        return fits && !EntityHandler.refusesSpawnAt(level, pos.getX(), pos.getY(), pos.getZ(), EntityType.PILLAGER);
    }
}
