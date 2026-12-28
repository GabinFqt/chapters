package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.CraftGate;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

public final class CraftingHandler {
    /** The clicks that take the stack of a slot. The others drag or copy. */
    private static final Set<ClickType> TAKES =
            EnumSet.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW);

    private CraftingHandler() {
    }

    /** For grids of other mods, which may neither hide the result nor go through {@link #refusesTake}. */
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        ItemStack crafted = event.getCrafting();
        boolean itemLocked = !crafted.isEmpty() && LockResolver.isRestricted(player, crafted, Restriction.CRAFT);
        boolean recipeLocked = !crafted.isEmpty()
                && !itemLocked
                && !StageManager.get().recipeStagesIndexView().isEmpty()
                && isCraftingRecipeLocked(player, event.getInventory(), crafted);

        if (!CraftGate.shouldBlock(itemLocked, recipeLocked)) {
            return;
        }

        boolean refundable = givesNothingBack(player, event.getInventory());
        if (removeOutput(player, crafted)) {
            if (refundable) {
                CraftRefund.expect(event.getInventory());
            }
            player.containerMenu.broadcastChanges();
            tellBlocked(player, crafted, itemLocked);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        CraftRefund.settle();
    }

    /**
     * A recipe that gives something back, like the buckets of a cake, may already have put it in the inventory: with
     * the ingredients returned as well, the player would gain it.
     */
    private static boolean givesNothingBack(ServerPlayer player, Container craftMatrix) {
        if (!(craftMatrix instanceof CraftingContainer crafting)) {
            return false;
        }
        CraftingInput input = crafting.asCraftInput();
        return player.level().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level(), lastCraftingRecipe(player))
                .filter(recipe -> recipe.value().getRemainingItems(input).stream().allMatch(ItemStack::isEmpty))
                .isPresent();
    }

    /**
     * Whether a click would take a locked result out of a crafting grid, a smithing table or a stonecutter. They
     * normally hide it, but a result that was already there when the player lost the stage stays until the input
     * changes. Refused before anything moves, so
     * the ingredients stay too.
     */
    public static boolean refusesTake(AbstractContainerMenu menu, int slotId, ClickType clickType, Player clicker) {
        if (!(clicker instanceof ServerPlayer player)) {
            return false;
        }
        // Before the click can take an ingredient out of the grid.
        CraftRefund.settle();
        if (!TAKES.contains(clickType)
                || slotId < 0
                || slotId >= menu.slots.size()
                || StageManager.get().book().hasNoCraftLocks()) {
            return false;
        }
        Slot slot = menu.getSlot(slotId);
        ItemStack result = slot.getItem();
        if (result.isEmpty()) {
            return false;
        }
        if (!(slot instanceof ResultSlot)) {
            if (!StationGate.isLockedResult(player, slot)) {
                return false;
            }
            tellBlocked(player, result, LockResolver.isRestricted(player, result, Restriction.STATION));
            return true;
        }
        boolean itemLocked = LockResolver.isRestricted(player, result, Restriction.CRAFT);
        boolean recipeLocked = !itemLocked
                && slot.container instanceof ResultContainer container
                && container.getRecipeUsed() != null
                && LockResolver.isRecipeRestricted(player, container.getRecipeUsed().id(), Restriction.CRAFT);
        if (!CraftGate.shouldBlock(itemLocked, recipeLocked)) {
            return false;
        }
        tellBlocked(player, result, itemLocked);
        return true;
    }

    private static void tellBlocked(ServerPlayer player, ItemStack stack, boolean itemLocked) {
        String key = itemLocked ? "commands.chapters.craft.blocked" : "commands.chapters.craft.blocked_recipe";
        player.displayClientMessage(Component.translatable(key, stack.getHoverName()), true);
    }

    private static boolean isCraftingRecipeLocked(ServerPlayer player, Container craftMatrix, ItemStack crafted) {
        if (crafted.isEmpty() || !(craftMatrix instanceof CraftingContainer crafting)) {
            return false;
        }
        if (player.level() == null || player.level().isClientSide) {
            return false;
        }
        Optional<ResourceLocation> recipeId =
                player.level().getRecipeManager().getRecipeFor(
                        RecipeType.CRAFTING,
                        crafting.asCraftInput(),
                        player.level(),
                        lastCraftingRecipe(player)).map(RecipeHolder<CraftingRecipe>::id);
        return recipeId
                .map(id -> LockResolver.isRecipeRestricted(player, id, Restriction.CRAFT))
                .orElse(false);
    }

    /**
     * Recipe vanilla matched for the open menu's result slot, used as a lookup hint (the recipe manager re-checks it
     * against the grid) so each craft does not scan every crafting recipe again.
     */
    @Nullable
    @SuppressWarnings("unchecked")
    private static RecipeHolder<CraftingRecipe> lastCraftingRecipe(ServerPlayer player) {
        for (Slot slot : player.containerMenu.slots) {
            if (slot.container instanceof ResultContainer result
                    && result.getRecipeUsed() instanceof RecipeHolder<?> holder
                    && holder.value() instanceof CraftingRecipe) {
                return (RecipeHolder<CraftingRecipe>) holder;
            }
        }
        return null;
    }

    /**
     * Removes the very stack the craft handed over, on the cursor or in the inventory. An equal stack may be one the
     * player already owned, so when the output is somewhere else it is left to the inventory drop.
     */
    private static boolean removeOutput(ServerPlayer player, ItemStack crafted) {
        if (player.containerMenu.getCarried() == crafted) {
            player.containerMenu.setCarried(ItemStack.EMPTY);
            return true;
        }
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot) == crafted) {
                inventory.setItem(slot, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }
}
