package com.gabinx.chapters.compat.immersiveengineering;

import blusunrize.immersiveengineering.api.crafting.ArcFurnaceRecipe;
import blusunrize.immersiveengineering.api.crafting.BlastFurnaceRecipe;
import blusunrize.immersiveengineering.api.crafting.CrusherRecipe;
import blusunrize.immersiveengineering.api.crafting.IERecipeTypes;
import blusunrize.immersiveengineering.api.crafting.MultiblockRecipe;
import blusunrize.immersiveengineering.api.crafting.SawmillRecipe;
import blusunrize.immersiveengineering.api.crafting.StackWithChance;
import blusunrize.immersiveengineering.api.multiblocks.MultiblockHandler.MultiblockFormEvent;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockBEHelper;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockContext;
import blusunrize.immersiveengineering.api.multiblocks.blocks.logic.IMultiblockBE;
import com.gabinx.chapters.api.MachineGate;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The machines of Immersive Engineering. They read all recipes once into lists that every machine shares, so
 * Chapters sees no lookup, and nothing may be taken out of those lists for one owner.
 * <p>
 * Most of them put what they work on in a queue. Something else can fill it, such as a conveyor, but the machine works
 * it off in its own tick: a locked recipe waits there. The others search the shared list in their own tick, and get a
 * copy of it without what is locked.
 * <p>
 * Only the public API of Chapters, so that this could move to a mod of its own.
 */
public final class ImmersiveMachines {
    private ImmersiveMachines() {
    }

    static void listen(IEventBus bus, EventPriority last) {
        bus.addListener(last, MultiblockFormEvent.class, ImmersiveMachines::onForming);
    }

    /** Whoever forms the structure is its owner. The blocks it is made of are placed like any others. */
    private static void onForming(MultiblockFormEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        BlockPos clicked = event.getClickedBlock();
        // The machine is only there after the event, and not at all when the structure is wrong.
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
            if (level.getBlockEntity(clicked) instanceof BlockEntity part && part instanceof IMultiblockBE<?>) {
                MachineGate.setOwner(part, player);
            }
        }));
    }

    /** Only one block of a structure ticks, and holds the machine. */
    static BlockEntity wholeOf(BlockEntity part) {
        if (!(part instanceof IMultiblockBE<?> multiblock) || part.getLevel() == null) {
            return part;
        }
        IMultiblockBEHelper<?> helper = multiblock.getHelper();
        IMultiblockContext<?> machine = helper.getContext();
        if (machine == null) {
            return part;
        }
        BlockPos whole = machine.getLevel().toAbsolute(helper.getMultiblock().masterPosInMB());
        BlockEntity found = part.getLevel().getBlockEntity(whole);
        return found == null ? part : found;
    }

    /** Whether the machine that ticks now may go on with this. Asked once a tick for each thing it works on. */
    public static boolean mayRun(ResourceLocation id, Recipe<?> recipe, Level level) {
        BlockEntity machine = MachineGate.askingMachine(recipe.getType(), level);
        return machine == null || mayRun(machine, level, id, recipe);
    }

    /**
     * What the machine that ticks now may use of a shared list. Only for the lists that a machine searches itself: the
     * mod sorts some of the others into a second one that all machines share.
     */
    public static <R extends Recipe<?>> List<RecipeHolder<R>> filter(List<RecipeHolder<R>> all, Level level) {
        if (all.isEmpty() || !isSearchedByMachines(all.getFirst().value().getType())) {
            return all;
        }
        BlockEntity machine = MachineGate.askingMachine(all.getFirst().value().getType(), level);
        if (machine == null) {
            return all;
        }
        return all.stream().filter(recipe -> mayRun(machine, level, recipe.id(), recipe.value())).toList();
    }

    private static boolean isSearchedByMachines(RecipeType<?> type) {
        return type == IERecipeTypes.COKE_OVEN.get()
                || type == IERecipeTypes.ALLOY.get()
                || type == IERecipeTypes.BLAST_FURNACE.get()
                || type == IERecipeTypes.SAWMILL.get()
                || type == IERecipeTypes.CLOCHE.get();
    }

    private static boolean mayRun(BlockEntity machine, Level level, ResourceLocation id, Recipe<?> recipe) {
        List<ItemStack> items = new ArrayList<>();
        items.add(recipe.getResultItem(level.registryAccess()));
        if (recipe instanceof MultiblockRecipe multiblock && multiblock.getItemOutputs() != null) {
            items.addAll(multiblock.getItemOutputs());
        }
        switch (recipe) {
            case CrusherRecipe crusher -> addAll(items, crusher.secondaryOutputs);
            case ArcFurnaceRecipe arc -> {
                addAll(items, arc.secondaryOutputs);
                items.add(arc.slag.get());
            }
            case SawmillRecipe sawmill -> {
                items.addAll(sawmill.secondaryStripping.get());
                items.addAll(sawmill.secondaryOutputs.get());
            }
            case BlastFurnaceRecipe blast -> items.add(blast.slag.get());
            default -> {
            }
        }
        List<FluidStack> fluids = recipe instanceof MultiblockRecipe multiblock ? multiblock.getFluidOutputs() : null;
        return MachineGate.mayMake(machine, id, items, fluids == null ? List.of() : fluids);
    }

    private static void addAll(List<ItemStack> items, List<StackWithChance> byProducts) {
        byProducts.forEach(byProduct -> items.add(byProduct.stack().get()));
    }
}
