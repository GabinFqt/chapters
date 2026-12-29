package com.gabinx.chapters.mixin.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.IGridNode;
import appeng.me.service.helpers.NetworkCraftingProviders;
import com.gabinx.chapters.compat.ae2.Ae2Crafts;
import com.gabinx.chapters.compat.ae2.ProviderBeingAdded;
import com.gabinx.chapters.hook.Guards;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** The copy that a network keeps of the patterns of one provider. It leaves with the same copy, so both stay in step. */
@Mixin(targets = "appeng.me.service.helpers.NetworkCraftingProviders$ProviderState", remap = false)
public abstract class ProviderStateMixin {
    @Shadow
    @Final
    private List<IPatternDetails> patterns;

    @Guards("locked patterns in the autocrafting of AE2")
    @Inject(method = "mount", at = @At("HEAD"))
    private void chapters$hideLockedPatterns(NetworkCraftingProviders network, CallbackInfo ci) {
        // None for a provider that a mod adds to a whole network, without a block of its own.
        IGridNode provider = ((ProviderBeingAdded) network).chapters$providerBeingAdded();
        if (provider != null) {
            Ae2Crafts.hideLocked(provider, patterns);
        }
    }
}
