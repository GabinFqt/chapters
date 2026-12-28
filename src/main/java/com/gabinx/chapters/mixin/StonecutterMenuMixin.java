package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.Exemptions;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.StonecutterMenu;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The recipe list keeps locked recipes: the client picks one by its index in its own list, so a shorter list on the
 * server would cut the wrong block. Only the result is refused.
 */
@Mixin(StonecutterMenu.class)
public abstract class StonecutterMenuMixin {
    /** The menu does not keep its player. */
    @Unique
    @Nullable
    private ServerPlayer chapters$player;

    @Inject(
            method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"),
            require = 0
    )
    private void chapters$rememberPlayer(int id, Inventory inventory, ContainerLevelAccess access, CallbackInfo ci) {
        this.chapters$player = inventory.player instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    @Inject(method = "setupResultSlot", at = @At("RETURN"), require = 0)
    private void chapters$hideLockedResult(CallbackInfo ci) {
        if (this.chapters$player != null && !Exemptions.isFree(this.chapters$player)) {
            StationGate.clearLockedResult(
                    this.chapters$player, (AbstractContainerMenu) (Object) this, StonecutterMenu.RESULT_SLOT);
        }
    }
}
