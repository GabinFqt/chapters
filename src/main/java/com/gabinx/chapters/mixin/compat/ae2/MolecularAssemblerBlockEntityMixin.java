package com.gabinx.chapters.mixin.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import com.gabinx.chapters.compat.ae2.Ae2Crafts;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The assembler crafts by the recipe in its pattern, and tells nobody who it works for. */
@Mixin(value = MolecularAssemblerBlockEntity.class, remap = false)
public abstract class MolecularAssemblerBlockEntityMixin {
    @Shadow
    private IMolecularAssemblerSupportedPattern myPlan;

    /** The network keeps the ingredients, and tries again. */
    @Guards("locked recipes that a network sends to a Molecular Assembler")
    @Inject(method = "pushPattern", at = @At("HEAD"), cancellable = true)
    private void chapters$refuseLockedPattern(
            IPatternDetails pattern, KeyCounter[] ingredients, Direction from, CallbackInfoReturnable<Boolean> cir) {
        if (Ae2Crafts.refuses((MolecularAssemblerBlockEntity) (Object) this, pattern)) {
            cir.setReturnValue(false);
        }
    }

    /** Asked when the content changes. The machine sleeps while the answer is no. */
    @Guards("locked recipes in a Molecular Assembler with its own pattern")
    @ModifyReturnValue(method = "hasMats", at = @At("RETURN"))
    private boolean chapters$waitForTheStage(boolean canCraft) {
        return canCraft && !Ae2Crafts.refuses((MolecularAssemblerBlockEntity) (Object) this, myPlan);
    }
}
