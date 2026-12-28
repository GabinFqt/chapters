package com.gabinx.chapters.e2e.mek;

import com.gabinx.chapters.e2e.E2ePlayers;
import com.gabinx.chapters.e2e.E2eSupport;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.network.to_server.PacketDropperUse;
import mekanism.common.network.to_server.PacketDropperUse.DropperAction;
import mekanism.common.network.to_server.PacketDropperUse.TankType;
import mekanism.common.registries.MekanismBlocks;
import mekanism.common.registries.MekanismItems;
import mekanism.common.tile.TileEntityChemicalTank;
import mekanism.common.tile.base.TileEntityMekanism;
import mekanism.common.util.ChemicalUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

/** Mekanism blocks, chemical items and the clicks and packets a player moves chemicals with. */
final class MekFixtures {
    static final ResourceLocation HYDROGEN_STAGE = id("hydrogen");
    static final ResourceLocation DIRTY_STAGE = id("dirty_slurries");
    static final ResourceLocation WHOLE_MOD_STAGE = id("whole_mod");
    static final BlockPos MACHINE = new BlockPos(4, 1, 4);

    private MekFixtures() {
    }

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("chapters_mek", path);
    }

    static ResourceLocation mekanism(String path) {
        return ResourceLocation.fromNamespaceAndPath("mekanism", path);
    }

    /** In survival: creative clicks and creative transfers follow other rules. */
    static ServerPlayer join(GameTestHelper helper) {
        E2eSupport.prepare(helper);
        return E2ePlayers.join(helper, false).player();
    }

    @SuppressWarnings("unchecked")
    static <T extends TileEntityMekanism> T place(GameTestHelper helper, Block block) {
        helper.setBlock(MACHINE, block);
        return (T) helper.getLevel().getBlockEntity(helper.absolutePos(MACHINE));
    }

    static TileEntityChemicalTank placeTank(GameTestHelper helper) {
        return place(helper, MekanismBlocks.BASIC_CHEMICAL_TANK.value());
    }

    static ItemStack emptyTankItem() {
        return new ItemStack(MekanismBlocks.BASIC_CHEMICAL_TANK);
    }

    static ItemStack fullTankItem(Holder<Chemical> chemical) {
        return ChemicalUtil.getFilledVariant(emptyTankItem(), chemical);
    }

    static ItemStack dropper() {
        return MekanismItems.GAUGE_DROPPER.asStack();
    }

    static long stored(ItemStack stack) {
        IChemicalHandler handler = Capabilities.CHEMICAL.getCapability(stack);
        long amount = 0;
        for (int tank = 0; tank < handler.getChemicalTanks(); tank++) {
            amount += handler.getChemicalInTank(tank).getAmount();
        }
        return amount;
    }

    static ChemicalStack bucketOf(Holder<Chemical> chemical) {
        return new ChemicalStack(chemical, 1000);
    }

    static AbstractContainerMenu open(GameTestHelper helper, ServerPlayer player, TileEntityMekanism tile) {
        tile.openGui(player);
        helper.assertTrue(player.containerMenu != player.inventoryMenu, "the machine should open its screen");
        return player.containerMenu;
    }

    /** Left click on a machine slot with {@code held} on the cursor. */
    static void clickWith(ServerPlayer player, IInventorySlot machineSlot, ItemStack held) {
        player.containerMenu.setCarried(held);
        player.containerMenu.clicked(indexOf(player.containerMenu, machineSlot), 0, ClickType.PICKUP, player);
    }

    /** Shift click on {@code held}, put in the first hotbar slot. */
    static void shiftClick(ServerPlayer player, ItemStack held) {
        player.getInventory().setItem(0, held);
        for (Slot slot : player.containerMenu.slots) {
            if (slot.container == player.getInventory() && slot.getContainerSlot() == 0) {
                player.containerMenu.clicked(slot.index, 0, ClickType.QUICK_MOVE, player);
                return;
            }
        }
        throw new IllegalStateException("no hotbar slot in " + player.containerMenu);
    }

    private static int indexOf(AbstractContainerMenu menu, IInventorySlot machineSlot) {
        for (Slot slot : menu.slots) {
            if (slot instanceof InventoryContainerSlot container && container.getInventorySlot() == machineSlot) {
                return slot.index;
            }
        }
        throw new IllegalStateException("no such slot in " + menu);
    }

    /** What the client sends when the player clicks a gauge with the dropper on the cursor. */
    static void useDropper(ServerPlayer player, TileEntityMekanism tile, DropperAction action, TankType type) {
        new PacketDropperUse(tile.getBlockPos(), action, type, 0)
                .handle(new ServerPayloadContext(player.connection, PacketDropperUse.TYPE.id()));
    }
}
