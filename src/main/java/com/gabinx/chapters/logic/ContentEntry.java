package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One line of a stage: an id, a {@code #tag} or a whole {@code @mod}.
 *
 * @param id        of the content or the tag, {@code null} for a mod
 * @param namespace the mod, {@code null} for the others
 */
public record ContentEntry(
        Selector by, @Nullable ResourceLocation id, @Nullable String namespace, EntryOptions options) {
    public enum Selector { ID, TAG, MOD }

    /** As it is written in the list of its kind. */
    public String text() {
        return switch (by) {
            case ID -> id.toString();
            case TAG -> "#" + id;
            case MOD -> "@" + namespace;
        };
    }
}
