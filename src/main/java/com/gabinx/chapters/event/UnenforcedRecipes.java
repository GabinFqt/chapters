package com.gabinx.chapters.event;

import com.gabinx.chapters.Chapters;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.stage.CoveredRecipeTypes;
import com.gabinx.chapters.stage.GenericGate;
import com.gabinx.chapters.stage.LockResolver;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Locked recipes that a machine of another mod may make anyway, because nothing in Chapters is known to stand in its way:
 * what is in {@link CoveredRecipeTypes} has machines that ask, and {@link GenericGate} remembers which types it has seen
 * a machine look up. Counted by recipe type and told to the pack author, who can run the machine once, lock it, or set
 * {@code preventStationCraft} to {@code false} to say that it is meant. Looks at every recipe once per load of the
 * stages, and never after.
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

    /** By recipe type, sorted. A type leaves as soon as the generic gate has seen a machine ask for it. */
    public static Map<String, Open> found() {
        return split(false);
    }

    /** Same for the types that the generic gate holds. */
    public static Map<String, Open> heldByGenericGate() {
        return split(true);
    }

    private static Map<String, Open> split(boolean held) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        Map<String, Open> some = new TreeMap<>(FOUND.get().get());
        some.keySet().removeIf(type -> isHeld(server, type) != held);
        return some;
    }

    private static boolean isHeld(@Nullable MinecraftServer server, String type) {
        Identifier id = Identifier.tryParse(type);
        return server != null && id != null && GenericGate.covers(server, id);
    }

    /** For {@code /chapters problems}. */
    public static List<String> lines() {
        return found().entrySet().stream().map(type -> line(type.getKey(), type.getValue())).toList();
    }

    private static String line(String type, Open count) {
        return type + ": " + count.listed() + " listed by a stage, " + count.outputs() + " with a locked output. "
                + (GenericGate.isOn()
                        ? "No machine has asked the game for this recipe type yet. Run one: this line goes away if the"
                                + " generic gate can stop it. If it stays, the machine makes them for everybody: lock the machine,"
                        : "Machines that use this recipe type make them for everybody. Lock the machine,")
                + " or set preventStationCraft to false on these entries if that is fine";
    }

    private static void count(MinecraftServer server) {
        Map<String, Open> open = new TreeMap<>();
        ContextMap context = SlotDisplayContext.fromLevel(server.overworld());
        StageBook book = StageManager.get().book();
        if (!book.hasNoCraftLocks()) {
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
                if (isEnforced(recipe.value().getType())) {
                    continue;
                }
                boolean listed = book.isRestricted(ContentKind.RECIPE, recipe.id().identifier(), Set.of(), Restriction.STATION);
                if (listed || isOutputLocked(recipe, context)) {
                    open.merge(typeOf(recipe), listed ? new Open(1, 0) : new Open(0, 1), Open::plus);
                }
            }
        }
        if (!open.equals(FOUND.get().get())) {
            open.forEach((type, count) -> {
                if (isHeld(server, type)) {
                    Chapters.LOGGER.info("Locked recipes in {}: {}, covered by the generic gate", type, count.total());
                } else {
                    Chapters.LOGGER.warn("Locked recipes not known to be enforced in {}", line(type, count));
                }
            });
        }
        FOUND.get().set(Collections.unmodifiableMap(open));
    }

    private static boolean isEnforced(RecipeType<?> type) {
        if (ENFORCED.contains(type)) {
            return true;
        }
        Identifier id = BuiltInRegistries.RECIPE_TYPE.getKey(type);
        return id != null && CoveredRecipeTypes.contains(id);
    }

    /** By what the recipe shows, the only output that every recipe can tell. Some recipes of mods show nothing. */
    private static boolean isOutputLocked(RecipeHolder<?> recipe, ContextMap context) {
        try {
            for (RecipeDisplay display : recipe.value().display()) {
                ItemStack result = display.result().resolveForFirstStack(context);
                if (!result.isEmpty() && LockResolver.isItemRestricted(result, Set.of(), Restriction.STATION)) {
                    return true;
                }
            }
        } catch (RuntimeException e) {
            // A recipe of a mod that cannot tell what it makes.
            return false;
        }
        return false;
    }

    private static String typeOf(RecipeHolder<?> recipe) {
        Identifier type = BuiltInRegistries.RECIPE_TYPE.getKey(recipe.value().getType());
        return type == null ? recipe.value().getClass().getSimpleName() : type.toString();
    }
}
