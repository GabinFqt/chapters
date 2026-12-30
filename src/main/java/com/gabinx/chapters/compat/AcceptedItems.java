package com.gabinx.chapters.compat;

import com.gabinx.chapters.message.client.LockIcon;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Client only: every item that a recipe slot accepts, as a grid in its tooltip, with the locked ones dark. It takes the
 * place of the grid of EMI and REI in a slot that has locked items. JEI draws its own.
 */
public record AcceptedItems(List<ItemStack> items) implements TooltipComponent, ClientTooltipComponent {
    private static final int CELL = 18;
    private static final int COLUMNS = 9;
    private static final int MOST = COLUMNS * 6;

    @Override
    //? if <26 {
    public int getHeight() {
    //?} else {
    /*public int getHeight(Font font) {
    *///?}
        return (drawn() + COLUMNS - 1) / COLUMNS * CELL + 2;
    }

    @Override
    public int getWidth(Font font) {
        return Math.min(items.size(), COLUMNS) * CELL;
    }

    @Override
    //? if <26 {
    public void renderImage(Font font, int left, int top, GuiGraphics graphics) {
    //?} else {
    /*public void extractImage(Font font, int left, int top, int width, int height, GuiGraphics graphics) {
    *///?}
        boolean cut = items.size() > MOST;
        for (int i = 0; i < drawn(); i++) {
            int x = left + i % COLUMNS * CELL + 1;
            int y = top + i / COLUMNS * CELL + 1;
            if (cut && i == MOST - 1) {
                //? if <26 {
                graphics.drawString(font, "+" + (items.size() - i), x, y + 4, 0xFFAAAAAA);
                //?} else {
                /*graphics.text(font, "+" + (items.size() - i), x, y + 4, 0xFFAAAAAA);
                *///?}
                return;
            }
            ItemStack stack = items.get(i);
            //? if <26 {
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(font, stack, x, y);
            //?} else {
            /*graphics.item(stack, x, y);
            graphics.itemDecorations(font, stack, x, y);
            *///?}
            if (RecipeSlots.isLocked(stack)) {
                LockIcon.darken(graphics, x, y);
            }
        }
    }

    private int drawn() {
        return Math.min(items.size(), MOST);
    }
}
