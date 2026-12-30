package com.gabinx.chapters.compat.ae2;

import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.blockentity.misc.InscriberBlockEntity;
import appeng.recipes.handlers.InscriberRecipe;
import com.gabinx.chapters.compat.RecipeIds;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import com.gabinx.chapters.stage.StationGate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The Inscriber looks for a recipe when an item in it has changed, keeps what it found, and sleeps when that is nothing.
 * The lock is asked at the search, so a machine that works costs nothing more on its ticks. One that was refused is woken
 * when stages change: nothing else would tell it to look again.
 */
public final class Ae2Machines {
    private static final ServerState.Part<Set<InscriberBlockEntity>> REFUSED =
            ServerState.part(() -> Collections.newSetFromMap(new WeakHashMap<>()));

    private Ae2Machines() {
    }

    static boolean isMachine(BlockEntity block) {
        return block instanceof InscriberBlockEntity || block instanceof MolecularAssemblerBlockEntity;
    }

    /** What the machine found, or {@code null} when its owner may not make that. */
    @Nullable
    public static InscriberRecipe filter(InscriberBlockEntity inscriber, @Nullable InscriberRecipe found) {
        //? if <26 {
        if (found == null
                || StageManager.get().book().hasNoCraftLocks()
                || !(inscriber.getLevel() instanceof ServerLevel level)
                // Pressing a name into a plate has no recipe of its own: only a lock on the result counts there.
                || StationGate.mayCraft(inscriber, RecipeIds.of(level.getServer(), found), found.getResultItem())) {
        //?} else {
        /*if (found == null
                || StageManager.get().book().hasNoCraftLocks()
                || !(inscriber.getLevel() instanceof ServerLevel level)
                // Pressing a name into a plate has no recipe of its own: only a lock on the result counts there.
                || StationGate.mayCraft(inscriber, RecipeIds.of(level.getServer(), found), found.result().create())) {
        *///?}
            return found;
        }
        REFUSED.get().add(inscriber);
        return null;
    }

    static void wakeRefused() {
        Set<InscriberBlockEntity> refused = REFUSED.get();
        if (refused.isEmpty()) {
            return;
        }
        List<InscriberBlockEntity> asleep = List.copyOf(refused);
        // Each one comes back here when it is still refused.
        refused.clear();
        for (InscriberBlockEntity inscriber : asleep) {
            if (!inscriber.isRemoved()) {
                inscriber.getMainNode().ifPresent((grid, node) -> grid.getTickManager().wakeDevice(node));
            }
        }
    }
}
