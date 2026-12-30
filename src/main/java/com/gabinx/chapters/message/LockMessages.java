package com.gabinx.chapters.message;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Tells a player in the action bar what a lock has just refused, and which stage opens it. Call it after the refusal:
 * nothing here runs while everything is allowed.
 * <p>
 * The server says the same thing once per second at most, because a held button or a stack under the player's feet
 * refuses again on every tick. A client only talks to itself, so it is not limited.
 */
public final class LockMessages {
    private static final int SAME_AGAIN_TICKS = 20;
    /** Standing on a locked stack is no action of the player: it must not cover another message. */
    private static final int PICKUP_TICKS = 100;

    /** By player, server thread only. */
    private static final ServerState.Part<Map<UUID, Told>> LAST = ServerState.part(HashMap::new);

    private record Told(String what, Object subject, int tick) {
    }

    private LockMessages() {
    }

    /** The item cannot be used, worn or moved. */
    public static void use(Player player, ItemStack stack) {
        tell(player, "use", stack.getItem(), stack.getHoverName(), LockResolver.stagesUnlockingItem(player, stack));
    }

    /** The item cannot be crafted. */
    public static void craft(ServerPlayer player, ItemStack stack) {
        tell(player, "craft", stack.getItem(), stack.getHoverName(), LockResolver.stagesUnlockingItem(player, stack));
    }

    /** The item is free, and this recipe for it is not. */
    public static void recipe(ServerPlayer player, ItemStack result, ResourceLocation recipeId) {
        tell(player, "recipe", result.getItem(), result.getHoverName(),
                LockResolver.stagesUnlockingRecipe(player, recipeId));
    }

    /** The chemical cannot be moved. Mekanism knows its name. */
    public static void chemical(ServerPlayer player, ResourceLocation chemical, Component name) {
        tell(player, "fluid", chemical, name, LockResolver.stagesUnlocking(player, ContentKind.CHEMICAL, chemical));
    }

    /** What lies there, as an item or as an arrow in a block, cannot be picked up. */
    public static void pickup(ServerPlayer player, ItemStack stack) {
        tell(player, "pickup", stack.getItem(), stack.getHoverName(), LockResolver.stagesUnlockingItem(player, stack));
    }

    /** The item left the inventory, where the player may not keep it. */
    public static void thrownOut(ServerPlayer player, ItemStack stack) {
        tell(player, "thrown_out", stack.getItem(), stack.getHoverName(), LockResolver.stagesUnlockingItem(player, stack));
    }

    public static void fluid(Player player, Fluid fluid) {
        tell(player, "fluid", fluid, fluid.getFluidType().getDescription(), LockResolver.stagesUnlockingFluid(player, fluid));
    }

    /** The entity took no damage from the player. */
    public static void attack(Player player, Entity target) {
        entity(player, "attack", target);
    }

    /** The entity did not answer a right click. */
    public static void interact(Player player, Entity target) {
        entity(player, "interact", target);
    }

    private static void entity(Player player, String what, Entity target) {
        EntityType<?> type = target.getType();
        tell(player, what, type, type.getDescription(),
                LockResolver.stagesUnlocking(player, ContentKind.ENTITY, EntityType.getKey(type)));
    }

    public static void travel(ServerPlayer player, ResourceLocation dimension) {
        tell(player, "travel", dimension, Component.literal(dimension.toString()),
                LockResolver.stagesUnlockingDimension(player, dimension));
    }

    /** @param what {@code place}, {@code break} or {@code interact_block} */
    private static void block(Player player, String what, Block block) {
        tell(player, what, block, block.getName(), LockResolver.stagesUnlockingBlock(player, block));
    }

    public static void place(Player player, Block block) {
        block(player, "place", block);
    }

    public static void breaking(Player player, Block block) {
        block(player, "break", block);
    }

    public static void interact(Player player, Block block) {
        block(player, "interact_block", block);
    }

    /** @param title what the screen would have shown at its top */
    public static void screen(ServerPlayer player, ResourceLocation menuType, Component title) {
        tell(player, "screen", menuType, title, LockResolver.stagesUnlocking(player, ContentKind.SCREEN, menuType));
    }

    /** The player may not touch what is inside the structure. */
    public static void structure(ServerPlayer player, ResourceLocation structure) {
        tell(player, "structure", structure, Component.literal(structure.toString()),
                LockResolver.stagesUnlocking(player, ContentKind.STRUCTURE, structure));
    }

    /** The player was put back outside the structure. */
    public static void entering(ServerPlayer player, ResourceLocation structure) {
        tell(player, "enter", structure, Component.literal(structure.toString()),
                LockResolver.stagesUnlocking(player, ContentKind.STRUCTURE, structure));
    }

    /** The player was sent out of a dimension. */
    public static void ejected(ServerPlayer player, ResourceLocation dimension) {
        tell(player, "ejected", dimension, Component.literal(dimension.toString()),
                LockResolver.stagesUnlockingDimension(player, dimension));
    }

    static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!event.canPickup().isFalse()
                || !(event.getPlayer() instanceof ServerPlayer player)
                || LockResolver.isFree(player)) {
            return;
        }
        Told last = LAST.get().get(player.getUUID());
        if (last != null && player.level().getServer().getTickCount() - last.tick < PICKUP_TICKS) {
            return;
        }
        ItemStack stack = event.getItemEntity().getItem();
        // Another mod can refuse a pickup too.
        if (LockResolver.isRestricted(player, stack, Restriction.PICKUP)
                || LockResolver.isRestricted(player, stack, Restriction.INVENTORY)) {
            pickup(player, stack);
        }
    }

    private static void tell(Player player, String what, Object subject, Component name, Set<ResourceLocation> stages) {
        // It can carry the id of a real player, who would then miss the same message about their own action.
        if (player.isFakePlayer()) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer && !isNews(serverPlayer, what, subject)) {
            return;
        }
        //? if <26 {
        player.displayClientMessage(text(what, name, StageNames.anyOf(stages, player.level().isClientSide())), true);
        //?} else {
        /*player.sendOverlayMessage(text(what, name, StageNames.anyOf(stages, player.level().isClientSide())));
        *///?}
    }

    static Component text(String what, Component name, @Nullable Component stages) {
        Component refused = Component.translatable("chapters.refused." + what, name);
        return stages == null ? refused : Component.translatable("chapters.refused.needs", refused, stages);
    }

    private static boolean isNews(ServerPlayer player, String what, Object subject) {
        int now = player.level().getServer().getTickCount();
        Told last = LAST.get().get(player.getUUID());
        if (last != null && last.what.equals(what) && last.subject.equals(subject) && now - last.tick < SAME_AGAIN_TICKS) {
            return false;
        }
        LAST.get().put(player.getUUID(), new Told(what, subject, now));
        return true;
    }

    static void forget(UUID player) {
        LAST.get().remove(player);
    }
}
