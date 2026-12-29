package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Deployer over a belt or a depot. Without a recipe it lets the item pass. */
@Mixin(value = DeployerBlockEntity.class, remap = false)
public abstract class DeployerBlockEntityMixin {
    @Guards("locked recipes in the Deployer")
    @ModifyReturnValue(method = "getRecipe", at = @At("RETURN"))
    private RecipeHolder<?> chapters$hideLockedRecipe(RecipeHolder<?> found) {
        return found == null || CreateGate.mayUse((BlockEntity) (Object) this, found) ? found : null;
    }
}
