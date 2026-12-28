package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import org.jetbrains.annotations.Nullable;

public final class PickupHandler {
    private PickupHandler() {
    }

    private static final int THROW_DELAY = 40;

    /** Locked for its player, and given a delay for the time of the event. */
    @Nullable
    private static ItemEntity delayed;

    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, PickupHandler::onPickup);
        bus.addListener(EventPriority.LOWEST, PickupHandler::afterPickup);
    }

    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        ItemEntity entity = event.getItemEntity();
        if (!Exemptions.isFree(player)
                && (LockResolver.isRestricted(player, entity.getItem(), Restriction.PICKUP)
                        || isPutBackByLock(player, entity))) {
            event.setCanPickup(TriState.FALSE);
            // A backpack with a pickup upgrade takes the item in this same event and only looks at the delay.
            if (!entity.hasPickUpDelay()) {
                entity.setPickUpDelay(1);
                delayed = entity;
            }
        } else if (event.canPickup().isDefault()
                && InventoryAuditor.isKeptForOwner(entity)
                && !wasJustThrown(entity)
                && isKeptFor(player, entity)) {
            event.setCanPickup(TriState.TRUE);
        }
    }

    static void forgetServer() {
        delayed = null;
    }

    /** Gives the item its delay back, or a player who may take it would have to wait. */
    static void afterPickup(ItemEntityPickupEvent.Pre event) {
        if (delayed != null) {
            delayed.setPickUpDelay(0);
            delayed = null;
        }
    }

    /** The two seconds that any thrown item takes: the endless delay of this one does not count them. */
    private static boolean wasJustThrown(ItemEntity entity) {
        return entity.hasPickUpDelay() && entity.tickCount < THROW_DELAY;
    }

    /**
     * The game reserves a stack for one player, and this one has a pickup delay that never ends. Team mates share
     * their stages, so they may help themselves too.
     */
    private static boolean isKeptFor(ServerPlayer player, ItemEntity entity) {
        return player.getUUID().equals(entity.getTarget())
                || EffectiveStages.sharesStages(player, entity.getTarget());
    }

    /**
     * With {@code preventPickup: false} and {@code dropFromInventory: true}, a stack the inventory drop has thrown out
     * would come back and be thrown out again, forever. It stays on the ground until the item is unlocked.
     */
    private static boolean isPutBackByLock(ServerPlayer player, ItemEntity entity) {
        return InventoryAuditor.wasDroppedByLock(entity)
                && LockResolver.isRestricted(player, entity.getItem(), Restriction.INVENTORY);
    }
}
