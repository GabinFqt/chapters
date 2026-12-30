package com.gabinx.chapters.event;

import com.gabinx.chapters.ChaptersRegistries;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.OwnerStages;
import com.gabinx.chapters.stage.ServerState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.concurrent.atomic.AtomicReference;

/**
 * Remembers who placed the machines that {@link com.gabinx.chapters.stage.StationGate} and {@link GenericGate} check. The owner is stored even
 * when nothing is locked yet, so a lock added later applies to it.
 */
public final class MachineOwnerHandler {
    /** The last click on a machine in this tick, while nobody knows whether it used the machine. */
    private static final ServerState.Part<AtomicReference<Click>> CLICK = ServerState.part(AtomicReference::new);

    private MachineOwnerHandler() {
    }

    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        // Some machines place the block in hand next to them when they are clicked. That takes the item, but not to put it in.
        CLICK.get().updateAndGet(click -> click != null && click.player == event.getEntity() ? null : click);
        BlockEntity placed = event.getLevel().getBlockEntity(event.getPos());
        if (placed == null || !MachineOwners.remembers(placed)) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer player) {
            MachineOwners.setOwner(placed, player);
        }
        // Still nobody when something else placed it, or a fake player whose owner is not known.
        MachineOwners.resolve(placed);
    }

    /**
     * A click that goes to a machine. What the machine does with it shows a moment later: see {@link #settle}.
     *
     * @param slot   of the inventory, for the hand that clicked
     * @param before what was in that hand
     */
    private record Click(ServerPlayer player, BlockEntity machine, int slot, ItemStack before) {
        /** Taking something out by hand is no use of it, and neither is a click that does nothing. */
        boolean putSomethingIn() {
            ItemStack now = player.getInventory().getItem(slot);
            return !before.isEmpty() && (!ItemStack.isSameItem(before, now) || now.getCount() < before.getCount());
        }
    }

    /**
     * Fires for each step of a right click. A sneaking player with an item in hand never reaches the step of the block:
     * they place something against it.
     */
    public static void onClick(UseItemOnBlockEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || player.isFakePlayer()) {
            return;
        }
        // Also before the item acts by itself: what it uses up then does not go into the machine.
        settle();
        if (event.getUsePhase() != UseItemOnBlockEvent.UsePhase.BLOCK) {
            return;
        }
        BlockEntity clicked = event.getLevel().getBlockEntity(event.getPos());
        BlockEntity machine = clicked == null ? null : MachineOwners.wholeOf(clicked);
        if (machine != null && MachineOwners.remembers(machine)) {
            //? if <26 {
            int slot = event.getHand() == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
            //?} else {
            /*int slot = event.getHand() == InteractionHand.MAIN_HAND ? player.getInventory().getSelectedSlot() : Inventory.SLOT_OFFHAND;
            *///?}
            CLICK.get().set(new Click(player, machine, slot, event.getItemStack().copy()));
        }
    }

    /** Last, once a locked screen has been closed again. */
    public static void onOpened(PlayerContainerEvent.Open event) {
        Click click = CLICK.get().get();
        if (click != null && click.player == event.getEntity() && click.player.containerMenu == event.getContainer()) {
            CLICK.get().set(null);
            MachineOwners.onUsedBy(click.machine, click.player);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        settle();
    }

    private static void settle() {
        Click click = CLICK.get().getAndSet(null);
        if (click != null && click.putSomethingIn()) {
            MachineOwners.onUsedBy(click.machine, click.player);
        }
    }

    /** Fires on autosave and on logout, right after the player file is written, so both files tell the same story. */
    public static void onPlayerSaved(PlayerEvent.SaveToFile event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            OwnerStages.get(player.level().getServer()).refresh(
                    player.getUUID(), player.getData(ChaptersRegistries.PLAYER_STAGES).view());
        }
    }
}
