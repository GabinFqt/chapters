package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Locked recipes that a machine of another mod makes anyway, because nothing in Chapters stands in its way: what is in
 * {@link CoveredRecipeTypes} has machines that ask. Counted by
 * recipe type and told to the pack author, who can lock the machine itself, or set {@code preventStationCraft} to
 * {@code false} to say that it is meant. Looks at every recipe once per load of the stages, and never after.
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

    private static final ServerState.Part<AtomicReference<Map<String, Open>>> FOUND =
            ServerState.part(() -> new AtomicReference<>(Map.of()));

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

    /** By recipe type, sorted. */
    public static Map<String, Open> found() {
        return FOUND.get().get();
    }

    /** For {@code /chapters problems}. */
    public static List<String> lines() {
        return found().entrySet().stream().map(type -> line(type.getKey(), type.getValue())).toList();
    }

    private static String line(String type, Open count) {
        return type + ": " + count.listed() + " listed by a stage, " + count.outputs() + " with a locked output. Machines"
                + " that use this recipe type make them for everybody. Lock the machine, or set preventStationCraft to"
                + " false on these entries if that is fine";
    }

    private static void count(MinecraftServer server) {
        Map<String, Open> open = new TreeMap<>();
        StageBook book = StageManager.get().book();
        if (!book.hasNoCraftLocks()) {
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
                if (isEnforced(recipe.value().getType())) {
                    continue;
                }
                boolean listed = book.isRestricted(ContentKind.RECIPE, recipe.id(), Set.of(), Restriction.STATION);
                if (listed || isOutputLocked(recipe, server.registryAccess())) {
                    open.merge(typeOf(recipe), listed ? new Open(1, 0) : new Open(0, 1), Open::plus);
                }
            }
        }
        if (!open.equals(found())) {
            open.forEach((type, count) -> Chapters.LOGGER.warn("Locked recipes not enforced in {}", line(type, count)));
        }
        FOUND.get().set(Collections.unmodifiableMap(open));
    }

    private static boolean isEnforced(RecipeType<?> type) {
        if (ENFORCED.contains(type)) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.RECIPE_TYPE.getKey(type);
        return id != null && CoveredRecipeTypes.contains(id);
    }

    private static boolean isOutputLocked(RecipeHolder<?> recipe, HolderLookup.Provider registries) {
        ItemStack result;
        try {
            result = recipe.value().getResultItem(registries);
        } catch (RuntimeException e) {
            // Some mods have recipes with no fixed output and throw here.
            return false;
        }
        return result != null && !result.isEmpty() && LockResolver.isItemRestricted(
                result, Set.of(), Restriction.STATION);
    }

    private static String typeOf(RecipeHolder<?> recipe) {
        ResourceLocation type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType());
        return type == null ? recipe.value().getClass().getSimpleName() : type.toString();
    }
}
