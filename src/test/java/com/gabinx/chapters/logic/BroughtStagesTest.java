package com.gabinx.chapters.logic;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

//? if >=26 {
/*import net.minecraft.nbt.NbtOps;
*///?}

class BroughtStagesTest {
    private static final ResourceLocation A = stage("a");
    private static final ResourceLocation B = stage("b");
    private static final ResourceLocation C = stage("c");
    private static final ResourceLocation D = stage("d");
    private static final UUID FIRST = UUID.randomUUID();
    private static final UUID SECOND = UUID.randomUUID();
    private static final Function<ResourceLocation, Set<ResourceLocation>> FREE = stage -> Set.of();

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
        Map<ResourceLocation, Set<ResourceLocation>> requires = Map.of(D, Set.of(B), B, Set.of(A));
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
        //? if <26 {
        BroughtStages loaded = BroughtStages.load(brought.save());
        //?} else {
        /*BroughtStages loaded = BroughtStages.CODEC.parse(
                NbtOps.INSTANCE, BroughtStages.CODEC.encodeStart(NbtOps.INSTANCE, brought).getOrThrow()).getOrThrow();
        *///?}
        assertEquals(Set.of(B), loaded.takeHeldBack(FIRST));
        assertEquals(Set.of(), loaded.takeHeldBack(FIRST));
        assertEquals(Set.of(A), loaded.leave(FIRST, Set.of(A), false, FREE));
    }

    private static ResourceLocation stage(String path) {
        return ResourceLocation.fromNamespaceAndPath("test", path);
    }
}
