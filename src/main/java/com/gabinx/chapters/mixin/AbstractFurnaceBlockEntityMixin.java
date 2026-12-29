package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.MachineResults;
import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.StationGate;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/**
 * Furnace, blast furnace, smoker, and modded furnaces that keep the vanilla tick. A locked recipe is the same as no
 * recipe: no fuel is burnt and nothing is consumed.
 */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class AbstractFurnaceBlockEntityMixin implements MachineResults.UsedRecipes {
    @Shadow
    @Final
    private Object2IntOpenHashMap<ResourceLocation> recipesUsed;

    @Override
    public Iterable<ResourceLocation> chapters$usedRecipes() {
        return recipesUsed.keySet();
    }

    @Guards("locked recipes in furnaces, blast furnaces and smokers")
    @ModifyExpressionValue(
            method = "serverTick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/crafting/RecipeManager$CachedCheck;getRecipeFor(Lnet/minecraft/world/item/crafting/RecipeInput;Lnet/minecraft/world/level/Level;)Ljava/util/Optional;"
            )
    )
    private static Optional<RecipeHolder<?>> chapters$hideLockedRecipe(
            Optional<RecipeHolder<?>> found, Level level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity furnace) {
        return StationGate.filterFurnace(found, furnace);
    }
}
