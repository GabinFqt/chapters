package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.deployer.ManualApplicationRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** A casing made by a right click on a block: by a player, or by a Deployer that acts in the world. */
@Mixin(value = ManualApplicationRecipe.class, remap = false)
public abstract class ManualApplicationRecipeMixin {
    @Guards("a locked item application on a block in the world (Create)")
    @ModifyExpressionValue(
            method = "manualApplicationRecipesApplyInWorld",
            at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;findFirst()Ljava/util/Optional;")
    )
    private static Optional<RecipeHolder<?>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<?>> found, @Local(argsOnly = true) PlayerInteractEvent.RightClickBlock event) {
        return found.isEmpty() || CreateGate.mayApply(event.getEntity(), found.get()) ? found : Optional.empty();
    }
}
