package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StructureLocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

//? if >=26 {
/*import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
*///?}

/**
 * Locked structures: a player does not break, place, click or open anything inside their pieces. Walking in is
 * the matter of {@link StructureEntryHandler}, and only for a pack that asks for it.
 * <p>
 * Server only. A client does not know where structures are, so what it did on its own is put right after the refusal.
 */
public final class StructureLockHandler {
    private StructureLockHandler() {
    }

    /** Same priority as {@link BlockLockHandler}, for the same reason. */
    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, StructureLockHandler::onBroken);
        bus.addListener(EventPriority.HIGH, StructureLockHandler::onPlaced);
        bus.addListener(EventPriority.HIGH, StructureLockHandler::onHit);
        bus.addListener(EventPriority.HIGH, StructureLockHandler::onUse);
        bus.addListener(EventPriority.HIGH, StructureLockHandler::onEntityHit);
        bus.addListener(EventPriority.HIGH, StructureLockHandler::onEntityUse);
        bus.addListener(EventPriority.HIGH, StructureLockHandler::onEntityUseAt);
    }

    //? if <26 {
    private static void onBroken(BlockEvent.BreakEvent event) {
    //?} else {
    /*private static void onBroken(BreakBlockEvent event) {
    *///?}
        if (refuses(event.getPlayer(), event.getPos(), Restriction.BREAK)) {
            event.setCanceled(true);
        }
    }

    private static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (hasNoLocks() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        List<BlockSnapshot> placed = event instanceof BlockEvent.EntityMultiPlaceEvent several
                ? several.getReplacedBlockSnapshots()
                : List.of(event.getBlockSnapshot());
        for (BlockSnapshot snapshot : placed) {
            if (refuses(player, snapshot.getPos(), Restriction.PLACE)) {
                event.setCanceled(true);
                BlockLockHandler.sendHands(player);
                return;
            }
        }
    }

    /** Says it at the first hit, not when the block would come off. The hit itself goes on: {@link #onBroken} decides. */
    private static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || hasNoLocks()) {
            return;
        }
        refuses(event.getEntity(), event.getPos(), Restriction.BREAK);
        if (StructureLocks.lockedAt(event.getEntity(), event.getPos(), Restriction.INTERACT) != null) {
            event.setUseBlock(TriState.FALSE);
        }
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (hasNoLocks() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState state = event.getLevel().getBlockState(pos);
        boolean opens = state.getMenuProvider(event.getLevel(), pos) != null;
        ResourceLocation structure =
                StructureLocks.lockedAt(player, pos, opens ? Restriction.OPEN : Restriction.INTERACT);
        if (structure == null) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (held.getItem() instanceof BlockItem) {
            // The block can still go against this one, if its own place is free.
            event.setUseBlock(TriState.FALSE);
            return;
        }
        event.setCanceled(true);
        // Who eats or draws a bow in front of a wall did not mean the wall.
        if (event.getHand() == InteractionHand.MAIN_HAND && (opens || held.getUseDuration(player) == 0)) {
            LockMessages.structure(player, structure);
        }
    }

    private static void onEntityHit(AttackEntityEvent event) {
        refuseEntity(event, event.getEntity(), event.getTarget(), Restriction.BREAK);
    }

    private static void onEntityUse(PlayerInteractEvent.EntityInteract event) {
        refuseUse(event, event.getEntity(), event.getTarget());
    }

    private static void onEntityUseAt(PlayerInteractEvent.EntityInteractSpecific event) {
        refuseUse(event, event.getEntity(), event.getTarget());
    }

    private static void refuseUse(ICancellableEvent event, Player player, Entity target) {
        refuseEntity(event, player, target, target instanceof ContainerEntity ? Restriction.OPEN : Restriction.INTERACT);
    }

    /** What stands for a block: a minecart with a chest, a picture, an item frame and what it shows. Mobs are free. */
    private static void refuseEntity(ICancellableEvent event, Player player, Entity target, Restriction restriction) {
        if ((target instanceof ContainerEntity || target instanceof BlockAttachedEntity)
                && refuses(player, target.blockPosition(), restriction)) {
            event.setCanceled(true);
        }
    }

    /** From the hooks in {@code BucketItem}, which fires no event for the block it changes. */
    public static boolean refusesBucket(@Nullable Player player, BlockPos pos, Restriction restriction) {
        if (!(player instanceof ServerPlayer serverPlayer) || !refuses(serverPlayer, pos, restriction)) {
            return false;
        }
        BlockLockHandler.sendHands(serverPlayer);
        //? if <26 {
        serverPlayer.connection.send(new ClientboundBlockUpdatePacket(serverPlayer.serverLevel(), pos));
        //?} else {
        /*serverPlayer.connection.send(new ClientboundBlockUpdatePacket(serverPlayer.level(), pos));
        *///?}
        return true;
    }

    private static boolean refuses(Player player, BlockPos pos, Restriction restriction) {
        ResourceLocation structure = StructureLocks.lockedAt(player, pos, restriction);
        if (structure == null) {
            return false;
        }
        LockMessages.structure((ServerPlayer) player, structure);
        return true;
    }

    private static boolean hasNoLocks() {
        return StageManager.get().book().hasNoLocks(ContentKind.STRUCTURE);
    }
}
