package com.gabinx.chapters.mixin;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An arrow or a trident stuck in the ground is no item entity: no pickup event fires when a player walks over it. */
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowMixin {
    @Shadow
    protected abstract ItemStack getPickupItem();

    @Guards("picking up a locked arrow or trident stuck in the ground")
    @Inject(
            //? if <26 {
            method = "playerTouch",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/projectile/AbstractArrow;tryPickup(Lnet/minecraft/world/entity/player/Player;)Z"
            ),
            //?} else {
            /*method = "playerTouch",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/projectile/arrow/AbstractArrow;tryPickup(Lnet/minecraft/world/entity/player/Player;)Z"
            ),
            *///?}
            cancellable = true
    )
    private void chapters$blockPickup(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer
                && !LockResolver.isFree(player)
                && LockResolver.isRestricted(serverPlayer, getPickupItem(), Restriction.PICKUP)) {
            LockMessages.pickup(serverPlayer, getPickupItem());
            ci.cancel();
        }
    }
}
