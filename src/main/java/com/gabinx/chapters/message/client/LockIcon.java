package com.gabinx.chapters.message.client;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.api.ChaptersClientAPI;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;

/**
 * Client only: a small padlock on a locked item, wherever the game draws the count of a stack: slots, the hotbar and
 * recipe viewers. A resource pack can replace the picture.
 */
public final class LockIcon {
    private static final Identifier SPRITE = Identifier.fromNamespaceAndPath(Chapters.MOD_ID, "padlock");
    private static final int WIDTH = 8;
    private static final int HEIGHT = 9;

    private LockIcon() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(LockIcon::onRegisterDecorations);
    }

    /** The server says what is locked long after this event, so every item gets the decoration. */
    private static void onRegisterDecorations(RegisterItemDecorationsEvent event) {
        BuiltInRegistries.ITEM.forEach(item -> event.register(item, LockIcon::render));
    }

    /** Runs for each stack on each frame. An item in no stage costs two hash lookups. */
    private static boolean render(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y) {
        if (!ChaptersConfig.lockedIcon() || !ChaptersClientAPI.isLocked(stack)) {
            return false;
        }
        draw(graphics, x, y);
        return true;
    }

    /** Over a locked item among others that are free: the item goes dark, and the padlock stays bright. */
    public static void darken(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x, y, x + 16, y + 16, 0xA0000000);
        if (ChaptersConfig.lockedIcon()) {
            draw(graphics, x, y);
        }
    }

    /** What is drawn later over the same place is in front. */
    private static void draw(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE, x, y, WIDTH, HEIGHT);
    }
}
