package com.gabinx.chapters.event;

import com.gabinx.chapters.stage.LockResolver;
import net.minecraft.world.entity.player.Player;

/**
 * Who locks do not stop. One rule for all of them, so that nobody has to remember which lock follows which:
 * <ul>
 * <li>A player in <b>creative or spectator mode</b> builds and tests the pack. No lock stops them: not for holding,
 * using, wearing, picking up, crafting, moving fluids and chemicals, or travelling. Back in survival, every lock holds
 * again, and the inventory check throws out what they may not hold within a second.</li>
 * <li>A <b>fake player</b> is a machine: see {@link LockResolver#isMachine}.</li>
 * </ul>
 * Two things look at stages and not at the game mode: what JEI and EMI hide, and a machine that follows its owner.
 */
public final class Exemptions {
    private Exemptions() {
    }

    /** Every hook and handler that has a player asks this. On the client too, where the use of an item is predicted. */
    public static boolean isFree(Player player) {
        return LockResolver.isExemptFromActionLocks(player);
    }
}
