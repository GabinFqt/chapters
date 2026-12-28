package com.gabinx.chapters;

import com.gabinx.chapters.logic.StageAccounts;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.INTRO_NETHER;
import static com.gabinx.chapters.TutorialFixtures.RECIPE_PICKAXE;
import static com.gabinx.chapters.TutorialFixtures.TIER_MID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rules the FTB Teams listeners apply; the listeners themselves run in {@code TeamGameTests}. */
class StageAccountsTest {
    @Test
    void mergeOnJoinUnionsAllSources() {
        Set<Identifier> merged = StageAccounts.mergeOnPartyJoin(
                Set.of(INTRO_NETHER),
                Set.of(RECIPE_PICKAXE),
                Set.of(INTRO_NETHER)
        );
        assertEquals(Set.of(INTRO_NETHER, RECIPE_PICKAXE), merged);
    }

    @Test
    void mergeOnJoinToleratesMissingSources() {
        assertEquals(Set.of(INTRO_NETHER), StageAccounts.mergeOnPartyJoin(null, Set.of(INTRO_NETHER), null));
    }

    @Test
    void leaveKeepsACopyOfThePartyStages() {
        Set<Identifier> party = new java.util.LinkedHashSet<>(Set.of(INTRO_NETHER));
        Set<Identifier> copy = StageAccounts.stagesAfterPartyLeave(party, Set.of(), true);
        party.add(RECIPE_PICKAXE);
        assertEquals(Set.of(INTRO_NETHER), copy, "later party changes must not reach the copy");
    }

    @Test
    void leaveCanKeepOnlyOwnStages() {
        Set<Identifier> party = Set.of(INTRO_NETHER, RECIPE_PICKAXE);
        assertEquals(Set.of(INTRO_NETHER), StageAccounts.stagesAfterPartyLeave(party, Set.of(INTRO_NETHER, TIER_MID), false),
                "neither the party's other stages nor one that the party has lost");
    }

    @Test
    void migrateLegacyOnlyOntoAPersonalTeamWithStages() {
        assertTrue(StageAccounts.shouldMigrateLegacy(false, false));
        assertFalse(StageAccounts.shouldMigrateLegacy(true, false), "never leak personal stages into a party");
        assertFalse(StageAccounts.shouldMigrateLegacy(false, true), "nothing to migrate");
    }

    /** A stage stays when it was there before or came with what it requires, and goes when what it requires was refused. */
    @Test
    void aWriteOfAnotherModFollowsRequires() {
        Identifier stone = stage("stone");
        Identifier iron = stage("iron");
        Identifier gold = stage("gold");
        Identifier steel = stage("steel");
        Map<Identifier, Set<Identifier>> requires = Map.of(
                iron, Set.of(stone), steel, Set.of(iron), gold, Set.of(stone));
        assertEquals(
                Map.of(iron, Set.of(stone), steel, Set.of(iron)),
                StageAccounts.refusedOnTeam(
                        Set.of(gold), Set.of(gold, iron, steel), id -> requires.getOrDefault(id, Set.of())));
        assertEquals(
                Map.of(),
                StageAccounts.refusedOnTeam(
                        Set.of(), Set.of(steel, iron, stone), id -> requires.getOrDefault(id, Set.of())));
    }

    private static Identifier stage(String path) {
        return Identifier.fromNamespaceAndPath("test", path);
    }
}
