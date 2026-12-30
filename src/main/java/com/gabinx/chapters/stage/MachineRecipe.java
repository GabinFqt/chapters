package com.gabinx.chapters.stage;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageBook;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A recipe as a lock sees it: its id, and everything it gives. One locked output is enough to refuse it, by-products
 * too, as JEI hides it for one.
 *
 * @param id        {@code null} for a recipe that is in no datapack
 * @param chemicals ids of Mekanism chemicals
 */
public record MachineRecipe(
        @Nullable ResourceLocation id, List<ItemStack> items, List<FluidStack> fluids, List<ResourceLocation> chemicals) {

    /** Ask this first: it reads a few fields, and nothing else has to be looked up while it is true. */
    public static boolean nothingIsLocked() {
        StageBook book = StageManager.get().book();
        return book.hasNoCraftLocks() && book.hasNoLocks(ContentKind.CHEMICAL);
    }

    /** Whether the owner of the machine or its last user may make all of it. */
    public boolean mayRunIn(BlockEntity machine) {
        return nothingIsLocked()
                || !(machine.getLevel() instanceof ServerLevel level)
                || !MachineOwners.refuses(
                        machine, MachineOwners.resolve(machine), player -> isLockedFor(level.getServer(), player));
    }

    /** @param owner {@code null} when nobody knows: the recipe is then free */
    public boolean isLockedFor(MinecraftServer server, @Nullable UUID owner) {
        if (owner == null) {
            return false;
        }
        if (!StationGate.mayCraft(server, owner, id, ItemStack.EMPTY)) {
            return true;
        }
        for (ItemStack item : items) {
            if (!StationGate.mayCraft(server, owner, null, item)) {
                return true;
            }
        }
        for (FluidStack fluid : fluids) {
            if (!fluid.isEmpty() && !StationGate.mayProduce(
                    server, owner, ContentKind.FLUID, BuiltInRegistries.FLUID.getKey(fluid.getFluid()))) {
                return true;
            }
        }
        for (ResourceLocation chemical : chemicals) {
            if (!StationGate.mayProduce(server, owner, ContentKind.CHEMICAL, chemical)) {
                return true;
            }
        }
        return false;
    }
}
