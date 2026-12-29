package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** The Mechanical Saw, which also cuts what a stonecutter cuts. Without a recipe it lets the item pass. */
@Mixin(value = SawBlockEntity.class, remap = false)
public abstract class SawBlockEntityMixin {
    @Guards("locked recipes in the Mechanical Saw")
    @ModifyReturnValue(method = "getRecipes", at = @At("RETURN"))
    private List<RecipeHolder<? extends Recipe<?>>> chapters$hideLockedRecipes(List<RecipeHolder<? extends Recipe<?>>> found) {
        return CreateGate.filter((BlockEntity) (Object) this, found);
    }
}
