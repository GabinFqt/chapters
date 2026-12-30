package com.gabinx.chapters.mixin.compat.immersiveengineering;

import blusunrize.immersiveengineering.api.crafting.MultiblockRecipe;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockLevel;
import blusunrize.immersiveengineering.common.blocks.multiblocks.process.MultiblockProcess;
import blusunrize.immersiveengineering.common.blocks.multiblocks.process.MultiblockProcessor;
import com.gabinx.chapters.compat.immersiveengineering.ImmersiveMachines;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The queue of nine machines. What is locked waits in it, as it does for energy, and goes on with the stage. */
@Mixin(value = MultiblockProcessor.class, remap = false)
public abstract class MultiblockProcessorMixin {
    @Guards("locked recipes in the large machines of Immersive Engineering")
    @ModifyExpressionValue(
            method = "tickServer",
            at = @At(
                    value = "INVOKE",
                    target = "Lblusunrize/immersiveengineering/common/blocks/multiblocks/process/MultiblockProcess;canProcess(Lblusunrize/immersiveengineering/common/blocks/multiblocks/process/ProcessContext;Lnet/minecraft/world/level/Level;)Z")
    )
    private boolean chapters$waitForStage(
            boolean canProcess, @Local MultiblockProcess<?, ?> process, @Local(argsOnly = true) IMultiblockLevel level) {
        if (!canProcess) {
            return false;
        }
        MultiblockRecipe recipe = process.getRecipe(level.getRawLevel());
        return recipe == null || ImmersiveMachines.mayRun(process.getRecipeId(), recipe, level.getRawLevel());
    }
}
