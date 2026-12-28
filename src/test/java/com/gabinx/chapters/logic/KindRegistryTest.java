package com.gabinx.chapters.logic;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class KindRegistryTest {
    private final KindRegistry registry = new KindRegistry();

    /** Mods are constructed in parallel, so the order of the calls is not the same in every run. */
    @Test
    void addedKindsAreNumberedByName() {
        ContentKind.named("spell").registerIn(registry);
        ContentKind.named("block").registerIn(registry);
        assertEquals(List.of("block", "spell"), Arrays.stream(registry.all()).map(ContentKind::noun).toList());
        assertEquals(1, registry.all()[1].ordinal());
    }

    @Test
    void aKindThatComesAfterTheFirstReadIsRefused() {
        registry.all();
        assertThrows(IllegalStateException.class, () -> ContentKind.named("spell").registerIn(registry));
    }

    @Test
    void aNameMeansOneThing() {
        ContentKind.named("spell").registerIn(registry);
        for (ContentKind.Builder taken : List.of(
                ContentKind.named("spell").listKey("magic"),
                ContentKind.named("magic").listKey("spells"),
                ContentKind.named("magic").listKey("restrictions"),
                ContentKind.named("magic").tagsAre("spell"))) {
            assertThrows(IllegalArgumentException.class, () -> taken.registerIn(registry));
        }
        assertThrows(IllegalArgumentException.class, () -> ContentKind.named("Two words"));
    }
}
