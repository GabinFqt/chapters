package com.gabinx.chapters.mixin.compat.mekanism;

import com.gabinx.chapters.compat.mekanism.ChemicalGate;
import com.gabinx.chapters.hook.Guards;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.ChemicalUtils;
import mekanism.api.chemical.IChemicalTank;
import mekanism.api.container.ContainerInteraction;
import mekanism.api.container.InContainerGetter;
import mekanism.api.container.LongContainerInteraction;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * The transfers that Mekanism's own code and add-ons share. Machines use them on every tick, so each handler first asks
 * {@link ChemicalGate} whether a player is behind the call at all.
 */
@Mixin(value = ChemicalUtils.class, remap = false)
public abstract class ChemicalUtilsMixin {
    @Guards("inserting a locked chemical")
    @Inject(
        method = "insert(Lmekanism/api/chemical/ChemicalStack;Lnet/minecraft/core/Direction;Lmekanism/api/Action;"
            + "Ljava/util/function/ToIntFunction;Lmekanism/api/container/InContainerGetter;Lmekanism/api/container/ContainerInteraction;)Lmekanism/api/chemical/ChemicalStack;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateInsertHandler(
        ChemicalStack stack,
        Direction side,
        Action action,
        ToIntFunction<Direction> tankCount,
        InContainerGetter<ChemicalStack> inTankGetter,
        ContainerInteraction<ChemicalStack> insertChemical,
        CallbackInfoReturnable<ChemicalStack> cir
    ) {
        if (ChemicalGate.refusesTransfer(null, stack)) {
            cir.setReturnValue(stack);
        }
    }

    @Guards("inserting a locked chemical into a tank")
    @Inject(
        method = "insert(Lmekanism/api/chemical/ChemicalStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;ILjava/util/List;)Lmekanism/api/chemical/ChemicalStack;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateInsertTanks(
        ChemicalStack stack,
        Action action,
        AutomationType automationType,
        int size,
        List<IChemicalTank> chemicalTanks,
        CallbackInfoReturnable<ChemicalStack> cir
    ) {
        if (ChemicalGate.refusesTransfer(automationType, stack)) {
            cir.setReturnValue(stack);
        }
    }

    @Guards("extracting an amount of a locked chemical")
    @Inject(
        method = "extract(JLnet/minecraft/core/Direction;Lmekanism/api/Action;Ljava/util/function/ToIntFunction;"
            + "Lmekanism/api/container/InContainerGetter;Lmekanism/api/container/LongContainerInteraction;)Lmekanism/api/chemical/ChemicalStack;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateExtractLongHandler(
        long amount,
        Direction side,
        Action action,
        ToIntFunction<Direction> tankCount,
        InContainerGetter<ChemicalStack> inTankGetter,
        LongContainerInteraction<ChemicalStack> extractChemical,
        CallbackInfoReturnable<ChemicalStack> cir
    ) {
        if (ChemicalGate.mustSimulate(amount, null) && ChemicalGate.refusesSimulated(
                () -> ChemicalUtils.extract(amount, side, Action.SIMULATE, tankCount, inTankGetter, extractChemical))) {
            cir.setReturnValue(ChemicalStack.EMPTY);
        }
    }

    @Guards("extracting an amount of a locked chemical from a tank")
    @Inject(
        method = "extract(JLmekanism/api/Action;Lmekanism/api/AutomationType;ILjava/util/List;)Lmekanism/api/chemical/ChemicalStack;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateExtractLongTanks(
        long amount,
        Action action,
        AutomationType automationType,
        int size,
        List<IChemicalTank> chemicalTanks,
        CallbackInfoReturnable<ChemicalStack> cir
    ) {
        if (ChemicalGate.mustSimulate(amount, automationType) && ChemicalGate.refusesSimulated(
                () -> ChemicalUtils.extract(amount, Action.SIMULATE, automationType, size, chemicalTanks))) {
            cir.setReturnValue(ChemicalStack.EMPTY);
        }
    }

    @Guards("extracting a locked chemical")
    @Inject(
        method = "extract(Lmekanism/api/chemical/ChemicalStack;Lnet/minecraft/core/Direction;Lmekanism/api/Action;Ljava/util/function/ToIntFunction;"
            + "Lmekanism/api/container/InContainerGetter;Lmekanism/api/container/LongContainerInteraction;)Lmekanism/api/chemical/ChemicalStack;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateExtractStackHandler(
        ChemicalStack stack,
        Direction side,
        Action action,
        ToIntFunction<Direction> tankCount,
        InContainerGetter<ChemicalStack> inTankGetter,
        LongContainerInteraction<ChemicalStack> extractChemical,
        CallbackInfoReturnable<ChemicalStack> cir
    ) {
        if (ChemicalGate.refusesTransfer(null, stack)) {
            cir.setReturnValue(ChemicalStack.EMPTY);
        }
    }

    @Guards("extracting a locked chemical from a tank")
    @Inject(
        method = "extract(Lmekanism/api/chemical/ChemicalStack;Lmekanism/api/Action;Lmekanism/api/AutomationType;ILjava/lang/Iterable;)Lmekanism/api/chemical/ChemicalStack;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void chapters$gateExtractStackTanks(
        ChemicalStack stack,
        Action action,
        AutomationType automationType,
        int size,
        Iterable<IChemicalTank> chemicalTanks,
        CallbackInfoReturnable<ChemicalStack> cir
    ) {
        if (ChemicalGate.refusesTransfer(automationType, stack)) {
            cir.setReturnValue(ChemicalStack.EMPTY);
        }
    }
}
