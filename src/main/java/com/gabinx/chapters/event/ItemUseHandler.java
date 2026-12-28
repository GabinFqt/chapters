package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;

/**
 * Refuses the use of a locked item at once ({@code preventUse}), on the server and predicted on the client. Only the
 * item in the acting hand counts: this is not a block or entity lock.
 */
public final class ItemUseHandler {
    /** Slots where an item works just by being there. The main hand is not one: holding is the inventory's business. */
    private static final EquipmentSlot[] WORN_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};

    private ItemUseHandler() {
    }

    /** High priority, so a locked item is refused before another mod's handler acts on it. */
    public static void register(IEventBus bus) {
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onUseInAir);
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onUseOnBlock);
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onUseOnEntity);
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onUseOnEntityPart);
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onStartUsing);
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onUseTotem);
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onAttack);
        bus.addListener(EventPriority.HIGH, ItemUseHandler::onHitBlock);
        bus.addListener(ItemUseHandler::onEquipmentChange);
    }

    private static void onUseInAir(PlayerInteractEvent.RightClickItem event) {
        refuseIfLocked(event, event.getEntity(), event.getItemStack());
    }

    /**
     * Fires for each step of a right click on a block. Passing every step with an item acts like an empty hand, so a
     * chest or a lever still answers while a locked item is held. Only the block step may answer "try with an empty
     * hand": the game ends the whole click when the step before it returns anything but {@code PASS}.
     */
    private static void onUseOnBlock(UseItemOnBlockEvent event) {
        if (refuseIfLocked(event, event.getPlayer(), event.getItemStack())) {
            event.setCancellationResult(event.getUsePhase() == UseItemOnBlockEvent.UsePhase.BLOCK
                    ? InteractionResult.TRY_WITH_EMPTY_HAND
                    : InteractionResult.PASS);
        }
    }

    private static void onUseOnEntity(PlayerInteractEvent.EntityInteract event) {
        refuseIfLocked(event, event.getEntity(), event.getItemStack());
    }

    private static void onUseOnEntityPart(PlayerInteractEvent.EntityInteractSpecific event) {
        refuseIfLocked(event, event.getEntity(), event.getItemStack());
    }

    /** Catches mods that start the use themselves, without a right click event. */
    private static void onStartUsing(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player) {
            refuseIfLocked(event, player, event.getItem());
        }
    }

    private static void onUseTotem(LivingUseTotemEvent event) {
        if (event.getEntity() instanceof Player player) {
            refuseIfLocked(event, player, event.getTotem());
        }
    }

    private static void onAttack(AttackEntityEvent event) {
        refuseIfLocked(event, event.getEntity(), event.getEntity().getMainHandItem());
    }

    /** A spear stab goes through no attack event. The client does not predict this refusal, so the server tells the player. */
    public static boolean refusesStab(LivingEntity attacker, EquipmentSlot hand) {
        if (!(attacker instanceof ServerPlayer player)) {
            return false;
        }
        ItemStack weapon = player.getItemBySlot(hand);
        if (!LockResolver.isUseLocked(player, weapon)) {
            return false;
        }
        tellLocked(player, weapon);
        return true;
    }

    private static void onHitBlock(PlayerInteractEvent.LeftClickBlock event) {
        // An abort only clears the breaking progress: refusing it would leave the cracks on the block.
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.ABORT) {
            refuseIfLocked(event, event.getEntity(), event.getItemStack());
        }
    }

    private static boolean refuseIfLocked(ICancellableEvent event, Player player, ItemStack stack) {
        if (!LockResolver.isUseLocked(player, stack)) {
            return false;
        }
        event.setCanceled(true);
        // The client predicts the same refusal and tells the player itself: a held button would send a packet per try.
        if (player.level().isClientSide()) {
            tellLocked(player, stack);
        }
        return true;
    }

    /** Server only. Fires for every living entity, so the cheap checks come first. */
    private static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot() != EquipmentSlot.MAINHAND) {
            takeOffIfLocked(player, event.getSlot());
        }
    }

    /** Takes off everything the player wears or holds in the offhand and may not use. */
    static void takeOffLocked(ServerPlayer player) {
        for (EquipmentSlot slot : WORN_SLOTS) {
            takeOffIfLocked(player, slot);
        }
    }

    private static void takeOffIfLocked(ServerPlayer player, EquipmentSlot slot) {
        ItemStack worn = player.getItemBySlot(slot);
        if (!LockResolver.isUseLocked(player, worn)) {
            return;
        }
        // The equipment event still reads the worn stack after us, so move a copy and leave that object whole.
        ItemStack moved = worn.copy();
        player.setItemSlot(slot, ItemStack.EMPTY);
        if (!LockResolver.isRestricted(player, moved, Restriction.INVENTORY)) {
            // Takes what fits out of the stack.
            player.getInventory().add(moved);
        }
        if (!moved.isEmpty()) {
            ItemStack left = InventoryAuditor.dropLocked(player, moved);
            if (!left.isEmpty()) {
                player.setItemSlot(slot, left);
            }
        }
        tellLocked(player, worn);
    }

    private static void tellLocked(Player player, ItemStack stack) {
        player.sendOverlayMessage(Component.translatable("chapters.item.locked", stack.getHoverName()));
    }
}
