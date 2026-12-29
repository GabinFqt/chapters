package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.MerchantTrades;
import com.gabinx.chapters.event.ScreenLockHandler;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Every container screen opens here. The event of NeoForge comes after the client was told, and cannot be cancelled. */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    /** The game takes a missing menu for one that does not open. */
    @Nullable
    @Guards("refusing a locked screen before it opens (it still closes at once)")
    @ModifyExpressionValue(
            method = "openMenu(Lnet/minecraft/world/MenuProvider;Ljava/util/function/Consumer;)Ljava/util/OptionalInt;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/MenuProvider;createMenu(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/entity/player/Player;)Lnet/minecraft/world/inventory/AbstractContainerMenu;"
            )
    )
    private AbstractContainerMenu chapters$refuseLockedScreen(
            @Nullable AbstractContainerMenu menu, @Local(argsOnly = true) MenuProvider provider) {
        return menu == null ? null : ScreenLockHandler.refuseLocked((ServerPlayer) (Object) this, provider, menu);
    }

    /** What every trader sends when its screen opens and when an offer changes. The trader keeps its own list. */
    @Guards("hiding the trades of a villager for or with a locked item")
    @ModifyVariable(method = "sendMerchantOffers", at = @At("HEAD"), argsOnly = true)
    private MerchantOffers chapters$hideLockedTrades(MerchantOffers offers) {
        return MerchantTrades.offeredTo((ServerPlayer) (Object) this, offers);
    }
}
