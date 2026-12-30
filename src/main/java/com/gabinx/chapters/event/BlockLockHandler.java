package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

//? if <26 {
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
//?} else {
/*import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
*///?}

/**
 * Locked blocks: a player does not place, break or click them. Only what a player does counts. Explosions, pistons,
 * dispensers and hoppers have none, and a block that falls off because its support is gone is not broken by anybody.
 * <p>
 * The client refuses the same clicks from the mirrored indices, so nothing flashes on its screen.
 */
public final class BlockLockHandler {
    /** The container id with which a packet names a slot of the inventory, whatever screen is open. */
    //? if <26 {
    private static final int INVENTORY = -2;

    //?}
    private BlockLockHandler() {
    }

    /** High priority, so a locked block is refused before another mod's handler acts on it. */
    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, BlockLockHandler::onPlaced);
        bus.addListener(EventPriority.HIGH, BlockLockHandler::onBroken);
        bus.addListener(EventPriority.HIGH, BlockLockHandler::onHit);
        bus.addListener(EventPriority.HIGH, BlockLockHandler::onUse);
        // Last, to see what other mods make of the block.
        bus.addListener(EventPriority.LOWEST, BlockLockHandler::onChangedByTool);
    }

    /**
     * From the hook in {@link BlockItem}, on both sides, before anything is placed.
     *
     * @param player {@code null} for a dispenser
     */
    public static boolean mayPlace(@Nullable Player player, Block block) {
        if (player == null || !LockResolver.isBlockLocked(player, block, Restriction.PLACE)) {
            return true;
        }
        refusePlacing(player, block);
        return false;
    }

    /** Server only. For what no block item places, such as a fire from a fire charge. The game takes the block away. */
    private static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        List<BlockSnapshot> placed = event instanceof BlockEvent.EntityMultiPlaceEvent several
                ? several.getReplacedBlockSnapshots()
                : List.of(event.getBlockSnapshot());
        for (BlockSnapshot snapshot : placed) {
            Block block = snapshot.getCurrentState().getBlock();
            // A campfire that is lit was there before.
            if (!snapshot.getState().is(block) && LockResolver.isBlockLocked(player, block, Restriction.PLACE)) {
                event.setCanceled(true);
                refusePlacing(player, block);
                return;
            }
        }
    }

    /** An axe on a log, a hoe on dirt. On both sides and before the tool is worn, which the game would not undo. */
    private static void onChangedByTool(BlockEvent.BlockToolModificationEvent event) {
        Player player = event.getPlayer();
        if (player == null || !LockResolver.hasLocks(player, ContentKind.BLOCK)) {
            return;
        }
        BlockState before = event.getState();
        BlockState after = event.getFinalState() == before
                ? before.getBlock().getToolModifiedState(before, event.getContext(), event.getItemAbility(), true)
                : event.getFinalState();
        if (after == null || after.is(before.getBlock())
                || !LockResolver.isBlockLocked(player, after.getBlock(), Restriction.PLACE)) {
            return;
        }
        event.setCanceled(true);
        if (!event.isSimulated()) {
            LockMessages.place(player, after.getBlock());
        }
    }

    /**
     * The game sends the blocks around a click again, but not the stack: a client that has placed the block on its own
     * would go on with one item less.
     */
    private static void refusePlacing(Player player, Block block) {
        LockMessages.place(player, block);
        if (player instanceof ServerPlayer serverPlayer) {
            sendHands(serverPlayer);
        }
    }

    static void sendHands(ServerPlayer player) {
        //? if <26 {
        sendSlot(player, player.getInventory().selected);
        //?} else {
        /*sendSlot(player, player.getInventory().getSelectedSlot());
        *///?}
        sendSlot(player, Inventory.SLOT_OFFHAND);
    }

    private static void sendSlot(ServerPlayer player, int slot) {
        //? if <26 {
        player.connection.send(
                new ClientboundContainerSetSlotPacket(INVENTORY, 0, slot, player.getInventory().getItem(slot)));
        //?} else {
        /*player.connection.send(new ClientboundSetPlayerInventoryPacket(slot, player.getInventory().getItem(slot)));
        *///?}
    }

    /** Server only. Tools that break several blocks ask here for each, without a click on it. */
    //? if <26 {
    private static void onBroken(BlockEvent.BreakEvent event) {
    //?} else {
    /*private static void onBroken(BreakBlockEvent event) {
    *///?}
        Block block = event.getState().getBlock();
        if (LockResolver.isBlockLocked(event.getPlayer(), block, Restriction.BREAK)) {
            event.setCanceled(true);
            //? if <26 {
            LockMessages.breaking(event.getPlayer(), block);
            //?} else {
            /*if (event.getPlayer() instanceof ServerPlayer player) {
                // The client may have broken it already: such a tool can work without asking there.
                event.setNotifyClient(true);
                LockMessages.breaking(player, block);
            }
            *///?}
        }
    }

    private static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        // An abort only clears the breaking progress: refusing it would leave the cracks on the block.
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.ABORT) {
            return;
        }
        Player player = event.getEntity();
        Block block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (LockResolver.isBlockLocked(player, block, Restriction.BREAK)) {
            event.setCanceled(true);
            // A held button would send a packet per try, so the client tells its player itself.
            if (player.level().isClientSide()) {
                LockMessages.breaking(player, block);
            }
        } else if (LockResolver.isBlockLocked(player, block, Restriction.INTERACT)) {
            // Some blocks answer a hit: a note block plays, a dragon egg leaves, a drawer gives an item.
            event.setUseBlock(TriState.FALSE);
        }
    }

    /** The block does not answer, and no tool works on it. Another block can still be put against it. */
    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Block block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (!LockResolver.isBlockLocked(player, block, Restriction.INTERACT)) {
            return;
        }
        if (event.getItemStack().getItem() instanceof BlockItem) {
            event.setUseBlock(TriState.FALSE);
            return;
        }
        event.setCanceled(true);
        if (player.level().isClientSide() && event.getHand() == InteractionHand.MAIN_HAND) {
            LockMessages.interact(player, block);
        }
    }
}
