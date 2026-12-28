package com.gabinx.chapters;

import com.gabinx.chapters.logic.StageDiff;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StageDiffTest {
    @Test
    void reportsBothSidesOfAChangeAndNothingElse() {
        StageDiff diff = StageDiff.between(
                Set.of(id("a:kept"), id("a:lost")),
                Set.of(id("a:kept"), id("a:gained")));
        assertEquals(Set.of(id("a:gained")), diff.added());
        assertEquals(Set.of(id("a:lost")), diff.removed());
    }
}
