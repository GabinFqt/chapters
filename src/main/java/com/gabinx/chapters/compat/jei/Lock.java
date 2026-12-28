package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.ItemVariant;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One reason to hide recipes: a locked item, fluid or chemical that they output, or their own locked id.
 *
 * @param variant when only some stacks of the item are locked, which ones, else {@code null}
 */
record Lock(ContentKind kind, ResourceLocation id, @Nullable ItemVariant variant) {
    Lock(ContentKind kind, ResourceLocation id) {
        this(kind, id, null);
    }
}
