package com.gabinx.chapters.logic;

import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BroughtStagesTest {
    private static final Identifier A = stage("a");
    private static final Identifier B = stage("b");
    private static final Identifier C = stage("c");
    private static final Identifier D = stage("d");
    private static final UUID FIRST = UUID.randomUUID();
    private static final UUID SECOND = UUID.randomUUID();
    private static final Function<Identifier, Set<Identifier>> FREE = stage -> Set.of();

    @Test
    void onlyWhatNobodyElseBroughtLeaves() {
        BroughtStages brought = new BroughtStages();
        brought.join(FIRST, Set.of(A), Set.of(A, B, C, D), Set.of());
        brought.join(SECOND, Set.of(A, B, C, D), Set.of(A, C), Set.of());
        brought.earn(D);
        assertEquals(Set.of(B), brought.leave(FIRST, Set.of(A, B, C, D), false, FREE));
        assertEquals(Set.of(C), brought.leave(SECOND, Set.of(A, C, D), false, FREE));
        assertTrue(brought.isEmpty());
    }

    /** Taking a required stage away would leave the party with a stage it could never get in that order. */
    @Test
    void whatAStageThatStaysRequiresStaysToo() {
        BroughtStages brought = new BroughtStages();
        brought.join(FIRST, Set.of(), Set.of(A, B, C), Set.of());
        brought.earn(D);
        Map<Identifier, Set<Identifier>> requires = Map.of(D, Set.of(B), B, Set.of(A));
        assertEquals(Set.of(C), brought.leave(
                FIRST, Set.of(A, B, C, D), false, stage -> requires.getOrDefault(stage, Set.of())));
    }

    @Test
    void aPartyThatKeepsAllOfThemOwnsThemFromThenOn() {
        BroughtStages brought = new BroughtStages();
        brought.join(FIRST, Set.of(), Set.of(A), Set.of());
        assertEquals(Set.of(), brought.leave(FIRST, Set.of(A), true, FREE));
        brought.join(SECOND, Set.of(A), Set.of(A), Set.of());
        assertEquals(Set.of(), brought.leave(SECOND, Set.of(A), false, FREE));
    }

    @Test
    void aStageThatWasTakenAwayAndCameBackIsNotTheirs() {
        BroughtStages brought = new BroughtStages();
        brought.join(FIRST, Set.of(), Set.of(A), Set.of());
        assertTrue(brought.keepOnly(Set.of()));
        assertEquals(Set.of(), brought.leave(FIRST, Set.of(A), false, FREE));
    }

    @Test
    void savedAndLoadedAgain() {
        BroughtStages brought = new BroughtStages();
        brought.join(FIRST, Set.of(), Set.of(A, B), Set.of(B));
        BroughtStages loaded = BroughtStages.CODEC.parse(
                NbtOps.INSTANCE, BroughtStages.CODEC.encodeStart(NbtOps.INSTANCE, brought).getOrThrow()).getOrThrow();
        assertEquals(Set.of(B), loaded.takeHeldBack(FIRST));
        assertEquals(Set.of(), loaded.takeHeldBack(FIRST));
        assertEquals(Set.of(A), loaded.leave(FIRST, Set.of(A), false, FREE));
    }

    private static Identifier stage(String path) {
        return Identifier.fromNamespaceAndPath("test", path);
    }
}
