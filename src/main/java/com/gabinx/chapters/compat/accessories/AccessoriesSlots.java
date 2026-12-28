package com.gabinx.chapters.compat.accessories;

import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.event.InventoryAuditor;
import io.wispforest.accessories.api.AccessoriesCapability;
import io.wispforest.accessories.api.AccessoriesContainer;
import io.wispforest.accessories.api.events.AccessoryChangeCallback;
import io.wispforest.accessories.api.events.CanEquipCallback;
import io.wispforest.accessories.api.events.SlotStateChange;
import io.wispforest.accessories.api.slot.SlotReference;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.ArrayList;
import java.util.List;

/**
 * The same as for Curios: a locked item does not go into a slot of Accessories, and one that is there already is taken
 * off. Accessories tells about each change of a slot, so nothing here runs on a tick.
 */
final class AccessoriesSlots {
    private AccessoriesSlots() {
    }

    static void register() {
        ChaptersExtensions.registerSlots(AccessoriesSlots::of);
        CanEquipCallback.EVENT.register(AccessoriesSlots::canEquip);
        AccessoryChangeCallback.EVENT.register(AccessoriesSlots::onChanged);
    }

    /** The equipped items and the ones worn for their looks only. */
    private static List<IItemHandlerModifiable> of(ServerPlayer player) {
        List<IItemHandlerModifiable> slots = new ArrayList<>();
        AccessoriesCapability worn = AccessoriesCapability.get(player);
        if (worn != null) {
            for (AccessoriesContainer type : worn.getContainers().values()) {
                slots.add(new InvWrapper(type.getAccessories()));
                slots.add(new InvWrapper(type.getCosmeticAccessories()));
            }
        }
        return slots;
    }

    /** On both sides: the client then does not show the item in the slot for a moment. */
    private static TriState canEquip(ItemStack stack, SlotReference slot) {
        return slot.entity() instanceof Player player && InventoryAuditor.refusesWearing(player, stack)
                ? TriState.FALSE
                : TriState.DEFAULT;
    }

    /** For what fills a slot without asking, such as a command or a mod. */
    private static void onChanged(ItemStack before, ItemStack now, SlotReference slot, SlotStateChange change) {
        if (slot.entity() instanceof ServerPlayer player && !now.isEmpty()) {
            InventoryAuditor.auditExtraSlotsOnChange(player);
        }
    }
}
