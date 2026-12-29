package com.gabinx.chapters.mixin.compat.create;

import com.gabinx.chapters.compat.create.CreateGate;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Spout asks how much an item takes when it arrives and when it is filled. -1 lets the item pass. */
@Mixin(value = SpoutBlockEntity.class, remap = false)
public abstract class SpoutBlockEntityMixin {
    @Guards("locked recipes in the Spout")
    @WrapOperation(
            method = {"onItemReceived", "whenItemHeld"},
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/fluids/spout/FillingBySpout;getRequiredAmountForItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/FluidStack;)I")
    )
    private int chapters$refuseLockedFilling(Level level, ItemStack stack, FluidStack fluid, Operation<Integer> original) {
        int amount = original.call(level, stack, fluid);
        // While the tank has too little the item only waits, and that is on every tick.
        return amount == -1 || amount > fluid.getAmount() || CreateGate.maySpoutFill((BlockEntity) (Object) this, stack, fluid)
                ? amount
                : -1;
    }
}
