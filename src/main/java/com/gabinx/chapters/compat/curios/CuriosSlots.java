package com.gabinx.chapters.compat.curios;

import com.gabinx.chapters.api.ChaptersExtensions;
import com.gabinx.chapters.event.ExtraSlotAudit;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.event.CurioCanEquipEvent;
import top.theillusivec4.curios.api.event.CurioChangeEvent;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.ArrayList;
import java.util.List;

/**
 * A locked item does not go into a Curios slot, and one that is there already is taken off. Curios tells about each
 * change of a slot, so nothing here runs on a tick.
 */
// The older kind of item handler is the one that Curios gives.
//? if <26 {
final class CuriosSlots {
//?} else {
/*@SuppressWarnings("removal")
final class CuriosSlots {
*///?}
    private CuriosSlots() {
    }

    static void register() {
        ChaptersExtensions.registerSlots(CuriosSlots::of);
        NeoForge.EVENT_BUS.addListener(CuriosSlots::onCanEquip);
        //? if <26 {
        NeoForge.EVENT_BUS.addListener(CuriosSlots::onChanged);
        //?} else {
        /*NeoForge.EVENT_BUS.addListener(CurioChangeEvent.Item.class, CuriosSlots::onChanged);
        NeoForge.EVENT_BUS.addListener(CurioChangeEvent.State.class, CuriosSlots::onChanged);
        *///?}
    }

    /** The equipped items and the ones worn for their looks only. */
    private static List<IItemHandlerModifiable> of(ServerPlayer player) {
        List<IItemHandlerModifiable> slots = new ArrayList<>();
        CuriosApi.getCuriosInventory(player).ifPresent(curios -> {
            for (ICurioStacksHandler type : curios.getCurios().values()) {
                slots.add(type.getStacks());
                slots.add(type.getCosmeticStacks());
            }
        });
        return slots;
    }

    /** On both sides: the client then does not show the item in the slot for a moment. */
    private static void onCanEquip(CurioCanEquipEvent event) {
        if (event.getEntity() instanceof Player player && ExtraSlotAudit.refusesWearing(player, event.getStack())) {
            event.setEquipResult(TriState.FALSE);
        }
    }

    /** For what fills a slot without asking, such as a command or a mod. */
    private static void onChanged(CurioChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.getTo().isEmpty()) {
            ExtraSlotAudit.auditOnChange(player);
        }
    }
}
