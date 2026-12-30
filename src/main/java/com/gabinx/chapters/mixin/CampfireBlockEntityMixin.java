package com.gabinx.chapters.mixin;

import com.gabinx.chapters.event.SlowStations;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=26 {
/*import net.minecraft.server.level.ServerLevel;
*///?}

/** The only moment a campfire knows who cooks. Food that is already on it finishes. */
@Mixin(CampfireBlockEntity.class)
public abstract class CampfireBlockEntityMixin {
    @Guards("locked recipes on campfires")
    @Inject(method = "placeFood", at = @At("HEAD"), cancellable = true)
    //? if <26 {
    private void chapters$refuseLockedFood(
            @Nullable LivingEntity cook, ItemStack food, int cookTime, CallbackInfoReturnable<Boolean> cir) {
        if (cook instanceof ServerPlayer player
                && SlowStations.refusesFood(player, (CampfireBlockEntity) (Object) this, food)) {
    //?} else {
    /*private void chapters$refuseLockedFood(
            ServerLevel level, @Nullable LivingEntity cook, ItemStack food, CallbackInfoReturnable<Boolean> cir) {
        if (cook instanceof ServerPlayer player
                && SlowStations.refusesFood(player, level, food)) {
    *///?}
            cir.setReturnValue(false);
        }
    }
}
