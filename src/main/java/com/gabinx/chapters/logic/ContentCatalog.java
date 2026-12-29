package com.gabinx.chapters.logic;

import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Resolves tags and namespaces into concrete registry ids so {@link StageBook} can build lock
 * indices without depending on live registries in unit tests.
 */
public interface ContentCatalog {
    Set<Identifier> inTag(ContentKind kind, Identifier tagId);

    Set<Identifier> inNamespace(ContentKind kind, String namespace);

    /** Whether the game has this content. */
    boolean exists(ContentKind kind, Identifier id);

    /** Not a {@link ContentKind}: a stage can be given by an advancement, and never lock one. */
    default boolean advancementExists(Identifier id) {
        return true;
    }

    /** See {@link KindLookup#ids}. */
    default Stream<Identifier> ids(ContentKind kind) {
        return Stream.empty();
    }

    /** See {@link KindLookup#tags}. */
    default Stream<Identifier> tags(ContentKind kind) {
        return Stream.empty();
    }

    /** Item id of the filled bucket for this fluid kind, or empty if none. */
    Set<Identifier> bucketItemsForFluid(Identifier fluidKindId);

    /**
     * Reads {@link EntryOptions#components()}. An error says what is wrong with them, or that no server runs: they can
     * name enchantments and other content of the world.
     */
    default DataResult<Predicate<ItemStack>> itemVariant(String components) {
        return DataResult.error(() -> "this catalog reads no components");
    }
}
