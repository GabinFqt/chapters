package com.gabinx.chapters.event;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

/** Slots that another mod adds to a player, such as those of Curios. {@link InventoryAuditor} checks them like armour. */
@FunctionalInterface
public interface ExtraSlots {
    ExtraSlots NONE = player -> List.of();

    List<? extends IItemHandlerModifiable> of(ServerPlayer player);
}
