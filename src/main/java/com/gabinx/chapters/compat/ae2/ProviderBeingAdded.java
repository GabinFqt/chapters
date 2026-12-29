package com.gabinx.chapters.compat.ae2;

import appeng.api.networking.IGridNode;
import org.jetbrains.annotations.Nullable;

/** The list of providers of a network, which tells whose patterns it is reading. The object that holds them does not. */
public interface ProviderBeingAdded {
    @Nullable
    IGridNode chapters$providerBeingAdded();
}
