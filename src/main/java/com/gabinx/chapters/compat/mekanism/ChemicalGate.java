package com.gabinx.chapters.compat.mekanism;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.stage.ChemicalInteractionActor;
import com.gabinx.chapters.stage.LockResolver;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** {@code preventTransfer} of a chemical, for the Mekanism mixins. The client never refuses: the server corrects it. */
@SuppressWarnings("removal")
public final class ChemicalGate {
    private ChemicalGate() {
    }

    public static boolean refuses(@Nullable Player player, ChemicalStack stack) {
        return player instanceof ServerPlayer serverPlayer
                && !stack.isEmpty()
                && LockResolver.isChemicalRestricted(
                        serverPlayer, MekanismAPI.CHEMICAL_REGISTRY.getKey(stack.getChemical()), Restriction.TRANSFER);
    }

    /** For the player whose container click is running. Without one, a machine is ticking and nothing is refused. */
    public static boolean refusesClicker(ChemicalStack stack) {
        return refuses(ChemicalInteractionActor.get(), stack);
    }
}
