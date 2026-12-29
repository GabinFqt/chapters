package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.millstone.MillingRecipe;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * The Millstone keeps an item it has no recipe for, and searches again every few seconds: a locked one waits in it until the
 * stage comes.
 */
@Mixin(value = MillstoneBlockEntity.class, remap = false)
public abstract class MillstoneBlockEntityMixin {
    /** The recipe of the last item, which it uses again without a search. */
    @Guards("a locked recipe that the Millstone remembers")
    @WrapOperation(
            method = {"tick", "process"},
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/millstone/MillingRecipe;matches(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Z")
    )
    private boolean chapters$dropLastRecipe(MillingRecipe last, RecipeInput input, Level level, Operation<Boolean> original) {
        return original.call(last, input, level) && CreateGate.mayUse((BlockEntity) (Object) this, last);
    }

    @Guards("locked recipes in the Millstone")
    @ModifyExpressionValue(
            method = {"tick", "process"},
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/AllRecipeTypes;find(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;")
    )
    private Optional<RecipeHolder<MillingRecipe>> chapters$hideLockedRecipe(Optional<RecipeHolder<MillingRecipe>> found) {
        return CreateGate.filter((BlockEntity) (Object) this, found);
    }
}
