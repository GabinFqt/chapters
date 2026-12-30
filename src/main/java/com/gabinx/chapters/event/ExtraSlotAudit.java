package com.gabinx.chapters.event;

import com.gabinx.chapters.api.extension.ExtraSlots;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.Extensions;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;

/** Locked items in the slots that other mods give to a player, such as those of Curios. */
// The older kind of item handler is the one of ExtraSlots.
//? if <26 {
public final class ExtraSlotAudit {
//?} else {
/*@SuppressWarnings("removal")
public final class ExtraSlotAudit {
*///?}
    private ExtraSlotAudit() {
    }

    static List<IItemHandlerModifiable> slotsOf(ServerPlayer player) {
        List<IItemHandlerModifiable> all = new ArrayList<>();
        for (ExtraSlots slots : Extensions.slots()) {
            all.addAll(slots.of(player));
        }
        return all;
    }

    /**
     * Whether a player may not have {@code stack} in a slot of another mod, where an item works just by being there.
     * On the client only {@code preventUse} is known.
     */
    public static boolean refusesWearing(Player player, ItemStack stack) {
        return LockResolver.isUseLocked(player, stack)
                || player instanceof ServerPlayer serverPlayer
                        && !LockResolver.isFree(player)
                        && LockResolver.isRestricted(serverPlayer, stack, Restriction.INVENTORY);
    }

    /** Before the first check after a login, a team may still be loading: that check then looks at these slots too. */
    public static void auditOnChange(ServerPlayer player) {
        if (CarriedContainers.knows(player)) {
            audit(player);
        }
    }

    /** The same as for armour: a stack the player may hold goes to the inventory, any other one is thrown out. */
    public static void audit(ServerPlayer player) {
        if (StageManager.get().book().hasNoItemOrFluidLocks()
                || LockResolver.isFree(player)
                || EffectiveStages.areOutOfReach()) {
            return;
        }
        for (IItemHandlerModifiable slots : slotsOf(player)) {
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                ItemStack worn = slots.getStackInSlot(slot);
                if (worn.isEmpty() || !refusesWearing(player, worn)) {
                    continue;
                }
                int index = slot;
                LockedDrops.takeOut(player, SlotAccess.of(
                        () -> slots.getStackInSlot(index), stack -> slots.setStackInSlot(index, stack)));
                LockMessages.use(player, worn);
            }
        }
    }
}
