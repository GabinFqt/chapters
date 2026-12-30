/*!stonecutter-disabled
package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.ItemUseHandler;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* No event fires when a player stabs with a spear. ^/
@Mixin(PiercingWeapon.class)
public abstract class PiercingWeaponMixin {
    @Guards("stabbing with a locked spear")
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void chapters$refuseLockedWeapon(LivingEntity attacker, EquipmentSlot hand, CallbackInfo ci) {
        if (ItemUseHandler.refusesStab(attacker, hand)) {
            ci.cancel();
        }
    }
}

*/