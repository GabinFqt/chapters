package com.gabinx.chapters.compat;

import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersClientAPI;
import com.gabinx.chapters.logic.SlotChoice;
import com.gabinx.chapters.stage.ClientState;
import com.gabinx.chapters.stage.ServerState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Client only: what a recipe slot of JEI or REI shows when it accepts several items and some are locked. The rule
 * is {@link SlotChoice}. Only items count: a slot of fluids or chemicals stays as the viewer has it.
 */
public final class RecipeSlots {
    /** How long an answer is kept, in milliseconds. The viewers ask on every frame. */
    private static final long KEEP = 500;

    private static final ServerState.Part<Carried> CARRIED = ClientState.part(Carried::new);

    private static final class Carried {
        private Set<Item> items = Set.of();
        private long age = -1;
    }

    private RecipeSlots() {
    }

    /** Another number once the answers may have changed, for a viewer that keeps what it made of them. */
    public static long age() {
        return Util.getMillis() / KEEP;
    }

    /** @param item the stack of one entry, {@code null} or empty when it is no item */
    public static <T> List<T> shown(List<T> accepted, Function<T, ItemStack> item) {
        return ChaptersConfig.recipeSlotsShowUnlocked()
                ? SlotChoice.shown(accepted, lockedBy(item), carriedBy(item))
                : accepted;
    }

    public static <T> List<T> sorted(List<T> accepted, Function<T, ItemStack> item) {
        return ChaptersConfig.recipeSlotsShowUnlocked()
                ? SlotChoice.sorted(accepted, lockedBy(item), carriedBy(item))
                : accepted;
    }

    /** {@code 5 of 12 unlocked}, or {@code null} when nothing in the slot is locked. */
    @Nullable
    public static <T> Component count(List<T> accepted, Function<T, ItemStack> item) {
        if (accepted.size() < 2 || !ChaptersConfig.recipeSlotsShowUnlocked()) {
            return null;
        }
        int locked = SlotChoice.countLocked(accepted, lockedBy(item));
        if (locked == 0) {
            return null;
        }
        int all = accepted.size();
        return locked == all
                ? Component.translatable("chapters.tooltip.accepts_none", all).withStyle(ChatFormatting.RED)
                : Component.translatable("chapters.tooltip.accepts", all - locked, all).withStyle(ChatFormatting.GRAY);
    }

    public static boolean isLocked(@Nullable ItemStack stack) {
        return stack != null && !stack.isEmpty() && ChaptersClientAPI.isLocked(stack);
    }

    private static <T> Predicate<T> lockedBy(Function<T, ItemStack> item) {
        return one -> isLocked(item.apply(one));
    }

    private static <T> Predicate<T> carriedBy(Function<T, ItemStack> item) {
        Set<Item> carried = carried();
        return one -> {
            ItemStack stack = item.apply(one);
            return stack != null && carried.contains(stack.getItem());
        };
    }

    private static Set<Item> carried() {
        Carried known = CARRIED.get();
        long now = age();
        if (known.age != now) {
            known.age = now;
            known.items = readInventory();
        }
        return known.items;
    }

    private static Set<Item> readInventory() {
        Set<Item> found = Collections.newSetFromMap(new IdentityHashMap<>());
        if (Minecraft.getInstance().player != null) {
            Inventory inventory = Minecraft.getInstance().player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (!inventory.getItem(slot).isEmpty()) {
                    found.add(inventory.getItem(slot).getItem());
                }
            }
        }
        return found;
    }
}
