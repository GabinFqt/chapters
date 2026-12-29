package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/** The Crushing Wheels destroy an item they have no recipe for. A locked one comes out as it went in. */
@Mixin(value = CrushingWheelControllerBlockEntity.class, remap = false)
public abstract class CrushingWheelControllerBlockEntityMixin {
    @Guards("locked recipes in the Crushing Wheels")
    @Inject(
            method = "applyRecipe",
            at = @At(value = "INVOKE", target = "Ljava/util/Optional;isPresent()Z", ordinal = 0),
            cancellable = true
    )
    private void chapters$letLockedPass(CallbackInfo ci, @Local Optional<RecipeHolder<?>> found) {
        if (found.isPresent() && !CreateGate.mayWheelsUse((BlockEntity) (Object) this, found.get())) {
            ci.cancel();
        }
    }
}
