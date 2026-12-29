package com.gabinx.chapters.logic;

import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What a stage can lock. A kind says how its entries are written and which lists a client needs. The parsers,
 * {@link StageBook}, the network payload and the client mirror loop over {@link #values()} and name none of them.
 * <p>
 * The kinds here and those of other mods take the same path: {@link Builder#register()}, then a lookup in
 * {@code stage.RegistryContentCatalog} and the handler that enforces it. Other mods go through {@code api.LockKind}.
 * <p>
 * The list closes when it is first read, before the first index is built. {@link #ordinal()} is then the place of the
 * kind in every per-kind array, so a lock check reads an array and not a map.
 */
public final class ContentKind {
    private static final KindRegistry REGISTRY = new KindRegistry();

    public static final ContentKind ITEM = named("item")
            .groups().clientFlags(Restriction.JEI, Restriction.USE).registerBuiltIn();
    /** Still and flowing forms count as one fluid, under the id of the still one. */
    public static final ContentKind FLUID = named("fluid")
            .groups().followsItemNamespaces().clientFlags(Restriction.JEI, Restriction.TRANSFER).registerBuiltIn();
    public static final ContentKind CHEMICAL = named("chemical")
            .groups().followsItemNamespaces().fromOptionalMod().clientFlags(Restriction.JEI).registerBuiltIn();
    /** Recipe ids. The output of the recipe is a separate question. Its groups are the recipe types. */
    public static final ContentKind RECIPE = named("recipe")
            .groups().tagsAre("recipe_type").needsServer().clientFlags(Restriction.JEI).registerBuiltIn();
    public static final ContentKind DIMENSION = named("dimension").groups().needsServer().registerBuiltIn();
    /** Entity types. An {@code @mod} for items does not cover them: packs written before this kind lock no mob. */
    public static final ContentKind ENTITY = named("entity").listKey("entities")
            .groups().clientFlags(Restriction.ATTACK, Restriction.INTERACT).registerBuiltIn();
    /** Blocks in the world. Their items are {@link #ITEM}. {@link BlockLock} says which entries count for a block. */
    public static final ContentKind BLOCK = named("block")
            .groups().clientFlags(Restriction.PLACE, Restriction.BREAK, Restriction.INTERACT).registerBuiltIn();
    /** Container screens, by menu type. The server alone opens them, so clients do not get the list. */
    public static final ContentKind SCREEN = named("screen").groups().registerBuiltIn();
    /** What is inside the pieces of a structure. A client does not know where structures are, so it gets no list. */
    public static final ContentKind STRUCTURE = named("structure").groups().needsServer().registerBuiltIn();

    /** On the enchanting table, on the anvil, and on every item that carries one: that item is locked like an {@link #ITEM}. */
    public static final ContentKind ENCHANTMENT = named("enchantment")
            .groups().needsServer().clientFlags(Restriction.JEI, Restriction.USE).registerBuiltIn();

    private enum Trait {
        /** {@code #tag} and {@code @mod} entries work, not only plain ids. */
        GROUPS,
        /** An {@code @mod} entry for items covers this kind too. The kind also gets a {@code <noun>_namespaces} list. */
        FOLLOWS_ITEM_NAMESPACES,
        /** The content belongs to a mod that may be absent, so an entry that matches nothing is not a mistake. */
        OPTIONAL_MOD,
        /** Tags and namespaces can only be resolved once the server runs. */
        NEEDS_SERVER,
        /** Clients get the list of locked ids. */
        SENT_TO_CLIENTS
    }

    private final String noun;
    private final String listKey;
    @Nullable
    private final String tagNoun;
    private final List<Restriction> clientFlags;
    private final Set<Trait> traits;
    /** Given by the {@link KindRegistry} when the list closes. */
    int ordinal = -1;

    private ContentKind(Builder builder) {
        this.noun = builder.noun;
        this.listKey = builder.listKey;
        this.tagNoun = builder.tagNoun;
        this.clientFlags = List.copyOf(builder.clientFlags);
        this.traits = Set.copyOf(builder.traits);
    }

    public static Builder named(String noun) {
        return new Builder(noun);
    }

    /** Every kind, those of other mods last. Closes the list: no kind can be registered after the first call. */
    public static ContentKind[] values() {
        return REGISTRY.all().clone();
    }

    /** Its place in an array with one element per kind. */
    public int ordinal() {
        return ordinal;
    }

    /** Name of the kind in messages, and before the colon in a script entry. */
    public String noun() {
        return noun;
    }

    /** Key of its list in a stage file. */
    public String listKey() {
        return listKey;
    }

    /** Key of its list of whole mods in a stage file, or {@code null} when it has none. */
    @Nullable
    public String namespaceListKey() {
        if (this == ITEM) {
            return "namespaces";
        }
        return followsItemNamespaces() ? noun + "_namespaces" : null;
    }

    /** For a kind whose groups are not tags: what they are, such as {@code recipe_type}. Else {@code null}. */
    @Nullable
    public String tagNoun() {
        return tagNoun;
    }

    /** Key of the list of such groups in a stage file, or {@code null} when the kind has ordinary tags or none. */
    @Nullable
    public String tagListKey() {
        return tagNoun == null ? null : tagNoun + "s";
    }

    /**
     * The flags that {@link LockIndex} lists apart, because a client reads them.
     */
    public List<Restriction> clientFlags() {
        return clientFlags;
    }

    public boolean isSentToClients() {
        return traits.contains(Trait.SENT_TO_CLIENTS);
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

    /** The kind with this {@link #noun()}, or {@code null}. */
    @Nullable
    public static ContentKind byNoun(String noun) {
        for (ContentKind kind : REGISTRY.all()) {
            if (kind.noun.equals(noun)) {
                return kind;
            }
        }
        return null;
    }

    /** The kind of an entry written in a script, such as {@code fluid:minecraft:lava}. Items have no prefix. */
    public static ContentKind ofScriptEntry(String raw) {
        for (ContentKind kind : REGISTRY.all()) {
            if (kind != ITEM && (startsWith(raw, kind.noun) || kind.tagNoun != null && startsWith(raw, kind.tagNoun))) {
                return kind;
            }
        }
        return ITEM;
    }

    /** {@code raw} without the prefix that {@link #ofScriptEntry} has recognised, as a stage file has it. */
    public String withoutPrefix(String raw) {
        if (this == ITEM) {
            return raw;
        }
        if (tagNoun != null && startsWith(raw, tagNoun)) {
            return asTag(raw.substring(tagNoun.length() + 1));
        }
        return raw.substring(noun.length() + 1);
    }

    /** An entry of the {@link #tagListKey()} list, as the {@link #listKey()} list would have it. */
    public static String asTag(String raw) {
        String entry = raw.trim();
        return entry.startsWith("!") ? "!#" + entry.substring(1).trim() : "#" + entry;
    }

    private static boolean startsWith(String raw, String noun) {
        return raw.length() > noun.length()
                && raw.charAt(noun.length()) == ':'
                && raw.regionMatches(true, 0, noun, 0, noun.length());
    }

    @Override
    public String toString() {
        return noun;
    }

    /** One kind to be. Every method is optional but {@link #register()}. */
    public static final class Builder {
        private static final Pattern NOUN = Pattern.compile("[a-z][a-z0-9_]*");

        private final String noun;
        private String listKey;
        private String tagNoun;
        private List<Restriction> clientFlags = List.of();
        private final Set<Trait> traits = EnumSet.noneOf(Trait.class);

        private Builder(String noun) {
            this.noun = checked(noun);
            this.listKey = noun + "s";
        }

        private static String checked(String name) {
            if (!NOUN.matcher(name).matches()) {
                throw new IllegalArgumentException("'" + name + "' must be lower case letters, digits and _");
            }
            return name;
        }

        /** Instead of the noun with an s. */
        public Builder listKey(String key) {
            listKey = checked(key);
            return this;
        }

        public Builder groups() {
            return with(Trait.GROUPS);
        }

        /** Its groups are not tags but something with this name, which gets its own list and its own script prefix. */
        public Builder tagsAre(String noun) {
            tagNoun = checked(noun);
            return this;
        }

        public Builder followsItemNamespaces() {
            return with(Trait.FOLLOWS_ITEM_NAMESPACES);
        }

        public Builder fromOptionalMod() {
            return with(Trait.OPTIONAL_MOD);
        }

        public Builder needsServer() {
            return with(Trait.NEEDS_SERVER);
        }

        /** Clients get the locked ids, and for each of these flags the stages that enable it. */
        public Builder clientFlags(Restriction... flags) {
            clientFlags = List.of(flags);
            return sentToClients();
        }

        public Builder sentToClients() {
            return with(Trait.SENT_TO_CLIENTS);
        }

        private Builder with(Trait trait) {
            traits.add(trait);
            return this;
        }

        private ContentKind registerBuiltIn() {
            return REGISTRY.addFirst(new ContentKind(this));
        }

        /**
         * @throws IllegalStateException    when the list is closed: register in the constructor of the mod
         * @throws IllegalArgumentException when a name is taken
         */
        public ContentKind register() {
            return REGISTRY.add(new ContentKind(this));
        }

        /** For a test, which has a list of its own. */
        ContentKind registerIn(KindRegistry registry) {
            return registry.add(new ContentKind(this));
        }
    }
}
