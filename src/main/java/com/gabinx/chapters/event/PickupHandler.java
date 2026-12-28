package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

public final class PickupHandler {
    private PickupHandler() {
    }

    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        ItemEntity entity = event.getItemEntity();
        if (LockResolver.isRestricted(player, entity.getItem(), Restriction.PICKUP)
                || isPutBackByLock(player, entity)) {
            event.setCanPickup(TriState.FALSE);
        } else if (event.canPickup().isDefault()
                && InventoryAuditor.wasDroppedByLock(entity)
                && isKeptForATeamMate(player, entity)) {
            event.setCanPickup(TriState.TRUE);
        }
    }

    /**
     * The game reserves a stack for one player. Team mates share their stages, so they may help themselves too. An
     * explicit yes also skips the pickup delay, hence the check.
     */
    private static boolean isKeptForATeamMate(ServerPlayer player, ItemEntity entity) {
        return entity.getTarget() != null
                && !entity.hasPickUpDelay()
                && EffectiveStages.sharesStages(player, entity.getTarget());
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
