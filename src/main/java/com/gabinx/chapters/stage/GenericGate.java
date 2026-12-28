package com.gabinx.chapters.stage;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import it.unimi.dsi.fastutil.objects.Reference2BooleanMap;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stops locked recipes in the machines of mods that Chapters knows nothing about. Such a machine asks the game's recipe
 * manager for a recipe from its own tick, so the answer can be filtered for whoever placed the block that ticks.
 * <p>
 * A block entity that ticks costs one field write, and only while something can lock a craft. The rest is paid by the
 * lookups that found a recipe. Nothing is asked for a lookup made outside a tick, on another thread or for another level:
 * those answers can be shared, and an answer meant for one owner must not reach the others.
 */
public final class GenericGate {
    /** Machines to leave alone, mostly because their mod keeps the answers in one cache for all of them. */
    public static final TagKey<Block> UNCHECKED = TagKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(Chapters.MOD_ID, "unchecked_machines"));

    /** Mods whose machines are asked for elsewhere. The game's own have a check in each station. */
    private static final Set<String> OWN_GATES = ConcurrentHashMap.newKeySet();

    /** Whether anything can be refused at all. Read for every block entity that ticks, so it is worked out once per tick. */
    private static boolean active;
    /** The block entity that ticks, on the server thread. It stays until the next one, and until the end of the level's tick. */
    @Nullable
    private static BlockEntity ticking;

    private static final ServerState.Part<Known> KNOWN = ServerState.part(Known::new);

    /** What has been learned about blocks and recipes since the server started. Server thread only. */
    private static final class Known {
        final Reference2BooleanMap<BlockEntityType<?>> ownGate = new Reference2BooleanOpenHashMap<>();
        final Reference2BooleanMap<Block> machine = new Reference2BooleanOpenHashMap<>();
        final Set<RecipeType<?>> askedFor = new ReferenceOpenHashSet<>();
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

    /** At the start of each server tick. */
    public static void refresh() {
        active = isOn() && !StageManager.get().book().hasNoCraftLocks();
        ticking = null;
    }

    /** At the end of the tick of a level, and when the server stops. */
    public static void endOfTick() {
        ticking = null;
    }

    public static void stop() {
        active = false;
        ticking = null;
    }

    /** Before a block entity ticks, on both sides. */
    public static void beforeTick(BlockEntity machine) {
        if (active && machine.getLevel() instanceof ServerLevel) {
            ticking = machine;
        }
    }

    /**
     * For a cache that must keep the whole answer: lookups are not filtered until {@link #resume}.
     *
     * @return what to give back to it
     */
    @Nullable
    public static BlockEntity suspend() {
        BlockEntity machine = ticking;
        if (machine != null) {
            ticking = null;
        }
        return machine;
    }

    public static void resume(@Nullable BlockEntity machine) {
        if (machine != null) {
            ticking = machine;
        }
    }

    public static <T extends RecipeHolder<?>> Optional<T> filter(Optional<T> found, Level level) {
        BlockEntity machine = ticking;
        return machine == null || found.isEmpty() || mayUse(machine, level, found.get()) ? found : Optional.empty();
    }

    public static <T extends RecipeHolder<?>> List<T> filter(List<T> found, Level level) {
        BlockEntity machine = ticking;
        if (machine == null || found.isEmpty()) {
            return found;
        }
        List<T> allowed = new ArrayList<>(found.size());
        for (T recipe : found) {
            if (mayUse(machine, level, recipe)) {
                allowed.add(recipe);
            }
        }
        return allowed;
    }

    private static boolean mayUse(BlockEntity machine, Level level, RecipeHolder<?> recipe) {
        if (machine.getLevel() != level
                || !(level instanceof ServerLevel serverLevel)
                || !serverLevel.getServer().isSameThread()
                || isLeftAlone(machine)) {
            return true;
        }
        RecipeType<?> type = recipe.value().getType();
        if (KNOWN.get().askedFor.add(type)) {
            GatedRecipeTypes.get(serverLevel.getServer()).add(BuiltInRegistries.RECIPE_TYPE.getKey(type));
        }
        return StationGate.mayCraft(machine, recipe.id(), resultOf(recipe, serverLevel));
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
        ResourceLocation id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(machine.getType());
        return id != null && (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || OWN_GATES.contains(id.getNamespace()))
                || MachineOwners.asksItself(machine);
    }

    /** Only the main item. A recipe that makes several things says nothing about the others here. */
    private static ItemStack resultOf(RecipeHolder<?> recipe, ServerLevel level) {
        try {
            ItemStack result = recipe.value().getResultItem(level.registryAccess());
            return result == null ? ItemStack.EMPTY : result;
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
     * Whether some machine has asked for recipes of this type in its tick, now or in an earlier run of this world. Nothing
     * else tells: a mod can read the whole list of recipes instead, and the gate never sees it.
     */
    public static boolean covers(MinecraftServer server, ResourceLocation recipeType) {
        return isOn() && GatedRecipeTypes.get(server).contains(recipeType);
    }
}
