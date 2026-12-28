package com.gabinx.chapters.compat.mekanism;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.message.LockMessages;
import com.gabinx.chapters.stage.ChemicalInteractionActor;
import com.gabinx.chapters.stage.LockResolver;
import mekanism.api.AutomationType;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** {@code preventTransfer} of a chemical, for the Mekanism mixins. The client never refuses: the server corrects it. */
@SuppressWarnings("removal")
public final class ChemicalGate {
    /** Set while {@link #refusesSimulated} runs an extraction that comes back through the same mixin. */
    private static final ThreadLocal<Boolean> SIMULATING = new ThreadLocal<>();

    private ChemicalGate() {
    }

    /** Tells the player when it refuses. */
    public static boolean refuses(@Nullable Player player, ChemicalStack stack) {
        if (!(player instanceof ServerPlayer serverPlayer) || LockResolver.isFree(player) || stack.isEmpty()) {
            return false;
        }
        ResourceLocation chemical = MekanismAPI.CHEMICAL_REGISTRY.getKey(stack.getChemical());
        if (!LockResolver.isChemicalRestricted(serverPlayer, chemical, Restriction.TRANSFER)) {
            return false;
        }
        LockMessages.chemical(serverPlayer, chemical, stack.getTextComponent());
        return true;
    }

    /** For the player whose container click is running. Without one, a machine is ticking and nothing is refused. */
    public static boolean refusesClicker(ChemicalStack stack) {
        return refuses(ChemicalInteractionActor.get(), stack);
    }

    /** Same for a transfer whose kind Mekanism tells. {@code null} when it does not. */
    public static boolean refusesTransfer(@Nullable AutomationType type, ChemicalStack stack) {
        return type != AutomationType.EXTERNAL && refusesClicker(stack);
    }

    /**
     * An extraction by amount does not say which chemical would come out. Whether a player is behind it, so that
     * {@link #refusesSimulated} has to find out.
     */
    public static boolean mustSimulate(long amount, @Nullable AutomationType type) {
        return amount != 0
                && type != AutomationType.EXTERNAL
                && ChemicalInteractionActor.get() instanceof ServerPlayer
                && SIMULATING.get() == null;
    }

    /** @param extraction must only simulate: the real one runs after this check, and not at all when it refuses */
    public static boolean refusesSimulated(Supplier<ChemicalStack> extraction) {
        SIMULATING.set(true);
        try {
            return refusesClicker(extraction.get());
        } finally {
            SIMULATING.remove();
        }
    }
}
