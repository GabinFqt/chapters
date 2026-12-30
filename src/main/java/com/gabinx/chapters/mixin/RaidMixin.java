package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.EntityHandler;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=26 {
/*import net.minecraft.world.entity.MobSpawnType;
*///?}

/**
 * A raid counts each raider it made, and waits for the end of all of them. One that is kept out of the world later would
 * be waited for without end, so a locked one is never made: the game is ready for a type that gives nothing.
 */
@Mixin(Raid.class)
public abstract class RaidMixin {
    @Guards("keeping locked entities out of raids")
    //? if <26 {
    @WrapOperation(
            method = "spawnGroup",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;"
            )
    )
    @Nullable
    private Entity chapters$refuseLockedRaider(
            EntityType<?> type, Level level, Operation<Entity> create, @Local(argsOnly = true) BlockPos pos) {
        return level instanceof ServerLevel world
                && EntityHandler.refusesSpawnAt(world, pos.getX(), pos.getY(), pos.getZ(), type) ? null : create.call(type, level);
    //?} else {
    /*@WrapOperation(
            method = "spawnGroup",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/MobSpawnType;)Lnet/minecraft/world/entity/Entity;"
            )
    )
    @Nullable
    private Entity chapters$refuseLockedRaider(
            EntityType<?> type, Level level, MobSpawnType reason, Operation<Entity> create,
            @Local(argsOnly = true) BlockPos pos) {
        return level instanceof ServerLevel world
                && EntityHandler.refusesSpawnAt(world, pos.getX(), pos.getY(), pos.getZ(), type) ? null : create.call(type, level, reason);
    *///?}
    }
}
