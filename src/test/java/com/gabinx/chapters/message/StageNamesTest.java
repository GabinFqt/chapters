package com.gabinx.chapters.message;

import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageDisplay;
import com.gabinx.chapters.stage.ServerState;
import com.gabinx.chapters.stage.StageManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StageNamesTest {
    private static final ResourceLocation IRON = id("mypack:iron_age");

    @AfterEach
    void forget() {
        ServerState.drop();
    }

    @Test
    void anIdBecomesWords() {
        assertEquals("Iron Age", StageNames.inWords(IRON));
        assertEquals("Tier 1 Early", StageNames.inWords(id("mypack:tier/1-early")));
        assertEquals("Iron Age", StageNames.forPlayers(IRON, StageDisplay.DEFAULT).getString());
    }

    @Test
    void aNameWinsAndAHiddenStageSaysNothing() {
        assertEquals("Steel", StageNames.forPlayers(IRON, new StageDisplay(Component.literal("Steel"), false)).getString());
        assertNull(StageNames.forPlayers(IRON, new StageDisplay(Component.literal("Steel"), true)));
    }

    /** Checks which names are there: the words between them come from the language file. */
    @Test
    void manyStagesAreCounted() {
        assertNull(StageNames.join(List.of(), "or"));
        assertEquals("S0", StageNames.join(names(1), "or").getString());
        assertEquals(Component.translatable("chapters.stages.or",
                        Component.translatable("chapters.stages.and_next", Component.literal("S0"), Component.literal("S1")),
                        Component.literal("S2")),
                StageNames.join(names(3), "or"));
        assertEquals(Component.translatable("chapters.stages.or_others",
                        Component.translatable("chapters.stages.and_next",
                                Component.translatable("chapters.stages.and_next", Component.literal("S0"), Component.literal("S1")),
                                Component.literal("S2")),
                        2),
                StageNames.join(names(5), "or"));
    }

    /** A player who reads "Iron Age" alone would think that it is enough. */
    @Test
    void stagesThatGoTogetherAreNamedTogether() {
        ResourceLocation nether = id("mypack:nether");
        ResourceLocation ocean = id("mypack:ocean");
        Component netherAndOcean = Component.translatable("chapters.stages.and", name("nether", "Nether"), name("ocean", "Ocean"));
        assertEquals(
                Component.translatable("chapters.stages.or_together", name("iron_age", "Iron Age"), netherAndOcean),
                StageNames.ofWays(List.of(Set.of(IRON), new LinkedHashSet<>(List.of(nether, ocean))), stage -> StageDisplay.DEFAULT));

        StageDisplay hidden = new StageDisplay(null, true);
        assertEquals(
                Component.translatable("chapters.stages.and", name("nether", "Nether"), Component.translatable("chapters.stages.secret")),
                StageNames.ofWays(List.of(Set.of(nether, ocean)), stage -> stage.equals(ocean) ? hidden : StageDisplay.DEFAULT));
        assertNull(StageNames.ofWays(List.of(Set.of(nether, ocean)), stage -> hidden));
    }

    private static Component name(String path, String words) {
        return Component.translatableWithFallback("chapters.stage.mypack." + path, words);
    }

    private static List<Component> names(int count) {
        return IntStream.range(0, count).<Component>mapToObj(i -> Component.literal("S" + i)).toList();
    }

    @Test
    void aStageThatNobodyDefinedIsReportedOnceUntilSomebodyDoes() {
        StageManager.get().book().replaceDatapack(Map.of(IRON, new StageDefinition(IRON, Map.of())));
        ResourceLocation typed = id("iron_age");
        UnknownGrants.check("A test", IRON);
        UnknownGrants.check("A test", typed);
        UnknownGrants.check("Somebody else", typed);
        assertEquals(1, UnknownGrants.lines().size());
        String line = UnknownGrants.lines().getFirst();
        assertTrue(line.startsWith("'minecraft:iron_age'") && line.contains("A test")
                && line.contains("Did you mean 'mypack:iron_age'?"), line);

        StageManager.get().book().replaceDatapack(Map.of(typed, new StageDefinition(typed, Map.of())));
        assertEquals(List.of(), UnknownGrants.lines());
    }
}
