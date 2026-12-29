package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/**
 * One line of a stage: an id, a {@code #tag}, a whole {@code @mod} of one kind, or {@code mod:@mod} of every kind.
 *
 * @param id        of the content or the tag, {@code null} for a mod
 * @param namespace the mod, {@code null} for the others
 */
public record ContentEntry(
        Selector by, @Nullable ResourceLocation id, @Nullable String namespace, EntryOptions options) {
    /** {@link #WHOLE_MOD} looks up the same as {@link #MOD}. Apart, because a mod need not have content of every kind. */
    public enum Selector { ID, TAG, MOD, WHOLE_MOD }

    /** In a script, before the mod whose content of every kind is meant. No id has an {@code @}, so it means nothing else. */
    public static final String WHOLE_MOD_PREFIX = "mod:@";
    /** The list of such mods in a stage file. */
    public static final String WHOLE_MOD_LIST = "mods";

    /** The mod that {@code raw} names with {@link #WHOLE_MOD_PREFIX}, or {@code null} when it is another entry. */
    @Nullable
    public static String wholeMod(String raw) {
        String entry = raw.trim();
        return entry.regionMatches(true, 0, WHOLE_MOD_PREFIX, 0, WHOLE_MOD_PREFIX.length())
                ? entry.substring(WHOLE_MOD_PREFIX.length()).trim()
                : null;
    }

    /** As it is written in the list of its kind. */
    public String text() {
        return switch (by) {
            case ID -> id.toString();
            case TAG -> "#" + id;
            case MOD -> "@" + namespace;
            case WHOLE_MOD -> WHOLE_MOD_PREFIX + namespace;
        };
    }
}
