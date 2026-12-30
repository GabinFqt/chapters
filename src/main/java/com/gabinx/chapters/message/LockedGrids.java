package com.gabinx.chapters.message;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/**
 * A crafting grid, a smithing table or a stonecutter whose result a lock has emptied looks like a wrong recipe, so the
 * player is told. Not at once: on the way to a large recipe, a grid often holds a smaller one for a moment. The message
 * comes when the grid has rested.
 */
public final class LockedGrids {
    private static final int REST_TICKS = 10;

    /** By player, server thread only. */
    private static final ServerState.Part<Map<UUID, Refused>> WAITING = ServerState.part(HashMap::new);

    /** @param recipe the locked recipe, or {@code null} when the item itself is locked */
    private record Refused(
            ServerPlayer player,
            AbstractContainerMenu menu,
            ItemStack result,
            @Nullable ResourceLocation recipe,
            BooleanSupplier stillLocked,
            int tick) {
    }

    private LockedGrids() {
    }

    /** The grid of the player holds something else now. */
    public static void changed(ServerPlayer player) {
        WAITING.get().remove(player.getUUID());
    }

    /** @param recipe the locked recipe, or {@code null} when the item itself is locked */
    public static void refused(
            ServerPlayer player, AbstractContainerMenu menu, ItemStack result, @Nullable ResourceLocation recipe) {
        ItemStack kept = result.copy();
        refused(player, menu, kept, recipe, () -> recipe == null
                ? LockResolver.isRestricted(player, kept, Restriction.CRAFT)
                : LockResolver.isRecipeRestricted(player, recipe, Restriction.CRAFT));
    }

    /** Empties the result of a smithing table or a stonecutter when the player may not craft it. */
    public static void clearLockedStation(ServerPlayer player, AbstractContainerMenu menu, int resultSlot) {
        changed(player);
        Slot slot = menu.getSlot(resultSlot);
        if (!StationGate.isLockedResult(player, slot)) {
            return;
        }
        ItemStack result = slot.getItem().copy();
        ResourceLocation used = ((ResultContainer) slot.container).getRecipeUsed().id();
        boolean itemLocked = LockResolver.isRestricted(player, result, Restriction.STATION);
        StationGate.clearLockedResult(player, menu, resultSlot);
        refused(player, menu, result, itemLocked ? null : used, () -> !StationGate.mayCraft(player, used, result));
    }

    private static void refused(
            ServerPlayer player,
            AbstractContainerMenu menu,
            ItemStack result,
            @Nullable ResourceLocation recipe,
            BooleanSupplier stillLocked) {
        WAITING.get().put(player.getUUID(),
                new Refused(player, menu, result, recipe, stillLocked, player.level().getServer().getTickCount()));
    }

    static void onServerTick(ServerTickEvent.Post event) {
        Map<UUID, Refused> waiting = WAITING.get();
        if (waiting.isEmpty()) {
            return;
        }
        int now = event.getServer().getTickCount();
        waiting.values().removeIf(refused -> {
            if (now - refused.tick < REST_TICKS) {
                return false;
            }
            tell(refused);
            return true;
        });
    }

    private static void tell(Refused refused) {
        ServerPlayer player = refused.player;
        // A closed grid gives its items back without a word to the menu.
        if (player.containerMenu != refused.menu || !refused.stillLocked.getAsBoolean()) {
            return;
        }
        if (refused.recipe == null) {
            LockMessages.craft(player, refused.result);
        } else {
            LockMessages.recipe(player, refused.result, refused.recipe);
        }
    }

    static void forget(UUID player) {
        WAITING.get().remove(player);
    }
}
