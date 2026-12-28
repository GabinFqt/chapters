package com.gabinx.chapters.logic;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * What a stage can lock. A constant says how entries of the kind are written and which lists a client needs. The
 * parsers, {@link StageBook}, the network payload and the client mirror loop over the constants and name none of them.
 * <p>
 * A new kind takes a constant here, its lookups in {@code stage.RegistryContentCatalog} (which does not compile without
 * them) and the handler that enforces it.
 */
public enum ContentKind {
    ITEM("item", List.of(Restriction.JEI, Restriction.USE), Trait.GROUPS),
    /** Still and flowing forms count as one fluid, under the id of the still one. */
    FLUID("fluid", List.of(Restriction.JEI, Restriction.TRANSFER), Trait.GROUPS, Trait.FOLLOWS_ITEM_NAMESPACES),
    CHEMICAL("chemical", List.of(Restriction.JEI),
            Trait.GROUPS, Trait.FOLLOWS_ITEM_NAMESPACES, Trait.OPTIONAL_MOD),
    /** Recipe ids. The output of the recipe is a separate question. */
    RECIPE("recipe", List.of(Restriction.JEI)),
    DIMENSION("dimension", List.of(), Trait.GROUPS, Trait.NEEDS_SERVER);

    private enum Trait {
        /** {@code #tag} and {@code @mod} entries work, not only plain ids. */
        GROUPS,
        /** An {@code @mod} entry for items covers this kind too. The kind also gets a {@code <noun>_namespaces} list. */
        FOLLOWS_ITEM_NAMESPACES,
        /** The content belongs to a mod that may be absent, so an entry that matches nothing is not a mistake. */
        OPTIONAL_MOD,
        /** Tags and namespaces can only be resolved once the server runs. */
        NEEDS_SERVER
    }

    private final String noun;
    private final List<Restriction> clientFlags;
    private final Set<Trait> traits;

    ContentKind(String noun, List<Restriction> clientFlags, Trait... traits) {
        this.noun = noun;
        this.clientFlags = clientFlags;
        this.traits = Set.of(traits);
    }

    /** Name of the kind in messages. */
    public String noun() {
        return noun;
    }

    /** Key of its list in a stage file. */
    public String listKey() {
        return noun + "s";
    }

    /** Key of its list of whole mods in a stage file, or {@code null} when it has none. */
    @Nullable
    public String namespaceListKey() {
        if (this == ITEM) {
            return "namespaces";
        }
        return followsItemNamespaces() ? noun + "_namespaces" : null;
    }

    /**
     * The flags that {@link LockIndex} lists apart, because a client reads them. A kind without any is not sent to
     * clients at all.
     */
    public List<Restriction> clientFlags() {
        return clientFlags;
    }

    public boolean isSentToClients() {
        return !clientFlags.isEmpty();
    }

    /** Whether {@code #tag} and {@code @mod} entries work, or only plain ids. */
    public boolean hasGroups() {
        return traits.contains(Trait.GROUPS);
    }

    public boolean followsItemNamespaces() {
        return traits.contains(Trait.FOLLOWS_ITEM_NAMESPACES);
    }

    public boolean isFromOptionalMod() {
        return traits.contains(Trait.OPTIONAL_MOD);
    }

    public boolean needsServer() {
        return traits.contains(Trait.NEEDS_SERVER);
    }

    /** The kind of an entry written in a script, such as {@code fluid:minecraft:lava}. Items have no prefix. */
    public static ContentKind ofScriptEntry(String raw) {
        for (ContentKind kind : values()) {
            String prefix = kind.scriptPrefix();
            if (!prefix.isEmpty() && raw.regionMatches(true, 0, prefix, 0, prefix.length())) {
                return kind;
            }
        }
        return ITEM;
    }

    /** {@code raw} without the prefix that {@link #ofScriptEntry} has recognised. */
    public String withoutPrefix(String raw) {
        return raw.substring(scriptPrefix().length());
    }

    private String scriptPrefix() {
        return this == ITEM ? "" : noun + ":";
    }
}
