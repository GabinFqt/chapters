package com.gabinx.chapters.e2e;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;

/**
 * The crafting table of another mod: it shows every result, keeps it in a plain container that names no recipe, and takes
 * it as the game does. Slot 0 is the result, 1 to 9 the grid, then the inventory.
 */
public final class ForeignCraftingMenu extends AbstractContainerMenu {
    /** What the menu does with what it has crafted. */
    public enum Order {
        /** The slot and the grid of the game, which tell Chapters what is crafted before the click. */
        SLOT_OF_THE_GAME,
        /** Slots of its own, in the order of the game: a shift-click merges the output, then announces a copy. */
        MERGE_THEN_ANNOUNCE,
        /** A shift-click announces the output, then merges it. */
        ANNOUNCE_THEN_MERGE,
        /** The same, but what it merges is not what it announced. */
        ANNOUNCE_A_COPY_THEN_MERGE
    }

    private final ServerPlayer player;
    private final Order order;
    private final Container grid;
    private final SimpleContainer result = new SimpleContainer(1);
    private int crafts;

    private ForeignCraftingMenu(ServerPlayer player, Order order) {
        super(null, 43);
        this.player = player;
        this.order = order;
        if (order == Order.SLOT_OF_THE_GAME) {
            TransientCraftingContainer ofTheGame = new TransientCraftingContainer(this, 3, 3);
            grid = ofTheGame;
            addSlot(new ResultSlot(player, ofTheGame, result, 0, 0, 0));
        } else {
            //? if <26 {
            SimpleContainer plain = new SimpleContainer(9);
            plain.addListener(this::slotsChanged);
            grid = plain;
            //?} else {
            /*grid = new SimpleContainer(9) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    slotsChanged(this);
                }
            };
            *///?}
            addSlot(new OwnResultSlot());
        }
        for (int slot = 0; slot < 9; slot++) {
            addSlot(new Slot(grid, slot, 0, 0));
        }
        for (int slot = 0; slot < 36; slot++) {
            addSlot(new Slot(player.getInventory(), slot, 0, 0));
        }
    }

    /** What the result slot of the game does, with a grid that is not one of the game. */
    private final class OwnResultSlot extends Slot {
        private int removed;

        OwnResultSlot() {
            super(result, 0, 0, 0);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public ItemStack remove(int amount) {
            removed += Math.min(amount, getItem().getCount());
            return super.remove(amount);
        }

        @Override
        protected void onQuickCraft(ItemStack stack, int amount) {
            removed += amount;
            announce(stack);
        }

        @Override
        protected void onSwapCraft(int amount) {
            removed += amount;
        }

        private void announce(ItemStack stack) {
            if (removed > 0) {
                EventHooks.firePlayerCraftingEvent(player, stack, grid);
            }
            removed = 0;
        }

        @Override
        public void onTake(Player clicker, ItemStack stack) {
            announce(stack);
            // One item of each slot. The grid changes once, when all of them are gone.
            List<ItemStack> left = new ArrayList<>();
            for (int slot = 0; slot < 9; slot++) {
                left.add(grid.getItem(slot).copyWithCount(Math.max(0, grid.getItem(slot).getCount() - 1)));
            }
            for (int slot = 0; slot < 9; slot++) {
                grid.setItem(slot, left.get(slot));
            }
        }
    }

    public static ForeignCraftingMenu open(ServerPlayer player, Order order, ItemStack[] ingredients) {
        ForeignCraftingMenu menu = new ForeignCraftingMenu(player, order);
        player.containerMenu = menu;
        for (int slot = 0; slot < 9; slot++) {
            if (ingredients[slot] != null) {
                menu.grid.setItem(slot, ingredients[slot].copy());
            }
        }
        return menu;
    }

    public Container grid() {
        return grid;
    }

    /** How many shift-clicks went as far as to craft. */
    public int crafts() {
        return crafts;
    }

    @Override
    public void slotsChanged(Container changed) {
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < 9; slot++) {
            items.add(grid.getItem(slot));
        }
        CraftingInput input = CraftingInput.of(3, 3, items);
        //? if <26 {
        result.setItem(0, player.level().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level())
                .map(recipe -> recipe.value().assemble(input, player.registryAccess()))
                .orElse(ItemStack.EMPTY));
        //?} else {
        /*result.setItem(0, player.level().recipeAccess()
                .getRecipeFor(RecipeType.CRAFTING, input, player.level())
                .map(recipe -> recipe.value().assemble(input))
                .orElse(ItemStack.EMPTY));
        *///?}
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int index) {
        Slot slot = getSlot(index);
        if (index != 0 || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (++crafts > 100) {
            throw new IllegalStateException("one click crafts without an end");
        }
        ItemStack output = slot.getItem();
        ItemStack made = output.copy();
        if (order == Order.ANNOUNCE_THEN_MERGE || order == Order.ANNOUNCE_A_COPY_THEN_MERGE) {
            ItemStack taken = slot.remove(made.getCount());
            slot.onTake(clicker, order == Order.ANNOUNCE_THEN_MERGE ? taken : taken.copy());
            moveItemStackTo(taken, 10, 46, true);
            return made;
        }
        if (!moveItemStackTo(output, 10, 46, true)) {
            return ItemStack.EMPTY;
        }
        slot.onQuickCraft(output, made);
        if (output.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (output.getCount() == made.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(clicker, output);
        clicker.drop(output, false);
        return made;
    }

    @Override
    public boolean stillValid(Player clicker) {
        return true;
    }
}
