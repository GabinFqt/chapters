package com.gabinx.chapters.message.client;

import com.gabinx.chapters.message.LockLine;
import com.gabinx.chapters.message.StageNames;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Client only: puts {@link LockLine} under the name of a locked item. */
public final class LockTooltip {
    private LockTooltip() {
    }

    public static void register(IEventBus bus) {
        bus.addListener(LockTooltip::onTooltip);
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> StageNames.forgetReceived());
    }

    private static void onTooltip(ItemTooltipEvent event) {
        // Without a player the game is filling its search index, which would keep the line after the item is unlocked.
        if (event.getEntity() == null || event.getItemStack().isEmpty()) {
            return;
        }
        Component line = LockLine.of(event.getItemStack().getItem());
        if (line != null) {
            event.getToolTip().add(Math.min(1, event.getToolTip().size()), line);
        }
    }
}
