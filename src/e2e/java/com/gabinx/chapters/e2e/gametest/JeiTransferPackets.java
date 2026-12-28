package com.gabinx.chapters.e2e.gametest;

import mezz.jei.common.network.ServerPacketContext;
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
        try {
            Class<?> packet = packet();
            Object transfer = packet.getConstructor(List.class, List.class, List.class, boolean.class, boolean.class)
                    .newInstance(operations, List.of(1, 2, 3, 4), List.of(hotbar), false, true);
            packet.getMethod("process", ServerPacketContext.class).invoke(transfer, new ServerPacketContext(player, null, null));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("This JEI fills a grid with another packet", e);
        }
    }

    /** JEI moved it in 19.52, and the tests also run with an older one. */
    private static Class<?> packet() throws ClassNotFoundException {
        try {
            return Class.forName("mezz.jei.common.network.packets.legacy.PacketRecipeTransfer");
        } catch (ClassNotFoundException e) {
            return Class.forName("mezz.jei.common.network.packets.PacketRecipeTransfer");
        }
    }
}
