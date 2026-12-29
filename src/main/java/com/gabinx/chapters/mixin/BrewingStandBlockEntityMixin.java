package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.SlowStations;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A brew that is locked for the owner of the stand is no brew: it does not start, and one that was running stops. */
@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin {
    @Guards("brewing a locked item")
    @ModifyExpressionValue(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/entity/BrewingStandBlockEntity;isBrewable(Lnet/minecraft/world/item/alchemy/PotionBrewing;Lnet/minecraft/core/NonNullList;)Z"
            )
    )
    private static boolean chapters$refuseLockedBrew(
            boolean brewable, @Local(argsOnly = true) BrewingStandBlockEntity stand) {
        return brewable && !SlowStations.refusesBrew(stand);
    }
}
