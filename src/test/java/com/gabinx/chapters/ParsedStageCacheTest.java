package com.gabinx.chapters;

import com.gabinx.chapters.logic.ParsedStageCache;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.TIER_EARLY;
import static com.gabinx.chapters.TutorialFixtures.TIER_MID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

class ParsedStageCacheTest {
    private final ParsedStageCache<String> cache = new ParsedStageCache<>();
    private final Set<String> raw = new HashSet<>(Set.of(TIER_EARLY.toString()));

    @Test
    void reusesParsedSetWhileStringsUnchanged() {
        Set<?> first = cache.get("team", raw);
        assertEquals(Set.of(TIER_EARLY), first);
        assertSame(first, cache.get("team", raw));
    }

    @Test
    void inPlaceMutationIsSeen() {
        cache.get("team", raw);
        raw.add(TIER_MID.toString());
        raw.add("Not A Valid Id");
        assertEquals(Set.of(TIER_EARLY, TIER_MID), cache.get("team", raw));

        raw.clear();
        assertEquals(Set.of(), cache.get("team", raw));
    }

    @Test
    void replacedSetIsSeen() {
        cache.get("team", raw);
        assertEquals(Set.of(TIER_MID), cache.get("team", new HashSet<>(Set.of(TIER_MID.toString()))));
    }

    /** One stage for another in the same set: only the change event of the team tells. */
    @Test
    void invalidateRereadsASwapInPlace() {
        cache.get("team", raw);
        raw.clear();
        raw.add(TIER_MID.toString());
        cache.invalidate("team");
        assertEquals(Set.of(TIER_MID), cache.get("team", raw));
    }
}
