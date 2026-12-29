package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * Decides which inventory slots hold items that {@code dropFromInventory} forces out.
 */
public final class InventoryPlan {
    private InventoryPlan() {
    }

    /**
     * @param slotItemIds   item registry key per slot ({@code null} = empty slot)
     * @param bucketFluidOf fluid kind held by an item when it is a filled bucket, else {@code null}
     * @return slot indices to clear and drop
     */
    public static List<Integer> slotsToDrop(
            List<ResourceLocation> slotItemIds,
            StageBook book,
            Set<ResourceLocation> ownedStages,
            Function<ResourceLocation, ResourceLocation> bucketFluidOf
    ) {
        return slotsToDrop(slotItemIds, book, ownedStages, bucketFluidOf, slot -> null);
    }

    /** @param stackIn the stack of a slot, asked only when more than its item can be locked */
    public static List<Integer> slotsToDrop(
            List<ResourceLocation> slotItemIds,
            StageBook book,
            Set<ResourceLocation> ownedStages,
            Function<ResourceLocation, ResourceLocation> bucketFluidOf,
            IntFunction<ItemStack> stackIn
    ) {
        List<Integer> slots = new ArrayList<>();
        if (slotItemIds == null || book.hasNoItemOrFluidLocks()) {
            return slots;
        }
        // A full inventory repeats the same few items; check each distinct id once.
        Map<ResourceLocation, Verdict> verdicts = new HashMap<>();
        boolean anyVariants = book.hasAnyVariants();
        boolean anyEnchantments = book.hasEnchantmentLocks();
        ResourceLocation lastId = null;
        Verdict lastVerdict = null;
        for (int i = 0; i < slotItemIds.size(); i++) {
            ResourceLocation itemId = slotItemIds.get(i);
            if (itemId == null) {
                continue;
            }
            // Stacks of one item are often side by side, and the registry gives them the same object.
            Verdict verdict = itemId == lastId ? lastVerdict : verdicts.get(itemId);
            if (verdict == null) {
                boolean drop = book.isItemOrFluidBucketRestricted(
                        itemId, bucketFluidOf.apply(itemId), ownedStages, Restriction.INVENTORY);
                ItemStack stack = anyEnchantments && !drop ? stackIn.apply(i) : null;
                verdict = new Verdict(drop, stack != null && book.carriesRestricted(
                        stack.getItem().components(), ownedStages, Restriction.INVENTORY));
                verdicts.put(itemId, verdict);
            }
            lastId = itemId;
            lastVerdict = verdict;
            // The verdict on an id does not cover stacks that are locked by their components or an enchantment.
            if (verdict.drop
                    || anyVariants && book.hasVariants(itemId) && book.isStackRestricted(
                            itemId, null, stackIn.apply(i), ownedStages, Restriction.INVENTORY)
                    || anyEnchantments && isEnchantmentLocked(stackIn.apply(i), verdict, book, ownedStages)) {
                slots.add(i);
            }
        }
        return slots;
    }

    /** @param plainIsEnchanted whether the item carries a locked enchantment before anybody has changed the stack */
    private record Verdict(boolean drop, boolean plainIsEnchanted) {
    }

    /** Most stacks are as the item makes them, and then the verdict on the item is enough. */
    private static boolean isEnchantmentLocked(
            @Nullable ItemStack stack, Verdict verdict, StageBook book, Set<ResourceLocation> ownedStages) {
        if (stack == null) {
            return false;
        }
        return stack.isComponentsPatchEmpty()
                ? verdict.plainIsEnchanted
                : book.carriesRestricted(stack.getComponents(), ownedStages, Restriction.INVENTORY);
    }

    /**
     * First locked stack a menu click would move, or {@code null} when the click may go on. {@code THROW} and a click
     * outside the menu only put the stack on the ground, so they are always allowed.
     *
     * @param onSlot       whether the click targets a slot, not the outside of the menu
     * @param lockedInSlot stack of the clicked slot when it is locked, else {@code null}
     * @param lockedCarried stack on the cursor when it is locked, else {@code null}
     * @param lockedInHotbar stack a {@code SWAP} would exchange with the slot when it is locked, else {@code null}
     */
    @Nullable
    public static <T> T lockedStackMoved(
            ClickType clickType,
            boolean onSlot,
            @Nullable T lockedInSlot,
            @Nullable T lockedCarried,
            @Nullable T lockedInHotbar
    ) {
        return switch (clickType) {
            case PICKUP -> onSlot ? firstOf(lockedInSlot, lockedCarried) : null;
            case QUICK_MOVE -> lockedInSlot;
            case SWAP -> firstOf(lockedInSlot, lockedInHotbar);
            // A drag starts and ends outside any slot, with the stack on the cursor.
            case QUICK_CRAFT -> lockedCarried;
            case PICKUP_ALL -> firstOf(lockedCarried, lockedInSlot);
            case THROW, CLONE -> null;
        };
    }

    @Nullable
    private static <T> T firstOf(@Nullable T first, @Nullable T second) {
        return first != null ? first : second;
    }
}
