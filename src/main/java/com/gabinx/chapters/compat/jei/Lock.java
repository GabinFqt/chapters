package com.gabinx.chapters.compat.jei;

import com.gabinx.chapters.logic.ContentKind;
import net.minecraft.resources.Identifier;

/** One reason to hide recipes: a locked item, fluid or chemical that they output, or their own locked id. */
record Lock(ContentKind kind, Identifier id) {
}
