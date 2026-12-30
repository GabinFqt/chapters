package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

//? if <26 {
import net.neoforged.neoforge.items.ComponentItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
//?} else {
/*import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.item.ItemAccessItemHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
*///?}

/**
 * What a player carries inside a shulker box, a bundle or a backpack counts as carried ({@code checkCarriedContainers}):
 * a locked stack in there is thrown out like one in the inventory. The container itself stays.
 * <p>
 * Nothing opens a container on every tick. The game's own containers keep their content in an immutable component, so
 * the check of each second compares one reference and looks inside only when it is a new one. Other containers, such as
 * backpacks, say nothing when they change: they are opened when a screen closes, when one is picked up, at the first
 * check after a login, and when locks or stages change.
 */
// The older kind of item handler is the one of ExtraSlots.
//? if <26 {
public final class CarriedContainers {
//?} else {
/*@SuppressWarnings("removal")
public final class CarriedContainers {
*///?}
    /** Containers to leave alone, such as a bag that opens a storage shared between players. */
    public static final TagKey<Item> UNCHECKED = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "unchecked_containers"));

    private static final int MAX_DEPTH = 4;

    /** By online player, the content component each inventory slot had when it was last opened. */
    private static final ServerState.Part<Map<UUID, Object[]>> SEEN = ServerState.part(HashMap::new);

    private CarriedContainers() {
    }

    /** Whether the player has been checked since they logged in. */
    static boolean knows(ServerPlayer player) {
        return SEEN.get().containsKey(player.getUUID());
    }

    static void forget(ServerPlayer player) {
        SEEN.get().remove(player.getUUID());
    }

    /** A menu holds its own view of the container it shows, so nothing is moved behind its back: it is closed first. */
    public static void onMenuClosed(PlayerContainerEvent.Close event) {
        // A player who leaves closes their menu after their file was written: a stack thrown now would be there twice.
        if (event.getEntity() instanceof ServerPlayer player && !player.hasDisconnected() && !player.isRemoved()) {
            ExtraSlotAudit.audit(player);
            open(player);
        }
    }

    public static void onPickedUp(ItemEntityPickupEvent.Post event) {
        if (event.getPlayer() instanceof ServerPlayer player
                && !event.getOriginalStack().isComponentsPatchEmpty()
                && handlerOf(event.getOriginalStack()) != null) {
            checkAll(player);
        }
    }

    /** Every second: a flag for each stack, and a reference for each container of the game. */
    static void checkChanged(ServerPlayer player) {
        Object[] seen = SEEN.get().get(player.getUUID());
        if (seen == null || isOff(player) || hasMenuOpen(player)) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < seen.length && slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isComponentsPatchEmpty()) {
                continue;
            }
            Object content = contentOf(stack);
            if (content != null && content != seen[slot]) {
                new Search(player).empty(stack, 0);
                seen[slot] = contentOf(stack);
            }
        }
    }

    /** Opens every container the player carries or wears, unless a menu is open: closing it does the same. */
    static void checkAll(ServerPlayer player) {
        SEEN.get().computeIfAbsent(player.getUUID(), id -> new Object[player.getInventory().getContainerSize()]);
        if (!hasMenuOpen(player)) {
            open(player);
        }
    }

    private static void open(ServerPlayer player) {
        if (isOff(player)) {
            return;
        }
        Search search = new Search(player);
        Inventory inventory = player.getInventory();
        Object[] seen = SEEN.get().get(player.getUUID());
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            search.empty(stack, 0);
            if (seen != null && slot < seen.length) {
                seen[slot] = contentOf(stack);
            }
        }
        for (IItemHandler slots : ExtraSlotAudit.slotsOf(player)) {
            for (int slot = 0; slot < slots.getSlots(); slot++) {
                search.empty(slots.getStackInSlot(slot), 0);
            }
        }
    }

    private static boolean isOff(ServerPlayer player) {
        return !ChaptersConfig.checkCarriedContainers()
                || StageManager.get().book().hasNoItemOrFluidLocks()
                || LockResolver.isFree(player)
                || EffectiveStages.areOutOfReach();
    }

    private static boolean hasMenuOpen(ServerPlayer player) {
        return player.containerMenu != player.inventoryMenu;
    }

    @Nullable
    private static Object contentOf(ItemStack stack) {
        Object bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        return bundle != null ? bundle : stack.get(DataComponents.CONTAINER);
    }

    @Nullable
    //? if <26 {
    private static IItemHandler handlerOf(ItemStack stack) {
        IItemHandler handler = stack.getCapability(Capabilities.ItemHandler.ITEM);
    //?} else {
    /*private static ResourceHandler<ItemResource> handlerOf(ItemStack stack) {
        ItemAccess access = ItemAccess.forStack(stack);
        ResourceHandler<ItemResource> handler = stack.getCapability(Capabilities.Item.ITEM, access);
    *///?}
        if (handler != null) {
            return handler;
        }
        // A chest that a creative player picked with its content, or a box of a mod that offers no handler.
        ItemContainerContents contents = stack.get(DataComponents.CONTAINER);
        //? if <26 {
        return contents == null || contents.getSlots() == 0
                ? null
                : new ComponentItemHandler(stack, DataComponents.CONTAINER, contents.getSlots());
        //?} else {
        /*return contents == null || contents.getSlots() == 0
                ? null
                : new ItemAccessItemHandler(access, DataComponents.CONTAINER, contents.getSlots());
        *///?}
    }

    /** One look into containers for one player, whose stages are read once. */
    private static final class Search {
        private final ServerPlayer player;
        private final Set<ResourceLocation> owned;
        private boolean told;

        private Search(ServerPlayer player) {
            this.player = player;
            this.owned = EffectiveStages.view(player);
        }

        /** Throws out what is locked in {@code container}, and in the containers inside it. */
        private void empty(ItemStack container, int depth) {
            // Without a patch it has the content of a new item, which is none. In a stack of several, one content
            // stands for all of them, so that nothing can be taken out of a single one.
            if (container.isComponentsPatchEmpty()
                    || container.getCount() != 1
                    || depth == MAX_DEPTH
                    || container.is(UNCHECKED)) {
                return;
            }
            BundleContents bundle = container.get(DataComponents.BUNDLE_CONTENTS);
            if (bundle != null) {
                emptyBundle(container, bundle, depth);
                return;
            }
            //? if <26 {
            IItemHandler handler = handlerOf(container);
            //?} else {
            /*ResourceHandler<ItemResource> handler = handlerOf(container);
            *///?}
            if (handler != null) {
                emptyHandler(handler, depth);
            }
        }

        private void emptyBundle(ItemStack container, BundleContents bundle, int depth) {
            //? if <26 {
            List<ItemStack> kept = new ArrayList<>(bundle.size());
            boolean changed = false;
            for (ItemStack inside : bundle.itemsCopy()) {
            //?} else {
            /*List<ItemStackTemplate> kept = new ArrayList<>(bundle.size());
            boolean changed = false;
            for (ItemStack inside : bundle.itemCopyStream().toList()) {
            *///?}
                ItemStack before = inside.copy();
                ItemStack left = throwOut(inside);
                if (!left.isEmpty()) {
                    empty(left, depth + 1);
                    //? if <26 {
                    kept.add(left);
                    //?} else {
                    /*kept.add(ItemStackTemplate.fromNonEmptyStack(left));
                    *///?}
                }
                changed |= !ItemStack.matches(before, left);
            }
            if (changed) {
                container.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(kept));
            }
        }

        //? if <26 {
        private void emptyHandler(IItemHandler handler, int depth) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack inside = handler.getStackInSlot(slot);
                if (inside.isEmpty()) {
        //?} else {
        /*private void emptyHandler(ResourceHandler<ItemResource> handler, int depth) {
            for (int slot = 0; slot < handler.size(); slot++) {
                ItemResource resource = handler.getResource(slot);
                if (resource.isEmpty()) {
        *///?}
                    continue;
                }
                //? if >=26 {
                /*ItemStack inside = resource.toStack();
                *///?}
                if (InventoryAuditor.isForcedOut(inside, owned)) {
                    emptySlot(handler, slot);
                //? if <26 {
                } else if (!inside.isComponentsPatchEmpty() && handler instanceof IItemHandlerModifiable modifiable) {
                    ItemStack nested = inside.copy();
                    empty(nested, depth + 1);
                    if (!ItemStack.matches(nested, inside)) {
                        modifiable.setStackInSlot(slot, nested);
                //?} else {
                /*} else if (!inside.isComponentsPatchEmpty()
                        && handler.getAmountAsInt(slot) == 1
                        && replace(handler, slot, resource, resource, false)) {
                    empty(inside, depth + 1);
                    ItemResource emptied = ItemResource.of(inside);
                    if (!emptied.equals(resource)) {
                        replace(handler, slot, resource, emptied, true);
                *///?}
                    }
                }
            }
        }

        /** A backpack can hold more than one stack in a slot, and can refuse to give anything. */
        //? if <26 {
        private void emptySlot(IItemHandler handler, int slot) {
            while (true) {
                ItemStack inside = handler.getStackInSlot(slot);
                int most = Math.min(inside.getCount(), inside.getMaxStackSize());
                if (inside.isEmpty() || !LockedDrops.hasPlaceFor(player, inside.copyWithCount(most))) {
        //?} else {
        /*private static boolean replace(
                ResourceHandler<ItemResource> handler, int slot, ItemResource old, ItemResource next, boolean commit) {
            try (Transaction transaction = Transaction.openRoot()) {
                boolean done = handler.extract(slot, old, 1, transaction) == 1
                        && handler.insert(slot, next, 1, transaction) == 1;
                if (done && commit) {
                    transaction.commit();
                }
                return done;
            }
        }

        /^* A backpack can hold more than one stack in a slot, and can refuse to give anything. ^/
        private void emptySlot(ResourceHandler<ItemResource> handler, int slot) {
            while (true) {
                ItemResource resource = handler.getResource(slot);
                int most = Math.min(handler.getAmountAsInt(slot), resource.getMaxStackSize());
                if (resource.isEmpty() || !LockedDrops.hasPlaceFor(player, resource.toStack(most))) {
        *///?}
                    return;
                }
                //? if <26 {
                ItemStack taken = handler.extractItem(slot, most, false);
                if (taken.isEmpty()) {
                //?} else {
                /*int taken;
                try (Transaction transaction = Transaction.openRoot()) {
                    taken = handler.extract(slot, resource, most, transaction);
                    transaction.commit();
                }
                if (taken == 0) {
                *///?}
                    return;
                }
                //? if <26 {
                ItemStack left = throwOut(taken);
                if (!left.isEmpty()) {
                    LockedDrops.returnLeftover(player, handler.insertItem(slot, left, false));
                //?} else {
                /*ItemStack left = throwOut(resource.toStack(taken));
                if (!left.isEmpty()) {
                    int back;
                    try (Transaction transaction = Transaction.openRoot()) {
                        back = handler.insert(slot, resource, left.getCount(), transaction);
                        transaction.commit();
                    }
                    LockedDrops.returnLeftover(player, left.copyWithCount(left.getCount() - back));
                *///?}
                    return;
                }
            }
        }

        /** @return what stays: all of it when it is not locked, or when neither the ground nor {@link ReturnedItems} has room */
        private ItemStack throwOut(ItemStack stack) {
            if (!InventoryAuditor.isForcedOut(stack, owned) || !LockedDrops.hasPlaceFor(player, stack)) {
                return stack;
            }
            if (!told) {
                told = true;
                LockMessages.use(player, stack);
            }
            return LockedDrops.drop(player, stack);
        }
    }
}
