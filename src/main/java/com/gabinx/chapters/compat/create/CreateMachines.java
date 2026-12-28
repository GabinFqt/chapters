package com.gabinx.chapters.compat.create;

import com.gabinx.chapters.stage.MachineOwners;
import com.simibubi.create.content.fluids.drain.ItemDrainBlockEntity;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import com.simibubi.create.content.kinetics.saw.SawBlockEntity;
import com.simibubi.create.content.processing.basin.BasinOperatingBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Whose stages count for a machine of Create. Its blocks know no owner, so it is whoever placed the block that does the
 * work: the press or the mixer and not the basin, the last crafter of a chain, the fan and not what it blows through.
 */
public final class CreateMachines {
    /**
     * The machine that works right now, for the static helpers of Create, which do not get it. Set and removed within one
     * call.
     */
    private static final ThreadLocal<BlockEntity> WORKING = new ThreadLocal<>();

    private CreateMachines() {
    }

    static boolean isMachine(BlockEntity block) {
        // The Mechanical Press and the Mechanical Mixer are both of the first kind.
        return block instanceof BasinOperatingBlockEntity
                || block instanceof MillstoneBlockEntity
                || block instanceof CrushingWheelBlockEntity
                || block instanceof MechanicalCrafterBlockEntity
                || block instanceof SawBlockEntity
                || block instanceof DeployerBlockEntity
                || block instanceof SpoutBlockEntity
                || block instanceof ItemDrainBlockEntity
                || block instanceof EncasedFanBlockEntity;
    }

    static BlockEntity working() {
        return WORKING.get();
    }

    /** Runs a helper of Create on behalf of this machine. */
    public static <T> T workingFor(BlockEntity machine, Supplier<T> work) {
        BlockEntity before = WORKING.get();
        WORKING.set(machine);
        try {
            return work.get();
        } finally {
            if (before == null) {
                WORKING.remove();
            } else {
                WORKING.set(before);
            }
        }
    }

    /**
     * The block between two Crushing Wheels appears by itself, so it is the wheels around it that count, and each of
     * their owners needs the stage.
     */
    static Collection<UUID> ownersOfWheelsAround(BlockEntity controller) {
        Set<UUID> owners = new LinkedHashSet<>();
        for (Direction side : Direction.values()) {
            if (controller.getLevel().getBlockEntity(controller.getBlockPos().relative(side)) instanceof CrushingWheelBlockEntity wheel) {
                UUID owner = MachineOwners.ownerOf(wheel);
                if (owner != null) {
                    owners.add(owner);
                }
            }
        }
        return owners;
    }
}
