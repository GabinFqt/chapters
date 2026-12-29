package com.gabinx.chapters.mixin.compat.mekanism;

import com.gabinx.chapters.compat.mekanism.ChemicalGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The slots where an item gives its chemical to a machine. The machine takes it on its next tick, when no player is
 * involved, so a locked chemical has to be refused when the player puts the item in. Mekanism asks the tank directly
 * there, which {@link ChemicalUtilsMixin} does not see.
 * <p>
 * This class is not in Mekanism's API: a later version can move it, which costs this lock and not the game.
 */
@Mixin(targets = "mekanism.common.inventory.slot.chemical.ChemicalInventorySlot", remap = false)
public abstract class ChemicalInventorySlotMixin {
    /** "Would the tank take what this item holds?": a locked chemical comes back whole. */
    @Guards("putting an item that holds a locked chemical into a machine slot")
    @WrapOperation(
        method = "fillInsertCheck",
        at = @At(
            value = "INVOKE",
            target = "Lmekanism/api/chemical/IChemicalTank;insert(Lmekanism/api/chemical/ChemicalStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;)Lmekanism/api/chemical/ChemicalStack;"
        )
    )
    private static ChemicalStack chapters$refuseHeldChemical(
            IChemicalTank tank, ChemicalStack held, Action action, AutomationType automationType, Operation<ChemicalStack> original
    ) {
        return ChemicalGate.refusesClicker(held) ? held : original.call(tank, held, action, automationType);
    }

    /** "What does this item turn into here?", such as coal into carbon: nothing, while the result is locked. */
    @Guards("putting an item that turns into a locked chemical into a machine slot")
    @ModifyReturnValue(method = "getPotentialConversion", at = @At("RETURN"))
    private static ChemicalStack chapters$refuseConversion(ChemicalStack converted) {
        return ChemicalGate.refusesClicker(converted) ? ChemicalStack.EMPTY : converted;
    }
}
