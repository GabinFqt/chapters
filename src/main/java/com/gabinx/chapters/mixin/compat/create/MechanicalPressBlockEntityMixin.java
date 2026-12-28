package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.kinetics.press.MechanicalPressBlockEntity;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** The press on a belt, on a depot and on items that lie in the world. Without a recipe it lets the item pass. */
@Mixin(value = MechanicalPressBlockEntity.class, remap = false)
public abstract class MechanicalPressBlockEntityMixin {
    @ModifyReturnValue(method = "getRecipe", at = @At("RETURN"), require = 0)
    private Optional<RecipeHolder<PressingRecipe>> chapters$hideLockedRecipe(Optional<RecipeHolder<PressingRecipe>> found) {
        return CreateGate.filter((BlockEntity) (Object) this, found);
    }
}
