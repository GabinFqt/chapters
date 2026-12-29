package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.MerchantTrades;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** Finds the trade for what lies in the payment slots, also when the player never saw it in the list. */
@Mixin(MerchantContainer.class)
public abstract class MerchantContainerMixin {
    @Shadow
    @Final
    private Merchant merchant;

    @Guards("refusing a trade for or with a locked item")
    @ModifyExpressionValue(
            method = "updateSellItem",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/trading/Merchant;getOffers()Lnet/minecraft/world/item/trading/MerchantOffers;"
            )
    )
    private MerchantOffers chapters$refuseLockedTrade(MerchantOffers offers) {
        return MerchantTrades.offeredTo(this.merchant.getTradingPlayer(), offers);
    }
}
