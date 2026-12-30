/*!stonecutter-disabled
package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.stage.GenericGate;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

/^* For a machine that asks for every recipe that fits, and picks one itself. ^/
@Mixin(RecipeMap.class)
public abstract class RecipeMapMixin {
    @Guards(Guards.OTHER_MACHINES)
    @ModifyReturnValue(method = "getRecipesFor", at = @At("RETURN"))
    private <I extends RecipeInput, T extends Recipe<I>> Stream<RecipeHolder<T>> chapters$hideLockedRecipes(
            Stream<RecipeHolder<T>> found, @Local(argsOnly = true) I input, @Local(argsOnly = true) Level level) {
        return GenericGate.filter(found, input, level);
    }
}

*/