package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import it.unimi.dsi.fastutil.objects.Reference2BooleanMap;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

//? if <26 {
import java.util.ArrayList;
//?} else {
/*import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import java.util.stream.Stream;
*///?}

/**
 * Stops locked recipes in the machines of mods that Chapters knows nothing about. Such a machine asks the game's recipe
 * manager for a recipe from its own tick, so the answer can be filtered for whoever placed the block that ticks.
 * <p>
 * A machine of another mod that ticks costs a few field reads and writes, and only while something can lock a craft. The
 * rest is paid by the lookups that found a recipe. Nothing is asked for a lookup made outside a tick, on another thread or for another level:
 * those answers can be shared, and an answer meant for one owner must not reach the others.
 */
public final class GenericGate {
    /** Machines to leave alone, mostly because their mod keeps the answers in one cache for all of them. */
    public static final TagKey<Block> UNCHECKED = TagKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "unchecked_machines"));

    /** Mods whose machines are asked for elsewhere. The game's own have a check in each station. */
    private static final Set<String> OWN_GATES = ConcurrentHashMap.newKeySet();

    private static final ServerState.Part<Known> KNOWN = ServerState.part(Known::new);

    /** What has been learned about blocks and recipes since the server started. Server thread only. */
    private static final class Known {
        final Reference2BooleanMap<BlockEntityType<?>> ownGate = new Reference2BooleanOpenHashMap<>();
        final Reference2BooleanMap<Block> machine = new Reference2BooleanOpenHashMap<>();
        /** What {@link GatedRecipeTypes} has been told, so that a machine asks it once and not on every lookup. */
        final Map<Block, Set<RecipeType<?>>> askedFor = new Reference2ObjectOpenHashMap<>();
    }

    private GenericGate() {
    }

    /** For a mod that Chapters gates machine by machine. Called while mods are constructed. */
    public static void leaveTo(String modId) {
        OWN_GATES.add(modId);
    }

    public static boolean isOn() {
        return ChaptersConfig.lockMachinesByOwner() && ChaptersConfig.lockMachinesOfOtherMods();
    }

    /** At the start of each server tick, on its thread. */
    public static void refresh() {
        ServerState state = ServerState.current();
        state.tickingMachine().beginTick(isOn() && !state.stages().book().hasNoCraftLocks());
    }

    /**
     * The ticker of a machine, which now says for whom it works, whoever calls it. After it, lookups belong again to whom
     * they did before: mostly nobody, or the machine that makes this one faster.
     */
    public static <T extends BlockEntity> BlockEntityTicker<T> watched(
            BlockEntityTicker<T> ticker, Level level, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel) || hasOwnGate(type)) {
            return ticker;
        }
        return (in, pos, state, machine) -> {
            TickingMachine ticking = watching();
            if (ticking == null) {
                ticker.tick(in, pos, state, machine);
                return;
            }
            BlockEntity before = ticking.get();
            ticking.set(machine);
            try {
                ticker.tick(in, pos, state, machine);
            } finally {
                ticking.set(before);
            }
        };
    }

    /** {@code null} on another thread than the one of the server, and while nothing can lock a craft. */
    @Nullable
    private static TickingMachine watching() {
        ServerState state = ServerState.currentOrNull();
        return state != null && state.tickingMachine().isWatching() ? state.tickingMachine() : null;
    }

    /**
     * Makes a lookup whose whole answer goes into a cache: it is not filtered, whether it returns or throws. The answer
     * that leaves the cache has to go through {@link #filter(Optional, RecipeInput, Level)}.
     */
    public static <T> T askForEverybody(Supplier<T> lookup) {
        BlockEntity machine = ticking();
        if (machine == null) {
            return lookup.get();
        }
        setTicking(null);
        try {
            return lookup.get();
        } finally {
            setTicking(machine);
        }
    }

    /**
     * What {@code RecipeManager.createCheck} gives remembers the last recipe, to try it first. It has to remember a locked
     * one too, or a refused machine would search the whole list again on every tick: only what it answers is filtered.
     */
    public static <I extends RecipeInput, T extends Recipe<I>> RecipeManager.CachedCheck<I, T> filtered(
            RecipeManager.CachedCheck<I, T> check) {
        return (input, level) -> filter(askForEverybody(() -> check.getRecipeFor(input, level)), input, level);
    }

    @Nullable
    private static BlockEntity ticking() {
        ServerState state = ServerState.currentOrNull();
        return state == null ? null : state.tickingMachine().get();
    }

    private static void setTicking(@Nullable BlockEntity machine) {
        ServerState state = ServerState.currentOrNull();
        if (state != null) {
            state.tickingMachine().set(machine);
        }
    }

    /** What was found, or the next recipe that fits when the machine may not use that one. */
    public static <I extends RecipeInput, T extends Recipe<I>> Optional<RecipeHolder<T>> filter(
            Optional<RecipeHolder<T>> found, I input, Level level) {
        if (found.isEmpty()) {
            return found;
        }
        BlockEntity machine = ticking();
        //? if <26 {
        if (machine == null || mayUse(machine, level, found.get())) {
        //?} else {
        /*if (machine == null || mayUse(machine, level, found.get(), input)) {
        *///?}
            return found;
        }
        //? if <26 {
        return NextRecipe.after(
                found.get(), input, (ServerLevel) level, machine, recipe -> mayUse(machine, level, recipe));
        //?} else {
        /*return NextRecipe.after(
                found.get(), input, (ServerLevel) level, machine, recipe -> mayUse(machine, level, recipe, input));
        *///?}
    }

    //? if <26 {
    public static <T extends RecipeHolder<?>> List<T> filter(List<T> found, Level level) {
        BlockEntity machine = found.isEmpty() ? null : ticking();
        if (machine == null) {
            return found;
        }
        List<T> allowed = new ArrayList<>(found.size());
        for (T recipe : found) {
            if (mayUse(machine, level, recipe)) {
                allowed.add(recipe);
            }
        }
        return allowed;
    //?} else {
    /*public static <I extends RecipeInput, T extends Recipe<I>> Stream<RecipeHolder<T>> filter(
            Stream<RecipeHolder<T>> found, I input, Level level) {
        BlockEntity machine = ticking();
        return machine == null ? found : found.filter(recipe -> mayUse(machine, level, recipe, input));
    *///?}
    }

    //? if <26 {
    private static boolean mayUse(BlockEntity machine, Level level, RecipeHolder<?> recipe) {
    //?} else {
    /*private static <I extends RecipeInput, T extends Recipe<I>> boolean mayUse(
            BlockEntity machine, Level level, RecipeHolder<T> recipe, I input) {
    *///?}
        if (!(level instanceof ServerLevel serverLevel) || !isAsked(machine, serverLevel, recipe.value().getType())) {
            return true;
        }
        //? if <26 {
        return StationGate.mayCraft(machine, recipe.id(), resultOf(recipe, serverLevel));
        //?} else {
        /*return StationGate.mayCraft(machine, recipe.id(), resultOf(recipe.value(), input, serverLevel));
        *///?}
    }

    /** Whether the machine has to ask for its recipes. One that does is remembered with the type of this one. */
    private static boolean isAsked(BlockEntity machine, ServerLevel level, RecipeType<?> type) {
        if (machine.getLevel() != level || isLeftAlone(machine)) {
            return false;
        }
        Block block = machine.getBlockState().getBlock();
        if (KNOWN.get().askedFor.computeIfAbsent(block, key -> new ReferenceOpenHashSet<>()).add(type)) {
            GatedRecipeTypes.get(level.getServer())
                    .add(BuiltInRegistries.RECIPE_TYPE.getKey(type), BuiltInRegistries.BLOCK.getKey(block));
        }
        return true;
    }

    /**
     * For a mod whose machines find their recipes without the game: the machine that ticks now, when it has to ask before
     * it uses a recipe of this type.
     *
     * @return {@code null} when nobody has to ask, also while no lock can refuse a craft
     */
    @Nullable
    public static BlockEntity machineAskingFor(RecipeType<?> type, Level level) {
        BlockEntity machine = ticking();
        return machine != null && level instanceof ServerLevel serverLevel && isAsked(machine, serverLevel, type)
                ? machine : null;
    }

    /** Whether the machine has a check of its own, which would then run twice, or the pack wants none. */
    private static boolean isLeftAlone(BlockEntity machine) {
        Reference2BooleanMap<BlockEntityType<?>> known = KNOWN.get().ownGate;
        BlockEntityType<?> type = machine.getType();
        if (!known.containsKey(type)) {
            known.put(type, hasOwnGate(machine));
        }
        return known.getBoolean(type) || machine.getBlockState().is(UNCHECKED);
    }

    private static boolean hasOwnGate(BlockEntity machine) {
        return hasOwnGate(machine.getType()) || MachineOwners.asksItself(machine);
    }

    private static boolean hasOwnGate(BlockEntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
        return id != null && (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || OWN_GATES.contains(id.getNamespace()));
    }

    /**
     * Only the main item. A recipe that makes several things says nothing about the others here. In 26 some recipes of
     * mods make nothing when they are asked, and only show their result.
     */
    //? if <26 {
    private static ItemStack resultOf(RecipeHolder<?> recipe, ServerLevel level) {
        try {
            ItemStack result = recipe.value().getResultItem(level.registryAccess());
            return result == null ? ItemStack.EMPTY : result;
    //?} else {
    /*private static <I extends RecipeInput> ItemStack resultOf(Recipe<I> recipe, I input, ServerLevel level) {
        try {
            ItemStack result = recipe.assemble(input);
            if (result != null && !result.isEmpty()) {
                return result;
            }
            List<RecipeDisplay> shown = recipe.display();
            return shown.isEmpty()
                    ? ItemStack.EMPTY
                    : shown.getFirst().result().resolveForFirstStack(SlotDisplayContext.fromLevel(level));
    *///?}
        } catch (RuntimeException e) {
            // Some mods have recipes with no fixed output and throw here. The recipe id still counts.
            return ItemStack.EMPTY;
        }
    }

    /**
     * Whether to remember who places the block: something of another mod that ticks on the server. Asked when a player
     * places a block, and worked out once per block.
     */
    public static boolean mayGate(BlockEntity placed) {
        if (!isOn() || isLeftAlone(placed)) {
            return false;
        }
        Reference2BooleanMap<Block> known = KNOWN.get().machine;
        Block block = placed.getBlockState().getBlock();
        if (!known.containsKey(block)) {
            known.put(block, ticks(placed));
        }
        return known.getBoolean(block);
    }

    private static boolean ticks(BlockEntity placed) {
        if (!(placed.getBlockState().getBlock() instanceof EntityBlock block)) {
            return false;
        }
        try {
            // A stove, for one, only ticks while it is lit.
            for (BlockState state : placed.getBlockState().getBlock().getStateDefinition().getPossibleStates()) {
                if (block.getTicker(placed.getLevel(), state, placed.getType()) != null) {
                    return true;
                }
            }
            return false;
        } catch (RuntimeException e) {
            // An owner that nobody asks for costs a few bytes, a missing one opens the locks.
            return true;
        }
    }

    /**
     * The blocks that have asked for recipes of this type in their tick, now or in an earlier run of this world with the
     * same mods and recipes. Nothing else tells: a mod can read the whole list of recipes instead, and the gate never sees
     * it. So a block that is not here may be open, also when another one of the same type is here.
     */
    public static Set<ResourceLocation> seenAsking(MinecraftServer server, ResourceLocation recipeType) {
        if (!isOn()) {
            return Set.of();
        }
        Set<ResourceLocation> blocks = new TreeSet<>(GatedRecipeTypes.get(server).blocksOf(recipeType));
        // The pack can have left the block alone since.
        blocks.removeIf(id -> BuiltInRegistries.BLOCK.get(id).defaultBlockState().is(UNCHECKED));
        return blocks;
    }

    /**
     * After each load of the recipes, before a machine ticks. What was seen of a type with other recipes no longer counts.
     *
     * @param now for each recipe type that is worth a report, a number that changes with the ids of its recipes
     */
    public static void recipesAre(MinecraftServer server, Map<ResourceLocation, Long> now) {
        GatedRecipeTypes.get(server).recipesAre(now);
        KNOWN.get().askedFor.clear();
    }
}
