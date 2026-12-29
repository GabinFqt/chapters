package com.gabinx.chapters.mixin.compat.ae2;

import appeng.menu.me.items.PatternEncodingTermMenu;
import com.gabinx.chapters.compat.ae2.Ae2Crafts;
import com.gabinx.chapters.hook.Guards;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PatternEncodingTermMenu.class, remap = false)
public abstract class PatternEncodingTermMenuMixin {
    @Shadow
    @Nullable
    private ItemStack encodePattern() {
        throw new AssertionError();
    }

    /** Before AE2 takes a blank pattern, or writes over the one that is there. */
    @Guards("locked recipes in the pattern encoding terminal of AE2")
    @Inject(method = "encode", at = @At("HEAD"), cancellable = true)
    private void chapters$refuseLockedPattern(CallbackInfo ci) {
        if (((PatternEncodingTermMenu) (Object) this).getPlayer() instanceof ServerPlayer player
                && Ae2Crafts.refusesToEncode(player, encodePattern())) {
            ci.cancel();
        }
    }
}
