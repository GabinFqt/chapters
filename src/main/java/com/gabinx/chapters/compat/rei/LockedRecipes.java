package com.gabinx.chapters.compat.rei;

import dev.architectury.event.EventResult;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.visibility.DisplayVisibilityPredicate;
import me.shedaniel.rei.api.common.display.Display;

/**
 * REI asks this about each recipe when it opens a page, so a stage change needs no work here. It never says that a recipe
 * must be shown: one that the player, the pack or another mod hides stays hidden.
 */
final class LockedRecipes implements DisplayVisibilityPredicate {
    /** Before REI's own filter, which costs much more than the hash lookups here. */
    @Override
    public double getPriority() {
        return 100;
    }

    @Override
    public EventResult handleDisplay(DisplayCategory<?> category, Display display) {
        return ChaptersReiView.hidden().hides(display) ? EventResult.interruptFalse() : EventResult.pass();
    }
}
