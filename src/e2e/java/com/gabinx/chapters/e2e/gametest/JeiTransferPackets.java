package com.gabinx.chapters.e2e.gametest;

import mezz.jei.common.network.ServerPacketContext;
import mezz.jei.common.network.packets.legacy.PacketRecipeTransfer;
import mezz.jei.common.transfer.TransferOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.ArrayList;
import java.util.List;

/**
 * The packets of JEI's "+" button, kept out of the test classes: the game reads every method of a test class
 * when it registers it, also in a run without JEI, and a JEI type there would stop the game.
 */
final class JeiTransferPackets {

    private JeiTransferPackets() {
    }

    /** What JEI sends to fill the 2x2 grid from the first hotbar slot. */
    static void transferFirstHotbarSlot(ServerPlayer player) {
        int hotbar = InventoryMenu.USE_ROW_SLOT_START;
        List<TransferOperation> operations = new ArrayList<>();
        for (int slot = 1; slot <= 4; slot++) {
            operations.add(new TransferOperation(hotbar, slot));
        }
        new PacketRecipeTransfer(operations, List.of(1, 2, 3, 4), List.of(hotbar), false, true)
                .process(new ServerPacketContext(player, null, null));
    }
}
