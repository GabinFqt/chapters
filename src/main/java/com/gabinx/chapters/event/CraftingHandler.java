package com.gabinx.chapters.event;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.CraftGate;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class CraftingHandler {
    /** The clicks that take the stack of a slot. The others drag or copy. */
    private static final Set<ClickType> TAKES =
            EnumSet.of(ClickType.PICKUP, ClickType.QUICK_MOVE, ClickType.SWAP, ClickType.THROW);

    private CraftingHandler() {
    }

    /**
     * For grids of other mods, which may neither hide the result nor go through {@link #refusesTake}. Some fire this
     * with the stack already on the cursor, others hand it over once every listener is done.
     */
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack crafted = event.getCrafting();
        if (!(event.getEntity() instanceof ServerPlayer player)
                || crafted.isEmpty()
                || StageManager.get().book().hasNoCraftLocks()
                || LockResolver.isFree(player)) {
            return;
        }
        Container grid = event.getInventory();
        boolean itemLocked = LockResolver.isRestricted(player, crafted, Restriction.CRAFT);
        if (!itemLocked && StageManager.get().book().index().stages(ContentKind.RECIPE).isEmpty()) {
            return;
        }
        CraftingInput input = inputOf(grid);
        RecipeHolder<CraftingRecipe> recipe = input == null ? null : recipeOf(player, grid, input, crafted);
        boolean recipeLocked = !itemLocked
                && recipe != null
                && LockResolver.isRecipeRestricted(player, recipe.id(), Restriction.CRAFT);
        if (!CraftGate.shouldBlock(itemLocked, recipeLocked)) {
            return;
        }

        ItemStack output = crafted.copy();
        List<ItemStack> remainders = recipe == null ? null : remaindersOf(recipe, grid);
        if (!removeOutput(player, crafted)) {
            CraftRefund.notFound(player, output);
        } else if (remainders != null) {
            CraftRefund.expect(player, output, grid, remainders);
        }
        player.containerMenu.broadcastChanges();
        tellBlocked(player, output, itemLocked, recipe);
    }

    /**
     * Whether a grid of another mod must not craft {@code result} for this player. For a hook that comes before the
     * craft, so that nothing is consumed. Tells the player why.
     */
    public static boolean refusesCraft(Player crafter, ItemStack result, Container grid) {
        if (!(crafter instanceof ServerPlayer player)
                || result.isEmpty()
                || StageManager.get().book().hasNoCraftLocks()
                || LockResolver.isFree(player)) {
            return false;
        }
        boolean itemLocked = LockResolver.isRestricted(player, result, Restriction.CRAFT);
        RecipeHolder<CraftingRecipe> recipe = null;
        if (!itemLocked) {
            CraftingInput input = StageManager.get().book().index().stages(ContentKind.RECIPE).isEmpty() ? null : inputOf(grid);
            recipe = input == null ? null : recipeOf(player, grid, input, result);
            if (recipe == null || !LockResolver.isRecipeRestricted(player, recipe.id(), Restriction.CRAFT)) {
                return false;
            }
        }
        tellBlocked(player, result, itemLocked, recipe);
        return true;
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        CraftRefund.settle();
    }

    /** What the recipe leaves in each slot of the grid, such as the buckets of a cake. */
    private static List<ItemStack> remaindersOf(RecipeHolder<CraftingRecipe> recipe, Container grid) {
        // The input is only the part of the grid that is filled.
        CraftingInput.Positioned filled = positionedInputOf(grid);
        CraftingInput input = filled.input();
        List<ItemStack> left = recipe.value().getRemainingItems(input);
        int width = grid instanceof CraftingContainer crafting ? crafting.getWidth() : (int) Math.sqrt(grid.getContainerSize());
        List<ItemStack> bySlot = new ArrayList<>(Collections.nCopies(grid.getContainerSize(), ItemStack.EMPTY));
        for (int i = 0; i < left.size(); i++) {
            int slot = filled.left() + i % input.width() + (filled.top() + i / input.width()) * width;
            bySlot.set(slot, left.get(i).copy());
        }
        return bySlot;
    }

    @Nullable
    private static CraftingInput inputOf(@Nullable Container grid) {
        CraftingInput.Positioned input = positionedInputOf(grid);
        return input == null ? null : input.input();
    }

    /** What lies in a grid, which a mod may show as a plain square container. {@code null} when it is no grid. */
    @Nullable
    private static CraftingInput.Positioned positionedInputOf(@Nullable Container grid) {
        if (grid instanceof CraftingContainer crafting) {
            return crafting.asPositionedCraftInput();
        }
        int size = grid == null ? 0 : grid.getContainerSize();
        int side = (int) Math.sqrt(size);
        if (size == 0 || side * side != size) {
            return null;
        }
        List<ItemStack> items = new ArrayList<>(size);
        for (int slot = 0; slot < size; slot++) {
            items.add(grid.getItem(slot));
        }
        return CraftingInput.ofPositioned(side, side, items);
    }

    /** The crafting recipe that made {@code crafted}. The container of a machine can match another one by chance. */
    @Nullable
    private static RecipeHolder<CraftingRecipe> recipeOf(
            ServerPlayer player, Container grid, CraftingInput input, ItemStack crafted) {
        //? if <26 {
        return player.level().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level(), lastCraftingRecipe(player))
                .filter(recipe -> grid instanceof CraftingContainer
                        || recipe.value().assemble(input, player.registryAccess()).is(crafted.getItem()))
                .orElse(null);
        //?} else {
        /*return player.level().recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level(), lastCraftingRecipe(player))
                .filter(recipe -> grid instanceof CraftingContainer
                        || recipe.value().assemble(input).is(crafted.getItem()))
                .orElse(null);
        *///?}
    }

    /**
     * Whether a click would take a locked result out of a crafting grid, a smithing table or a stonecutter. They
     * normally hide it, but a result that was already there when the player lost the stage stays until the input
     * changes. Refused before anything moves, so the ingredients stay too. A machine shows what it made for its owner:
     * see {@link MachineResults}.
     */
    public static boolean refusesTake(AbstractContainerMenu menu, int slotId, ClickType clickType, Player clicker) {
        if (!(clicker instanceof ServerPlayer player)) {
            return false;
        }
        // Before the click can take an ingredient out of the grid.
        CraftRefund.settle();
        if (clickType == ClickType.PICKUP_ALL) {
            return refusesGathering(menu, player);
        }
        if (!TAKES.contains(clickType)
                || slotId < 0
                || slotId >= menu.slots.size()
                || StageManager.get().book().hasNoCraftLocks()
                || LockResolver.isFree(player)) {
            return false;
        }
        Slot slot = menu.getSlot(slotId);
        ItemStack result = slot.getItem();
        if (result.isEmpty()) {
            return false;
        }
        if (MachineResults.isResult(slot)) {
            return refusesResult(player, slot);
        }
        RecipeHolder<?> used = slot.container instanceof ResultContainer container ? container.getRecipeUsed() : null;
        RecipeHolder<?> shown = used == null ? recipeShown(player, menu, slot) : null;
        if (shown != null) {
            used = shown;
        } else if (!(slot instanceof ResultSlot)) {
            if (!StationGate.isLockedResult(player, slot)) {
                return false;
            }
            tellBlocked(player, result, LockResolver.isRestricted(player, result, Restriction.STATION), used);
            return true;
        }
        boolean itemLocked = LockResolver.isRestricted(player, result, Restriction.CRAFT);
        //? if <26 {
        boolean recipeLocked = !itemLocked
                && used != null
                && LockResolver.isRecipeRestricted(player, used.id(), Restriction.CRAFT);
        //?} else {
        /*boolean recipeLocked = !itemLocked
                && used != null
                && LockResolver.isRecipeRestricted(player, used.id().identifier(), Restriction.CRAFT);
        *///?}
        if (!CraftGate.shouldBlock(itemLocked, recipeLocked)) {
            return false;
        }
        tellBlocked(player, result, itemLocked, used);
        return true;
    }

    /**
     * The recipe behind a result that the menu says nothing about, as in the crafting table of another mod: what the grid
     * in the same menu makes, when that is what the slot shows. Refusing the click costs nothing, where undoing the craft
     * can.
     */
    @Nullable
    private static RecipeHolder<?> recipeShown(ServerPlayer player, AbstractContainerMenu menu, Slot result) {
        if (StageManager.get().book().index().stages(ContentKind.RECIPE).isEmpty()
                || result.container == player.getInventory()
                || result.mayPlace(result.getItem())) {
            return null;
        }
        for (Slot slot : menu.slots) {
            if (slot.container instanceof CraftingContainer grid) {
                CraftingInput input = grid.asCraftInput();
                RecipeHolder<CraftingRecipe> recipe = recipeOf(player, grid, input, result.getItem());
                //? if <26 {
                return recipe != null && ItemStack.isSameItem(
                        recipe.value().assemble(input, player.registryAccess()), result.getItem()) ? recipe : null;
                //?} else {
                /*return recipe != null && ItemStack.isSameItem(
                        recipe.value().assemble(input), result.getItem()) ? recipe : null;
                *///?}
            }
        }
        return null;
    }

    /** A double click takes equal stacks out of every slot of the screen. */
    private static boolean refusesGathering(AbstractContainerMenu menu, ServerPlayer player) {
        ItemStack carried = menu.getCarried();
        if (carried.isEmpty() || StageManager.get().book().hasNoCraftLocks() || LockResolver.isFree(player)) {
            return false;
        }
        for (Slot slot : menu.slots) {
            if (ItemStack.isSameItemSameComponents(slot.getItem(), carried)
                    && MachineResults.isResult(slot)
                    && refusesResult(player, slot)) {
                return true;
            }
        }
        return false;
    }

    private static boolean refusesResult(ServerPlayer player, Slot slot) {
        if (!MachineResults.isLocked(player, slot)) {
            return false;
        }
        ItemStack result = slot.getItem();
        tellBlocked(player, result, LockResolver.isRestricted(player, result, Restriction.STATION),
                MachineResults.lockedRecipe(player, slot));
        return true;
    }

    /** @param recipe the locked recipe, when the output itself is free */
    private static void tellBlocked(
            ServerPlayer player, ItemStack result, boolean itemLocked, @Nullable RecipeHolder<?> recipe) {
        if (itemLocked || recipe == null) {
            LockMessages.craft(player, result);
        } else {
            LockMessages.recipe(player, result, recipe.id());
        }
    }

    /**
     * Recipe that the open menu matched for its result, used as a lookup hint (the recipe manager re-checks it against
     * the grid) so each craft does not scan every crafting recipe again. A mod can keep it in the slot itself.
     */
    @Nullable
    @SuppressWarnings("unchecked")
    private static RecipeHolder<CraftingRecipe> lastCraftingRecipe(ServerPlayer player) {
        for (Slot slot : player.containerMenu.slots) {
            RecipeHolder<?> used = slot.container instanceof ResultContainer result ? result.getRecipeUsed()
                    : slot instanceof RecipeCraftingHolder holder ? holder.getRecipeUsed()
                    : null;
            if (used != null && used.value() instanceof CraftingRecipe) {
                return (RecipeHolder<CraftingRecipe>) used;
            }
        }
        return null;
    }

    /**
     * Removes the very stack of the craft, on the cursor or in the inventory, or as much of the same item as this click
     * has added to them. Otherwise an equal stack may be one the player already owned, and stays. The grid can still hand
     * the output over after the event, as the AE2 terminal does: the stack is emptied here, so nothing is left to hand
     * over, unless it was a copy.
     *
     * @return whether all of the output was found and is gone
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
        ResultClick click = ResultClick.of(player, crafted);
        boolean found = click != null && click.takeMerged(crafted.getCount()) == crafted.getCount();
        crafted.setCount(0);
        return found;
    }
}
