package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.ChaptersConfig;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

//? if <26 {
import net.minecraft.core.HolderLookup;
//?} else {
/*import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
*///?}

/**
 * Locked recipes that a machine of another mod may make anyway, because nothing in Chapters is known to stand in its way:
 * what is in {@link CoveredRecipeTypes} has machines that ask, and {@link GenericGate} remembers which blocks it has seen
 * look up which type. Counted by recipe type and told to the pack author, who can run the machine once, lock it, or set
 * {@code preventStationCraft} to {@code false} to say that it is meant. A type whose machines were seen is told too, with
 * their names, because another machine can still make its recipes. While an option leaves these machines open, that is a
 * choice of the pack and no type is told: {@code /chapters problems} names the option. Looks at every recipe once per load
 * of the stages, and never after.
 */
public final class UnenforcedRecipes {
    /** The types that a grid, a menu or a block of the game uses, each behind its own check. */
    private static final Set<RecipeType<?>> ENFORCED = Set.of(
            RecipeType.CRAFTING, RecipeType.SMELTING, RecipeType.BLASTING, RecipeType.SMOKING,
            RecipeType.CAMPFIRE_COOKING, RecipeType.STONECUTTING, RecipeType.SMITHING);

    /** What is open in one recipe type. */
    public record Open(int listed, int outputs) {
        private Open plus(Open other) {
            return new Open(listed + other.listed, outputs + other.outputs);
        }

        int total() {
            return listed + outputs;
        }
    }

    /**
     * What the last look at the recipes found.
     *
     * @param openedBy the option that left the machines open at that time, or {@code null}, also when no craft is locked
     */
    private record Count(Map<String, Open> types, @Nullable String openedBy) {
    }

    private static final ServerState.Part<AtomicReference<Count>> FOUND =
            ServerState.part(() -> new AtomicReference<>(new Count(Map.of(), null)));

    private UnenforcedRecipes() {
    }

    public static void onServerStarted(ServerStartedEvent event) {
        count(event.getServer());
    }

    /** After a reload. While a server starts there are no recipes to look at yet, and {@link #onServerStarted} follows. */
    static void recount() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null && server.isRunning() && server.getTickCount() > 0) {
            count(server);
        }
    }

    /** The types that no machine was seen to ask for, sorted. */
    public static Map<String, Open> found() {
        return split(false);
    }

    /** The other types: the generic gate stops the machines that it has seen, and knows of no other. */
    public static Map<String, Open> heldOnSomeMachines() {
        return split(true);
    }

    private static Map<String, Open> split(boolean held) {
        if (!GenericGate.isOn()) {
            return Map.of();
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        Map<String, Open> some = new TreeMap<>(FOUND.get().get().types());
        some.keySet().removeIf(type -> machinesOf(server, type).isEmpty() == held);
        return some;
    }

    /** The types of {@link #found} in one line, each with its number of recipes. */
    static String summary(Map<String, Open> types) {
        return types.entrySet().stream().map(type -> type.getKey() + " (" + type.getValue().total() + ")")
                .collect(Collectors.joining(", "));
    }

    private static Set<ResourceLocation> machinesOf(@Nullable MinecraftServer server, String type) {
        ResourceLocation id = ResourceLocation.tryParse(type);
        return server == null || id == null ? Set.of() : GenericGate.seenAsking(server, id);
    }

    /** For {@code /chapters problems}. */
    public static List<String> lines() {
        return found().entrySet().stream().map(type -> line(type.getKey(), type.getValue())).toList();
    }

    /** For {@code /chapters problems} too, which does not count them: nothing is known to be open. */
    public static List<String> linesOfSeenMachines() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        return heldOnSomeMachines().entrySet().stream()
                .map(type -> lineOfSeenMachines(type.getKey(), type.getValue(), machinesOf(server, type.getKey()))).toList();
    }

    private static String lineOfSeenMachines(String type, Open count, Set<ResourceLocation> machines) {
        return type + ": " + count.total() + " locked, stopped on "
                + machines.stream().map(ResourceLocation::toString).collect(Collectors.joining(", "))
                + ". Another machine that makes them is not known to be stopped: run it once, and it is named here if it is";
    }

    private static String line(String type, Open count) {
        return type + ": " + count.listed() + " listed by a stage, " + count.outputs() + " with a locked output. "
                + "No machine was seen to ask the game for this recipe type. Run each machine that has it once: those that"
                + " Chapters can stop are then named at the end of /chapters problems. The others make them for everybody:"
                + " lock the machine, or set preventStationCraft to false on these entries if that is fine";
    }

    private static void count(MinecraftServer server) {
        Map<String, Open> open = new TreeMap<>();
        //? if >=26 {
        /*ContextMap context = SlotDisplayContext.fromLevel(server.overworld());
        *///?}
        StageBook book = StageManager.get().book();
        String openedBy = null;
        if (!book.hasNoCraftLocks()) {
            openedBy = openingOption();
            Map<ResourceLocation, Long> recipesOfType = new HashMap<>();
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
                if (isEnforced(recipe.value().getType())) {
                    continue;
                }
                //? if >=26 {
                /*ResourceLocation id = recipe.id();
                *///?}
                ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType());
                if (type != null) {
                    // A sum, because the recipes come in no fixed order. In 26 the key itself has another hash in every run.
                    //? if <26 {
                    recipesOfType.merge(type, HashCommon.mix((long) recipe.id().hashCode()), Long::sum);
                }
                boolean listed = book.isRestricted(ContentKind.RECIPE, recipe.id(), Set.of(), Restriction.STATION);
                if (listed || isOutputLocked(recipe, server.registryAccess())) {
                    //?} else {
                    /*recipesOfType.merge(type, HashCommon.mix((long) id.hashCode()), Long::sum);
                }
                boolean listed = book.isRestricted(ContentKind.RECIPE, id, Set.of(), Restriction.STATION);
                if (listed || isOutputLocked(recipe, context)) {
                    *///?}
                    open.merge(type == null ? recipe.value().getClass().getSimpleName() : type.toString(),
                            listed ? new Open(1, 0) : new Open(0, 1), Open::plus);
                }
            }
            GenericGate.recipesAre(server, recipesOfType);
        }
        Count now = new Count(Collections.unmodifiableMap(open), openedBy);
        if (!now.equals(FOUND.get().getAndSet(now))) {
            log(openedBy);
        }
    }

    /** One line, however many types there are: {@code /chapters problems} has the rest. */
    private static void log(@Nullable String openedBy) {
        if (openedBy != null) {
            Chapters.LOGGER.info("{} craft locked recipes, because {} is off in chapters-common.toml",
                    ChaptersConfig.lockMachinesByOwner() ? "Machines of mods that Chapters does not know" : "Machines", openedBy);
            return;
        }
        Map<String, Open> unseen = found();
        if (!unseen.isEmpty()) {
            Chapters.LOGGER.warn("Locked recipes not known to be enforced in {} recipe types: {}. /chapters problems says what to do",
                    unseen.size(), summary(unseen));
        }
        Map<String, Open> seen = heldOnSomeMachines();
        if (!seen.isEmpty()) {
            Chapters.LOGGER.info("Locked recipes stopped on the machines that were seen, in {} recipe types: {}."
                    + " /chapters problems names the machines", seen.size(), summary(seen));
        }
    }

    /** The option that keeps {@link GenericGate} from stopping any machine, or {@code null} when it does its work. */
    @Nullable
    private static String openingOption() {
        if (!ChaptersConfig.lockMachinesByOwner()) {
            return "lockMachinesByOwner";
        }
        return ChaptersConfig.lockMachinesOfOtherMods() ? null : "lockMachinesOfOtherMods";
    }

    private static boolean isEnforced(RecipeType<?> type) {
        if (ENFORCED.contains(type)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.RECIPE_TYPE.getKey(type);
        return id != null && CoveredRecipeTypes.contains(id);
    }

    /** By what the recipe shows, the only output that every recipe can tell. Some recipes of mods show nothing. */
    //? if <26 {
    private static boolean isOutputLocked(RecipeHolder<?> recipe, HolderLookup.Provider registries) {
        ItemStack result;
        try {
            result = recipe.value().getResultItem(registries);
    //?} else {
    /*private static boolean isOutputLocked(RecipeHolder<?> recipe, ContextMap context) {
        try {
            for (RecipeDisplay display : recipe.value().display()) {
                ItemStack result = display.result().resolveForFirstStack(context);
                if (!result.isEmpty() && LockResolver.isItemRestricted(result, Set.of(), Restriction.STATION)) {
                    return true;
                }
            }
    *///?}
        } catch (RuntimeException e) {
            // Some mods have recipes with no fixed output and throw here.
            return false;
        }
        //? if <26 {
        return result != null && !result.isEmpty() && LockResolver.isItemRestricted(
                result, Set.of(), Restriction.STATION);
        //?} else {
        /*return false;
        *///?}
    }
}
