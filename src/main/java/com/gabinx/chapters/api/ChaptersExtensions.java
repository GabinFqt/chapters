package com.gabinx.chapters.api;

import com.gabinx.chapters.api.extension.ExtraSlots;
import com.gabinx.chapters.api.extension.StageEffects;
import com.gabinx.chapters.api.extension.StageOwnership;
import com.gabinx.chapters.api.extension.StageSource;
import com.gabinx.chapters.stage.EffectiveStages;
import com.gabinx.chapters.stage.Extensions;
import com.gabinx.chapters.stage.StageChanges;
import net.minecraft.server.level.ServerPlayer;

import java.util.Collection;

/**
 * Plugs a mod into Chapters. The bridges to Curios and FTB Teams use the same methods.
 * <p>
 * Call them in the constructor of your mod. Later they throw {@link IllegalStateException}: what is registered stays for
 * the whole run of the game, for every server. {@link LockKind} and {@link MachineGate} register the rest.
 */
public final class ChaptersExtensions {
    private ChaptersExtensions() {
    }

    /**
     * Decides whose stages count for a player.
     *
     * @throws IllegalStateException also when another mod does it already: a player cannot have two teams
     */
    public static void registerOwnership(StageOwnership ownership) {
        EffectiveStages.use(ownership);
    }

    /** For a {@link StageOwnership}: tells these players about their new stages, and everybody who listens. */
    public static void publishChanges(Collection<ServerPlayer> players) {
        StageChanges.publish(players);
    }

    /** Adds slots to those that are checked. */
    public static void registerSlots(ExtraSlots slots) {
        Extensions.add(slots);
    }

    /** Adds stages. When two sources define the same one, the last registered wins. */
    public static void registerStages(StageSource source) {
        Extensions.add(source);
    }

    /** Adds something to do after a change. */
    public static void registerEffects(StageEffects effects) {
        Extensions.add(effects);
    }

    /**
     * Says that some locks do nothing, such as after an update of a mod whose code you hook into. Operators read it at
     * login and in {@code /chapters problems}, and with {@code strictLoading} the server does not start. Unlike the rest
     * of this class, you can call it until the server starts.
     *
     * @param what what is not enforced, such as {@code "locked recipes in the ovens of My Machines"}
     */
    public static void reportNotEnforced(String what) {
        Extensions.reportNotEnforced(what);
    }
}
