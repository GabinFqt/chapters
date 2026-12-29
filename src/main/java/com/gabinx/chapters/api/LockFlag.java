package com.gabinx.chapters.api;

import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.RestrictionFlags;

import java.util.EnumSet;
import java.util.Set;

/** One effect of a lock, which a pack can turn off for a stage or an entry. Later versions can add constants. */
public enum LockFlag {
    PREVENT_PICKUP(Restriction.PICKUP),
    DROP_FROM_INVENTORY(Restriction.INVENTORY),
    PREVENT_CRAFT(Restriction.CRAFT),
    HIDE_IN_RECIPE_VIEWERS(Restriction.JEI),
    PREVENT_TRANSFER(Restriction.TRANSFER),
    PREVENT_TRAVEL(Restriction.TRAVEL),
    PREVENT_USE(Restriction.USE),
    /** Crafts outside the crafting grid. Off as well when {@link #PREVENT_CRAFT} is. */
    PREVENT_STATION_CRAFT(Restriction.STATION),
    PREVENT_ATTACK(Restriction.ATTACK),
    /** Right clicks on an entity, clicks on a block, those that open its screen too. */
    PREVENT_INTERACT(Restriction.INTERACT),
    PREVENT_SPAWN(Restriction.SPAWN),
    /** Off until a pack turns it on. */
    PREVENT_LOOT(Restriction.LOOT),
    PREVENT_PLACE(Restriction.PLACE),
    PREVENT_BREAK(Restriction.BREAK),
    /** Screens, whatever opens them. */
    PREVENT_OPEN(Restriction.OPEN),
    /** Trades with villagers and wandering traders, and what piglins give for gold. */
    PREVENT_TRADE(Restriction.TRADE),
    /** Walking into a structure. Off until a pack turns it on. */
    PREVENT_ENTER(Restriction.ENTER);

    private final Restriction restriction;

    LockFlag(Restriction restriction) {
        this.restriction = restriction;
    }

    /** As it is written in a stage file, such as {@code preventUse}. */
    public String key() {
        return restriction.key();
    }

    Restriction restriction() {
        return restriction;
    }

    static Set<LockFlag> activeIn(RestrictionFlags flags) {
        Set<LockFlag> active = EnumSet.noneOf(LockFlag.class);
        for (LockFlag flag : values()) {
            if (flags.allows(flag.restriction)) {
                active.add(flag);
            }
        }
        return active;
    }
}
