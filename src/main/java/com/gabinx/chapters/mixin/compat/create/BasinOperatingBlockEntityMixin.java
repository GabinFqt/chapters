package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The press and the mixer over a basin. A recipe that fits the basin is still no match when it is locked for whoever placed
 * the press or the mixer. This also stops the next round of a recipe that was running.
 */
@Mixin(value = BasinOperatingBlockEntity.class, remap = false)
public abstract class BasinOperatingBlockEntityMixin {
    @Guards("locked recipes in a basin (Create)")
    @ModifyReturnValue(method = "matchBasinRecipe", at = @At("RETURN"))
    private boolean chapters$refuseLockedRecipe(boolean matches, @Local(argsOnly = true) Recipe<?> recipe) {
        return matches && CreateGate.mayUse((BlockEntity) (Object) this, recipe);
    }
}
