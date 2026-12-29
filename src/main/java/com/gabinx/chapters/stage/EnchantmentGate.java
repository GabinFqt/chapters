package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StackEnchantments;
import com.gabinx.chapters.logic.StageBook;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Keeps locked enchantments out of the enchanting table and the anvil ({@code preventStationCraft}). An item that carries
 * one already is a locked item: see {@link StageBook#isStackRestricted}.
 */
public final class EnchantmentGate {
    private EnchantmentGate() {
    }

    /** What the table draws from. The same stream when nothing in it can be locked. */
    public static Stream<Holder<Enchantment>> offered(@Nullable Player player, Stream<Holder<Enchantment>> enchantments) {
        Predicate<ResourceLocation> locked = player instanceof ServerPlayer serverPlayer ? lockedFor(serverPlayer) : null;
        return locked == null ? enchantments : enchantments.filter(enchantment -> {
            ResourceLocation id = StackEnchantments.idOf(enchantment);
            return id == null || !locked.test(id);
        });
    }

    /**
     * Empties the result of an anvil that would add a locked enchantment, or raise it. One that the item has already does
     * not stop a repair or a new name: a pack may leave such an item to its owner.
     *
     * @return what the anvil would have made, or an empty stack when it may
     */
    public static ItemStack clearLockedResult(ServerPlayer player, AbstractContainerMenu anvil, int resultSlot) {
        ItemStack result = anvil.getSlot(resultSlot).getItem();
        Predicate<ResourceLocation> locked = result.isEmpty() ? null : lockedFor(player);
        if (locked == null || !addsAny(anvil.getSlot(0).getItem(), result, locked)) {
            return ItemStack.EMPTY;
        }
        anvil.getSlot(resultSlot).set(ItemStack.EMPTY);
        // The client worked the result out by itself.
        player.connection.send(new ClientboundContainerSetSlotPacket(
                anvil.containerId, anvil.incrementStateId(), resultSlot, ItemStack.EMPTY));
        return result;
    }

    private static boolean addsAny(ItemStack before, ItemStack after, Predicate<ResourceLocation> locked) {
        var had = EnchantmentHelper.getEnchantmentsForCrafting(before);
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(after).entrySet()) {
            ResourceLocation id = StackEnchantments.idOf(entry.getKey());
            if (id != null && entry.getIntValue() > had.getLevel(entry.getKey()) && locked.test(id)) {
                return true;
            }
        }
        return false;
    }

    /** {@code null} when nothing is locked for the player. */
    @Nullable
    private static Predicate<ResourceLocation> lockedFor(ServerPlayer player) {
        StageBook book = StageManager.get().book();
        if (book.hasNoLocks(ContentKind.ENCHANTMENT) || LockResolver.isFree(player)) {
            return null;
        }
        Set<ResourceLocation> owned = EffectiveStages.forLocks(player);
        return owned == null ? null
                : id -> book.isRestricted(ContentKind.ENCHANTMENT, id, owned, Restriction.STATION);
    }
}
