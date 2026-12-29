package com.gabinx.chapters.logic;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;

import java.util.Set;
import java.util.function.Supplier;

/**
 * Which entries count for a block in the world: its own id, and that of the block its item stands for. A lock on
 * {@code minecraft:torch} would mean little if the same torch could go on a wall, where it is another block.
 */
public final class BlockLock {
    private BlockLock() {
    }

    /** The torch for a wall torch, the empty cauldron for a full one. Most blocks are their own. */
    public static Block itemForm(Block block) {
        return block.asItem() instanceof BlockItem item ? item.getBlock() : block;
    }

    /** @param owned asked only when a stage lists the block. {@code null} from it: no lock applies to whoever acts */
    public static boolean isRestricted(
            StageBook book, Block block, Supplier<Set<ResourceLocation>> owned, Restriction restriction) {
        if (isIdRestricted(book, block, owned, restriction)) {
            return true;
        }
        Block itemForm = itemForm(block);
        return itemForm != block && isIdRestricted(book, itemForm, owned, restriction);
    }

    private static boolean isIdRestricted(
            StageBook book, Block block, Supplier<Set<ResourceLocation>> owned, Restriction restriction) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        if (!book.isListed(ContentKind.BLOCK, id)) {
            return false;
        }
        Set<ResourceLocation> stages = owned.get();
        return stages != null && book.isRestricted(ContentKind.BLOCK, id, stages, restriction);
    }
}
