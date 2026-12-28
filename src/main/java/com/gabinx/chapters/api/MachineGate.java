package com.gabinx.chapters.api;

import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * For a mod whose machines craft: asks whether a craft is allowed for whoever placed the machine, as Chapters does for
 * furnaces, the brewing stand and the Crafter.
 * <p>
 * Tell Chapters which blocks are your machines with {@link #trackOwners}, then ask {@link #mayCraft} where a machine
 * picks its recipe. A craft is refused when its recipe id or its output is locked for the owner with
 * {@code preventStationCraft} on. It is allowed when nobody knows the owner (unless the pack gives such machines to the
 * nearest player, with {@code machinesWithoutOwner}), or when the pack turns {@code lockMachinesByOwner} off. Call these on the server thread. Without a lock on items, fluids or recipes an answer
 * costs two field reads, and a few hash lookups otherwise.
 */
public final class MachineGate {
    private MachineGate() {
    }

    /**
     * Remembers who places these blocks. Call it in the constructor of your mod. The predicate is asked once, when a
     * player places a block that has a block entity.
     * <p>
     * Chapters also stops machines it does not know, when they ask the recipe manager in their own tick. It leaves these
     * blocks out of that: from now on your mod asks for them. For this the predicate is asked once more per type of block
     * entity.
     */
    public static void trackOwners(Predicate<BlockEntity> machines) {
        MachineOwners.track(machines);
    }

    /**
     * Says that every machine which uses these recipe types asks this gate, so that the load report and
     * {@code /chapters problems} stop listing their locked recipes as not enforced. Call it in the constructor of your
     * mod or in its common setup. An id that no recipe type has is ignored.
     */
    public static void coversRecipeTypes(ResourceLocation... recipeTypes) {
        CoveredRecipeTypes.add(List.of(recipeTypes));
    }

    /** Who placed the machine, or {@code null} when nobody knows. */
    @Nullable
    public static UUID getOwner(BlockEntity machine) {
        return MachineOwners.ownerOf(machine);
    }

    /** For a machine that is not placed like a block, such as one that a multiblock forms. */
    public static void setOwner(BlockEntity machine, ServerPlayer owner) {
        MachineOwners.setOwner(machine, owner);
    }

    /**
     * Whether the machine may craft this for its owner, who can be offline.
     *
     * @param recipeId {@code null} when the craft has no recipe id
     * @param output   empty when the recipe has no item as its result. With several, ask for each
     */
    public static boolean mayCraft(BlockEntity machine, @Nullable ResourceLocation recipeId, ItemStack output) {
        return StationGate.mayCraft(machine, recipeId, output);
    }

    /** Same for a known owner, for a machine that keeps its own. */
    public static boolean mayCraft(
            MinecraftServer server, @Nullable UUID owner, @Nullable ResourceLocation recipeId, ItemStack output) {
        return StationGate.mayCraft(server, owner, recipeId, output);
    }

    /** Same for a player who crafts by hand in a menu. {@code lockMachinesByOwner} does not matter here. */
    public static boolean mayCraft(ServerPlayer player, @Nullable ResourceLocation recipeId, ItemStack output) {
        return StationGate.mayCraft(player, recipeId, output);
    }

    /** Whether the machine may make a fluid, a chemical or other content for its owner. */
    public static boolean mayProduce(BlockEntity machine, LockKind kind, ResourceLocation id) {
        return StationGate.mayProduce(machine, kind.kind(), id);
    }

    /** Same for a known owner, for a machine that keeps its own. */
    public static boolean mayProduce(
            MinecraftServer server, @Nullable UUID owner, LockKind kind, ResourceLocation id) {
        return StationGate.mayProduce(server, owner, kind.kind(), id);
    }
}
