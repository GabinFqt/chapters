package com.gabinx.chapters.message;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** The line of a locked item in a tooltip, for the local player of this client. */
public final class LockLine {
    private LockLine() {
    }

    /**
     * Runs on every frame that shows a tooltip. An item in no stage costs two hash lookups, a filled bucket or the item
     * of a block three. An item that is free while its block is locked says so in other words.
     *
     * @return {@code null} when the stack is not locked, or the option is off
     */
    @Nullable
    public static Component of(ItemStack stack) {
        Component ofItem = of(LockResolver.localStagesUnlockingItem(stack), "chapters.tooltip.locked", "chapters.tooltip.locked_by");
        return ofItem == null && stack.getItem() instanceof BlockItem item
                ? of(LockResolver.localStagesUnlockingBlock(item.getBlock()), "chapters.tooltip.block_locked", "chapters.tooltip.block_locked_by")
                : ofItem;
    }

    /**
     * For a block in the world: its own lock, else that of its item. There is no stack, so a lock on some stacks of the
     * item does not count.
     */
    @Nullable
    public static Component of(Block block) {
        Component ofBlock = of(LockResolver.localStagesUnlockingBlock(block), "chapters.tooltip.locked", "chapters.tooltip.locked_by");
        return ofBlock == null
                ? of(LockResolver.localStagesUnlockingItem(block.asItem()), "chapters.tooltip.locked", "chapters.tooltip.locked_by")
                : ofBlock;
    }

    /** @param byStage the key of the line that names the stage */
    @Nullable
    private static Component of(Set<ResourceLocation> stages, String key, String byStage) {
        if (stages.isEmpty() || !ChaptersConfig.lockedTooltip()) {
            return null;
        }
        Component names = StageNames.anyOf(stages, true);
        return (names == null
                ? Component.translatable(key)
                : Component.translatable(byStage, names)).withStyle(ChatFormatting.RED);
    }
}
