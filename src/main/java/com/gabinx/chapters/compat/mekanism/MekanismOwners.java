package com.gabinx.chapters.compat.mekanism;

import com.gabinx.chapters.stage.MachineOwners;
import mekanism.common.content.evaporation.EvaporationMultiblockData;
import mekanism.common.entity.EntityRobit;
import mekanism.common.inventory.container.slot.InventoryContainerSlot;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.lib.security.ISecurityTile;
import mekanism.common.recipe.lookup.IRecipeLookupHandler;
import mekanism.common.tile.machine.TileEntityFormulaicAssemblicator;
import mekanism.common.tile.multiblock.TileEntityThermalEvaporationController;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * Whose stages count for a machine of Mekanism: whoever placed it, as for a furnace, or used a tier installer on it.
 * Mekanism has an owner of its own, which stays in the item when the machine is broken, so the two can differ. That one
 * counts when Chapters saw nobody place the machine, such as one that stood there before the update.
 */
public final class MekanismOwners {
    private MekanismOwners() {
    }

    static boolean isMachine(BlockEntity block) {
        return block instanceof IRecipeLookupHandler<?>
                || block instanceof TileEntityFormulaicAssemblicator
                || block instanceof TileEntityThermalEvaporationController;
    }

    static boolean isResult(Slot slot) {
        return slot instanceof InventoryContainerSlot shown && shown.getInventorySlot() instanceof OutputInventorySlot;
    }

    /** Whether the machine may not make something that is {@code locked} for these players. */
    static boolean refuses(ServerLevel level, IRecipeLookupHandler<?> machine, Predicate<UUID> locked) {
        if (machine instanceof EntityRobit robit) {
            UUID owner = known(level, robit.getOwnerUUID());
            return owner != null && locked.test(owner);
        }
        BlockEntity block = machine instanceof EvaporationMultiblockData tower ? controllerOf(level, tower)
                : machine instanceof BlockEntity itself ? itself
                : null;
        return block != null && MachineOwners.refuses(block, of(level, block), locked);
    }

    @Nullable
    public static UUID of(ServerLevel level, BlockEntity machine) {
        UUID placer = MachineOwners.ownerOf(machine);
        if (placer != null) {
            return placer;
        }
        UUID secured = machine instanceof ISecurityTile tile ? known(level, tile.getOwnerUUID()) : null;
        return secured != null ? secured : MachineOwners.adopt(machine);
    }

    @Nullable
    private static UUID known(ServerLevel level, @Nullable UUID owner) {
        if (owner != null) {
            MachineOwners.keepStagesOf(level.getServer(), owner);
        }
        return owner;
    }

    /** A tower does not remember its controller, and has one, in its bottom layer. */
    @Nullable
    private static BlockEntity controllerOf(ServerLevel level, EvaporationMultiblockData tower) {
        for (BlockPos pos : tower.locations) {
            if (level.getBlockEntity(pos) instanceof TileEntityThermalEvaporationController controller) {
                return controller;
            }
        }
        return null;
    }
}
