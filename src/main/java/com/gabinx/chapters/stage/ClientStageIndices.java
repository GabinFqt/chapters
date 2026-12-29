package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ClientStageView;
import com.gabinx.chapters.logic.ContentCatalog;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.ItemVariant;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.Restriction;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Server-authoritative snapshot of the lock index, mirrored on the logical client.
 * Delegates storage to a shared {@link ClientStageView} used also by {@link ClientStageCache}.
 */
public final class ClientStageIndices {
    private ClientStageIndices() {
    }

    /** Without the locks on some stacks of an item. */
    public static void replace(LockIndex next) {
        ClientState.view().replaceIndex(next);
    }

    /** @param registries of the connection, to read the locks on some stacks of an item */
    public static void replace(LockIndex next, HolderLookup.Provider registries) {
        ClientState.view().replaceIndex(next, components -> ItemComponents.read(components, registries));
    }

    /** The locks on some stacks of this item. Empty for nearly every item. */
    public static List<ItemVariant> variants(ResourceLocation itemId) {
        return ClientState.view().variants(itemId);
    }

    /** See {@link ClientStageView#isVariantRestricted}. */
    public static boolean isVariantRestricted(ResourceLocation itemId, ItemStack stack, Restriction restriction) {
        return ClientState.view().isVariantRestricted(itemId, stack, restriction);
    }

    /** See {@link ClientStageView#carriesRestricted}. */
    public static boolean carriesRestricted(ItemStack stack, Restriction restriction) {
        return ClientState.view().carriesRestricted(stack, restriction);
    }

    /** What the recipe viewer hides for the mirrored stages; see {@link ClientStageView#hidden}. */
    public static ClientStageView.Hidden hidden(ContentCatalog catalog) {
        return ClientState.view().hidden(catalog);
    }

    /** See {@link LockIndex#stages(ContentKind)}. Empty for a kind that is not sent to clients. */
    public static Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind) {
        return ClientState.view().index().stages(kind);
    }

    /** See {@link LockIndex#stages(ContentKind, Restriction)}. */
    public static Map<ResourceLocation, Set<ResourceLocation>> stages(ContentKind kind, Restriction flag) {
        return ClientState.view().index().stages(kind, flag);
    }
}
