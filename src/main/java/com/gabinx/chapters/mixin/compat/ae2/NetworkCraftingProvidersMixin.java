package com.gabinx.chapters.mixin.compat.ae2;

import appeng.api.networking.IGridNode;
import appeng.me.service.helpers.NetworkCraftingProviders;
import com.gabinx.chapters.compat.ae2.Ae2Crafts;
import com.gabinx.chapters.compat.ae2.ProviderBeingAdded;
import com.gabinx.chapters.hook.Guards;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NetworkCraftingProviders.class, remap = false)
public abstract class NetworkCraftingProvidersMixin implements ProviderBeingAdded {
    @Unique
    @Nullable
    private IGridNode chapters$added;

    @Override
    @Nullable
    public IGridNode chapters$providerBeingAdded() {
        return chapters$added;
    }

    @Guards("locked recipes in the autocrafting of AE2")
    @WrapMethod(method = "addProvider(Lappeng/api/networking/IGridNode;)V")
    private void chapters$holdProvider(IGridNode node, Operation<Void> original) {
        chapters$added = node;
        try {
            original.call(node);
        } finally {
            chapters$added = null;
        }
    }

    @Guards("the autocrafting of AE2 after a provider has left its network")
    @Inject(method = "removeProvider(Lappeng/api/networking/IGridNode;)V", at = @At("HEAD"))
    private void chapters$forgetProvider(IGridNode node, CallbackInfo ci) {
        Ae2Crafts.forget(node);
    }
}
