package com.gabinx.chapters.compat.create;

import com.gabinx.chapters.compat.MachineRecipe;
import com.gabinx.chapters.compat.RecipeIds;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.FakePlayers;
import com.gabinx.chapters.stage.MachineOwners;
import com.gabinx.chapters.stage.StationGate;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.equipment.sandPaper.SandPaperPolishingRecipe;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * What the machines of Create ask when they have found a recipe. Each question comes with one search of the machine, for
 * an item or a basin that has just changed, never on the ticks of a machine that has nothing to do. Without a lock on
 * items, fluids or recipes it ends after a few field reads, and it costs a few hash lookups otherwise.
 */
public final class CreateGate {
    private CreateGate() {
    }

    /** Whether the machine may use this recipe: {@link MachineOwners} says for whom it works. */
    public static boolean mayUse(BlockEntity machine, RecipeHolder<?> recipe) {
        if (MachineRecipe.nothingIsLocked() || !(machine.getLevel() instanceof ServerLevel level)) {
            return true;
        }
        return mayMake(level, machine, recipe.id(), recipe.value());
    }

    /** Same for a machine that only kept the recipe, without its id. */
    public static boolean mayUse(BlockEntity machine, Recipe<?> recipe) {
        if (MachineRecipe.nothingIsLocked() || !(machine.getLevel() instanceof ServerLevel level)) {
            return true;
        }
        return MachineOwners.ownerOf(machine) == null
                || mayMake(level, machine, RecipeIds.of(level.getServer(), recipe), recipe);
    }

    private static boolean mayMake(ServerLevel level, BlockEntity machine, @Nullable ResourceLocation id, Recipe<?> recipe) {
        UUID placer = MachineOwners.ownerOf(machine);
        if (placer == null) {
            return true;
        }
        MachineRecipe made = describe(level, id, recipe);
        return !MachineOwners.refuses(machine, placer, player -> made.isLockedFor(level.getServer(), player));
    }

    public static <T extends RecipeHolder<?>> Optional<T> filter(BlockEntity machine, Optional<T> found) {
        return found.isEmpty() || mayUse(machine, found.get()) ? found : Optional.empty();
    }

    public static <T extends RecipeHolder<?>> List<T> filter(BlockEntity machine, List<T> found) {
        if (found.isEmpty() || MachineRecipe.nothingIsLocked()) {
            return found;
        }
        return found.stream().filter(recipe -> mayUse(machine, recipe)).toList();
    }

    /** For the Mechanical Crafters. The result is assembled, because special recipes have no fixed one. */
    public static <T extends RecipeHolder<? extends Recipe<CraftingInput>>> Optional<T> filterCrafting(
            Optional<T> found, CraftingInput input) {
        BlockEntity crafter = CreateMachines.working();
        if (found.isEmpty() || crafter == null || MachineRecipe.nothingIsLocked()) {
            return found;
        }
        T recipe = found.get();
        ItemStack result = recipe.value().assemble(input, crafter.getLevel().registryAccess());
        return StationGate.mayCraft(crafter, recipe.id(), result) ? found : Optional.empty();
    }

    /** For the helper that the Encased Fan shares with machines that have asked already: those are not {@code working}. */
    public static boolean mayFanUse(Recipe<?> recipe) {
        BlockEntity fan = CreateMachines.working();
        return fan == null || mayUse(fan, recipe);
    }

    public static boolean mayWheelsUse(BlockEntity controller, RecipeHolder<?> recipe) {
        if (MachineRecipe.nothingIsLocked() || !(controller.getLevel() instanceof ServerLevel level)) {
            return true;
        }
        for (BlockEntity wheel : CreateMachines.wheelsAround(controller)) {
            if (!mayMake(level, wheel, recipe.id(), recipe.value())) {
                return false;
            }
        }
        return true;
    }

    /**
     * The Spout only learns how much an item takes, not from which recipe, so this searches in the same order. An item
     * that takes a fluid without a recipe, a bucket for instance, is no craft.
     */
    public static boolean maySpoutFill(BlockEntity spout, ItemStack stack, FluidStack fluid) {
        if (MachineRecipe.nothingIsLocked() || MachineOwners.ownerOf(spout) == null) {
            return true;
        }
        Level level = spout.getLevel();
        SingleRecipeInput input = new SingleRecipeInput(stack);
        Optional<RecipeHolder<FillingRecipe>> step = SequencedAssemblyRecipe.getRecipe(
                level, input, AllRecipeTypes.FILLING.getType(), FillingRecipe.class,
                recipe -> recipe.value().matches(input, level) && takes(recipe.value(), fluid));
        if (step.isPresent()) {
            return mayUse(spout, step.get());
        }
        List<RecipeHolder<Recipe<SingleRecipeInput>>> recipes =
                level.getRecipeManager().getRecipesFor(AllRecipeTypes.FILLING.getType(), input, level);
        for (RecipeHolder<Recipe<SingleRecipeInput>> recipe : recipes) {
            if (recipe.value() instanceof FillingRecipe filling && takes(filling, fluid)) {
                return mayUse(spout, recipe);
            }
        }
        return true;
    }

    private static boolean takes(FillingRecipe recipe, FluidStack fluid) {
        return recipe.getRequiredFluid().ingredient().test(fluid);
    }

    /** Same for the Item Drain, which is only told that the item can be emptied. */
    public static boolean mayDrainEmpty(BlockEntity drain, ItemStack stack) {
        if (MachineRecipe.nothingIsLocked() || MachineOwners.ownerOf(drain) == null) {
            return true;
        }
        Optional<RecipeHolder<Recipe<SingleRecipeInput>>> recipe =
                AllRecipeTypes.EMPTYING.find(new SingleRecipeInput(stack), drain.getLevel());
        return recipe.isEmpty() || mayUse(drain, recipe.get());
    }

    /** For a recipe that a player makes by hand in the world. A Deployer acts through a fake player with its owner's id. */
    public static boolean mayApply(Player player, RecipeHolder<?> recipe) {
        if (MachineRecipe.nothingIsLocked() || !(player instanceof ServerPlayer maker)) {
            return true;
        }
        ServerLevel level = maker.serverLevel();
        if (maker instanceof FakePlayer) {
            return !describe(level, recipe.id(), recipe.value()).isLockedFor(level.getServer(), FakePlayers.ownerOf(maker));
        }
        for (ItemStack result : describe(level, recipe.id(), recipe.value()).items()) {
            if (!StationGate.mayCraft(maker, recipe.id(), result)) {
                LockMessages.recipe(maker, result, recipe.id());
                return false;
            }
        }
        return true;
    }

    public static boolean mayPolish(Player player, ItemStack stack) {
        if (MachineRecipe.nothingIsLocked()) {
            return true;
        }
        List<RecipeHolder<Recipe<SingleRecipeInput>>> recipes = SandPaperPolishingRecipe.getMatchingRecipes(player.level(), stack);
        return recipes.isEmpty() || mayApply(player, recipes.getFirst());
    }

    /**
     * A step of a sequenced assembly comes with the id of the whole sequence, and gives a half-made item. What counts is
     * the item that the sequence is for. The scraps it can give instead do not: every sequence with a common one of them
     * would be locked.
     */
    private static MachineRecipe describe(ServerLevel level, @Nullable ResourceLocation id, Recipe<?> recipe) {
        if (id != null
                && recipe instanceof ProcessingRecipe<?, ?>
                && level.getRecipeManager().byKey(id).orElse(null) instanceof RecipeHolder<?> whole
                && whole.value() instanceof SequencedAssemblyRecipe sequence) {
            return new MachineRecipe(id, List.of(sequence.getResultItem(level.registryAccess())), List.of(), List.of());
        }
        if (recipe instanceof ProcessingRecipe<?, ?> made) {
            return new MachineRecipe(id, made.getRollableResultsAsItemStacks(), made.getFluidResults(), List.of());
        }
        return new MachineRecipe(id, List.of(recipe.getResultItem(level.registryAccess())), List.of(), List.of());
    }
}
