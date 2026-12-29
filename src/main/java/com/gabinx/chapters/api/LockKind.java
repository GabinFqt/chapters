package com.gabinx.chapters.api;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.KindLookup;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.RegistryContentCatalog;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.util.Arrays;
import java.util.Set;

/**
 * A kind of content that stages can lock. Chapters has its own, and another mod can add more:
 * <pre>{@code
 * public static final LockKind SPELL = LockKind.builder("spell", LockCatalog.ofRegistry(SPELLS))
 *         .shownToClients(LockFlag.PREVENT_USE)
 *         .register();
 * }</pre>
 * A stage file then takes a {@code "spells"} list and a script {@code 'spell:mymod:fireball'}, with {@code #tag},
 * {@code @mod}, exclusions and {@code withStages}. The load report checks them, and clients get them. What the lock does
 * is up to the mod that adds the kind: it asks {@link #isBlocked} where the content is used.
 * <p>
 * Register in the constructor of your mod, on both sides. Later is too late, and throws.
 */
public final class LockKind {
    public static final LockKind ITEM = new LockKind(ContentKind.ITEM);
    public static final LockKind FLUID = new LockKind(ContentKind.FLUID);
    public static final LockKind CHEMICAL = new LockKind(ContentKind.CHEMICAL);
    public static final LockKind RECIPE = new LockKind(ContentKind.RECIPE);
    /** Not sent to clients: there, nothing of this kind is locked. */
    public static final LockKind DIMENSION = new LockKind(ContentKind.DIMENSION);
    /** Entity types. */
    public static final LockKind ENTITY = new LockKind(ContentKind.ENTITY);
    /** Blocks in the world, not their items. */
    public static final LockKind BLOCK = new LockKind(ContentKind.BLOCK);
    /** Container screens, by the id of their menu type. Not sent to clients either. */
    public static final LockKind SCREEN = new LockKind(ContentKind.SCREEN);
    /** What is inside a structure. Not sent to clients. */
    public static final LockKind STRUCTURE = new LockKind(ContentKind.STRUCTURE);

    /** An item that carries a locked one is locked too: ask {@link ChaptersAPI#isItemLocked} about the stack. */
    public static final LockKind ENCHANTMENT = new LockKind(ContentKind.ENCHANTMENT);

    private final ContentKind kind;

    LockKind(ContentKind kind) {
        this.kind = kind;
    }

    /**
     * @param prefix lower case letters, digits and {@code _}, starting with a letter. In a script it stands before the
     *               id, and with an {@code s} it is the name of the list in a stage file
     */
    public static Builder builder(String prefix, LockCatalog catalog) {
        return new Builder(prefix, catalog);
    }

    /** The prefix of the kind, such as {@code fluid}. */
    public String name() {
        return kind.noun();
    }

    /**
     * Whether the content is locked and one of its stages has this flag on. This is the check to make where the content
     * is used. It is one hash lookup for content in no stage. On a client it answers for the local player, and only for
     * the flags given to {@link Builder#shownToClients}.
     * <p>
     * Never true for a fake player, which a machine acts through.
     */
    public boolean isBlocked(Player player, ResourceLocation id, LockFlag flag) {
        return LockResolver.isBlocked(player, kind, id, flag.restriction());
    }

    /** Whether the content is locked for the player, whatever the flags. */
    public boolean isLocked(Player player, ResourceLocation id) {
        return !getStagesUnlocking(player, id).isEmpty();
    }

    /** Like {@link ChaptersAPI#getStagesUnlockingItem}, for this kind. */
    public Set<ResourceLocation> getStagesUnlocking(Player player, ResourceLocation id) {
        return LockResolver.stagesUnlocking(player, kind, id);
    }

    ContentKind kind() {
        return kind;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof LockKind lockKind && kind == lockKind.kind;
    }

    @Override
    public int hashCode() {
        return kind.hashCode();
    }

    @Override
    public String toString() {
        return name();
    }

    public static final class Builder {
        private final ContentKind.Builder kind;
        private final LockCatalog catalog;

        private Builder(String prefix, LockCatalog catalog) {
            this.kind = ContentKind.named(prefix).groups();
            this.catalog = catalog;
        }

        /** The name of the list in a stage file, when the prefix with an {@code s} is not right. */
        public Builder listKey(String key) {
            kind.listKey(key);
            return this;
        }

        /** Sends clients what is locked, with these flags. Without this call, a client sees nothing of the kind. */
        public Builder shownToClients(LockFlag... flags) {
            kind.clientFlags(Arrays.stream(flags).map(LockFlag::restriction).toArray(Restriction[]::new));
            return this;
        }

        /** For a catalog that only knows tags and namespaces while a server runs. The stages are read again then. */
        public Builder needsServer() {
            kind.needsServer();
            return this;
        }

        /**
         * @throws IllegalStateException    after the mods are constructed
         * @throws IllegalArgumentException when another kind has the same prefix or list
         */
        public LockKind register() {
            ContentKind registered = kind.register();
            RegistryContentCatalog.INSTANCE.use(registered, new KindLookup() {
                @Override
                public Set<ResourceLocation> inTag(ResourceLocation tagId) {
                    return catalog.inTag(tagId);
                }

                @Override
                public Set<ResourceLocation> inNamespace(String namespace) {
                    return catalog.inNamespace(namespace);
                }

                @Override
                public boolean exists(ResourceLocation id) {
                    return catalog.exists(id);
                }
            });
            return new LockKind(registered);
        }
    }
}
