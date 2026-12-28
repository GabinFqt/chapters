package com.gabinx.chapters.message;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** The line of a locked item in a tooltip, for the local player of this client. */
public final class LockLine {
    private LockLine() {
    }

    /**
     * Runs on every frame that shows a tooltip. An item in no stage costs two hash lookups, a filled bucket three.
     *
     * @return {@code null} when the stack is not locked, or the option is off
     */
    @Nullable
    public static Component of(ItemStack stack) {
        return of(LockResolver.localStagesUnlockingItem(stack));
    }

    /** For a block in the world, which has no stack: a lock on some stacks of its item does not count. */
    @Nullable
    public static Component of(Item item) {
        return of(LockResolver.localStagesUnlockingItem(item));
    }

    @Nullable
    private static Component of(Set<ResourceLocation> stages) {
        if (stages.isEmpty() || !ChaptersConfig.lockedTooltip()) {
            return null;
        }
        Component names = StageNames.anyOf(stages, true);
        return (names == null
                ? Component.translatable("chapters.tooltip.locked")
                : Component.translatable("chapters.tooltip.locked_by", names)).withStyle(ChatFormatting.RED);
    }
}
