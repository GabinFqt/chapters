package com.gabinx.chapters.command;

import com.gabinx.chapters.TutorialFixtures;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageDefinition;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.DIAMOND;
import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LockExplanationTest {
    private static final ResourceLocation SOFT = id("test:soft");
    private static final ResourceLocation HARD = id("test:hard");

    private final StageBook book = new StageBook(TutorialFixtures.tutorialCatalog());

    LockExplanationTest() {
        book.replaceDatapack(Map.of(
                SOFT, stage(SOFT, """
                        {'items': ['minecraft:diamond'], 'restrictions': {'preventPickup': false, 'dropFromInventory': false,
                         'preventCraft': false, 'preventUse': false}}"""),
                HARD, stage(HARD, """
                        {'items': [{'id': 'minecraft:diamond', 'hideInViewers': false, 'preventCraft': false,
                         'dropFromInventory': false}]}""")));
    }

    private static StageDefinition stage(ResourceLocation id, String json) {
        return StageDefinition.fromJson(id, JsonParser.parseString(json).getAsJsonObject());
    }

    private LockExplanation diamond(Set<ResourceLocation> owned) {
        return LockExplanation.of(book, ContentKind.ITEM, DIAMOND, owned);
    }

    /** The flags of all the stages count together, as they do for the player, and those of other kinds stay out. */
    @Test
    void theFlagsAreThoseThatStopThePlayer() {
        LockExplanation lock = diamond(Set.of());
        assertTrue(lock.isLocked());
        assertEquals(Map.of(SOFT, false, HARD, false), lock.stages());
        assertEquals(List.of(Restriction.PICKUP, Restriction.JEI, Restriction.USE, Restriction.TRADE), lock.stops());
    }

    @Test
    void oneStageOpensItAndTheOtherStaysMissing() {
        LockExplanation lock = diamond(Set.of(SOFT));
        assertTrue(lock.isListed());
        assertFalse(lock.isLocked());
        assertEquals(Map.of(SOFT, true, HARD, false), lock.stages());
        assertEquals(diamond(Set.of()).stops(), lock.stops());
    }

    /** Having the stage that lists it is not enough here. */
    @Test
    void aStageThatNeedsAnotherOneSaysSo() {
        book.replaceDatapack(Map.of(
                SOFT, stage(SOFT, "{'items': [{'id': 'minecraft:diamond', 'withStages': ['test:hard']}]}"),
                HARD, stage(HARD, "{}")));
        LockExplanation lock = diamond(Set.of(SOFT));
        assertTrue(lock.isLocked());
        assertEquals(Map.of(SOFT, true), lock.stages());
        assertEquals(Map.of(SOFT, Map.of(HARD, false)), lock.with());
        assertFalse(diamond(Set.of(SOFT, HARD)).isLocked());
    }

    @Test
    void whatNoStageListsIsFree() {
        LockExplanation lock = LockExplanation.of(book, ContentKind.ITEM, TutorialFixtures.APPLE, Set.of());
        assertFalse(lock.isListed());
        assertFalse(lock.isLocked());
    }
}
