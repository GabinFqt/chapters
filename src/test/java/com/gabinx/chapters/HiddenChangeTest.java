package com.gabinx.chapters;

import com.gabinx.chapters.logic.ClientStageView.Hidden;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.HiddenChange;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;

class HiddenChangeTest {
    /** Water is an item id in one set and a fluid id in the other: the kinds must not mix. */
    @Test
    void onlyTheDifferenceIsHiddenOrShown() {
        Hidden before = new Hidden(Map.of(
                ContentKind.ITEM, Set.of(id("test:kept"), id("test:shown")),
                ContentKind.FLUID, Set.of(id("test:water"))));
        Hidden after = new Hidden(Map.of(
                ContentKind.ITEM, Set.of(id("test:kept"), id("test:water"))));

        HiddenChange change = HiddenChange.between(before, after);

        assertEquals(new Hidden(Map.of(ContentKind.ITEM, Set.of(id("test:water")))), change.toHide());
        assertEquals(new Hidden(Map.of(
                ContentKind.ITEM, Set.of(id("test:shown")),
                ContentKind.FLUID, Set.of(id("test:water")))), change.toShow());
    }

    @Test
    void theSameContentChangesNothing() {
        Hidden hidden = new Hidden(Map.of(ContentKind.RECIPE, Set.of(id("test:recipe"))));
        assertEquals(new HiddenChange(Hidden.NOTHING, Hidden.NOTHING), HiddenChange.between(hidden, hidden));
    }
}
