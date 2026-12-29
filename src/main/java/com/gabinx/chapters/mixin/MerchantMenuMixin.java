package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.MerchantTrades;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** The client names a trade by its place in the list it was sent, so the server has to count in the same list. */
@Mixin(MerchantMenu.class)
public abstract class MerchantMenuMixin implements MerchantTrades.Screen {
    @Shadow
    @Final
    private Merchant trader;

    @Guards("choosing the right trade from a list without the locked ones")
    @ModifyReturnValue(method = "getOffers", at = @At("RETURN"))
    private MerchantOffers chapters$hideLockedTrades(MerchantOffers offers) {
        return MerchantTrades.offeredTo(this.trader.getTradingPlayer(), offers);
    }

    @Override
    public void chapters$sendAgain(ServerPlayer player) {
        MerchantTrades.send(player, (MerchantMenu) (Object) this, this.trader);
    }
}
