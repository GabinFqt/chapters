package com.gabinx.chapters.api.extension;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

/**
 * Slots that another mod adds to a player, such as those of Curios. Chapters checks them like armour: at login, and when
 * the stages of the player or the locks change. A locked item in one of them is thrown out.
 * <p>
 * The older kind of item handler, which NeoForge means to remove: it is the one that Curios gives.
 */
@SuppressWarnings("removal")
@FunctionalInterface
public interface ExtraSlots {
    List<? extends IItemHandlerModifiable> of(ServerPlayer player);
}
