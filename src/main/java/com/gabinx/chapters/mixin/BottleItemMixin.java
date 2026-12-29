package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BottleItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A glass bottle fills from a source on its own. Gate it on {@code preventTransfer} on both sides, like a bucket. */
@Mixin(BottleItem.class)
public abstract class BottleItemMixin {
    /** Locked water is no water for the bottle: the use then passes, as it does on a dry block. */
    @Guards("filling a glass bottle from locked water")
    @WrapOperation(
            method = "use",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z"
            )
    )
    private boolean chapters$blockFill(
            FluidState state, TagKey<Fluid> water, Operation<Boolean> original, Level level, Player player, InteractionHand hand) {
        if (!original.call(state, water)) {
            return false;
        }
        if (LockResolver.isFluidLocked(player, state.getType())) {
            LockMessages.fluid(player, state.getType());
            return false;
        }
        return true;
    }
}
