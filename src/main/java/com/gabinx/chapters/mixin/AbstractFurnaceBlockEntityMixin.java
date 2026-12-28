package com.gabinx.chapters.mixin;

import com.gabinx.chapters.stage.StationGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * Furnace, blast furnace, smoker, and modded furnaces that keep the vanilla tick. A locked recipe is the same as no
 * recipe: no fuel is burnt and nothing is consumed.
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin {
    @ModifyExpressionValue(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"
            ),
            require = 0
    )
    private static Optional<RecipeHolder<?>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<?>> found, Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity furnace) {
        return StationGate.filterFurnace(found, furnace);
    }
}
