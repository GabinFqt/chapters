package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.LockIndex;
import com.gabinx.chapters.logic.LockRules;
import com.gabinx.chapters.logic.LockTotals;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.RestrictionFlags;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.logic.StageRuleCheck;
import com.gabinx.chapters.logic.VariantLock;
import com.gabinx.chapters.network.EncodedLockIndex;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Stages that name other stages, entries that leave content out, recipe groups and item components. */
class StageRulesTest {
    private static final ResourceLocation A = id("test:a");
    private static final ResourceLocation B = id("test:b");
    private static final ResourceLocation C = id("test:c");
    private static final ResourceLocation GEM = id("mod:gem");
    private static final ResourceLocation ORE = id("mod:ore");
    private static final ResourceLocation WRENCH = id("mod:wrench");

    private final FixedContentCatalog catalog = new FixedContentCatalog()
            .addTag(ContentKind.ITEM, id("mod:shiny"), GEM, ORE)
            .add(ContentKind.ITEM, WRENCH)
            .addTag(ContentKind.RECIPE, id("mod:crushing"), id("mod:crush_ore"), id("other:crush_gem"))
            .add(ContentKind.RECIPE, id("mod:craft_wrench"));
    private final Map<ResourceLocation, StageDefinition> stages = new LinkedHashMap<>();

    /** Whoever has neither stage gets the flags of both, so the exception of one of them does nothing. */
    @Test
    void contentWithOtherFlagsInASecondStageIsReported() {
        stage(A, "{'items': ['@mod']}");
        stage(B, "{'items': [{'id': 'mod:gem', 'preventUse': false}, {'id': 'mod:ore', 'preventUse': false}, 'mod:wrench']}");
        StageProblems problems = new StageProblems();
        StageRuleCheck.checkFlags(book(), problems);
        assertEquals(1, problems.count(), problems.lines().toString());
        String line = problems.lines().getLast();
        assertTrue(line.contains("test:b: locks item 'mod:") && line.contains("' and 1 more of its kind")
                && line.contains("than test:a"), line);
        stage(B, "{'items': ['mod:gem']}");
        problems = new StageProblems();
        StageRuleCheck.checkFlags(book(), problems);
        assertTrue(problems.isEmpty(), "the same flags are the usual way to give two ways to one item");
    }

    @Test
    void theLogCountsWhatEachKindLocks() {
        assertEquals("They lock nothing", LockTotals.of(book().index()));
        stage(A, "{'items': ['@mod', {'id': 'mod:gem', 'components': '[damage=1]'}], 'recipes': ['mod:craft_wrench']}");
        assertEquals("They lock 3 items, 1 recipe", LockTotals.of(book().index()));
    }

    /** {@code /chapters problems} asks while another thread can change the stages. */
    @Test
    void replacedFilesAreReadUnderTheLockOfTheBook() throws InterruptedException {
        StageBook book = book();
        Thread reader = new Thread(() -> StageRuleCheck.checkReplaced(book, new StageProblems()));
        synchronized (book) {
            reader.start();
            reader.join(500);
            assertTrue(reader.isAlive(), "it waits for the one who changes the stages");
        }
        reader.join();
    }

    @Test
    void contentWithStagesNeedsAllOfThemOrAnotherStage() {
        stage(A, "{'items': [{'id': 'mod:gem', 'withStages': ['test:b']}]}");
        stage(C, "{'items': ['mod:gem']}");
        StageBook book = book();
        assertTrue(isLocked(book, GEM, Set.of()));
        assertTrue(isLocked(book, GEM, Set.of(A)));
        assertTrue(isLocked(book, GEM, Set.of(B)), "B does not list the gem");
        assertFalse(isLocked(book, GEM, Set.of(A, B)));
        assertFalse(isLocked(book, GEM, Set.of(C)));

        Set<ResourceLocation> defining = book.index().stages(ContentKind.ITEM).get(GEM);
        assertEquals(Set.of(A, C), defining);
        assertEquals(Set.of(B, C), LockRules.stagesToGain(defining, Set.of(A)));
        assertEquals(Set.of(Set.of(A, B), Set.of(C)), Set.copyOf(LockRules.waysToUnlock(defining)));
        assertEquals(
                Set.of(Set.of(B), Set.of(C)), Set.copyOf(LockRules.waysToUnlock(LockRules.stagesToGain(defining, Set.of(A)))));
    }

    /** "B, or A and B" would only confuse. */
    @Test
    void aLongerWayToTheSameContentIsNotNamed() {
        stage(A, "{'items': [{'id': 'mod:gem', 'withStages': ['test:b']}]}");
        stage(B, "{'items': ['mod:gem']}");
        Set<ResourceLocation> defining = book().index().stages(ContentKind.ITEM).get(GEM);
        assertEquals(Set.of(B), LockRules.stagesToGain(defining, Set.of()));
    }

    @Test
    void theClientLearnsWhichStagesGoTogether() {
        stage(A, "{'items': [{'id': 'mod:gem', 'withStages': ['test:b'], 'hideInJei': false}, 'mod:ore']}");
        LockIndex together = book().index();
        LockIndex sent = EncodedLockIndex.decode(EncodedLockIndex.of(together).bytes()).index();
        assertEquals(together.forClients(), sent);
        assertTrue(LockRules.isLocked(sent.stages(ContentKind.ITEM).get(GEM), Set.of(A)));
        assertFalse(sent.stages(ContentKind.ITEM, Restriction.JEI).containsKey(GEM));

        // The same stages without the condition: a reload must notice, or clients keep the old rule.
        stage(A, "{'items': [{'id': 'mod:gem', 'hideInJei': false}, 'mod:ore']}");
        assertNotEquals(together, book().index());
    }

    @Test
    void anExclusionTakesContentOutOfTheGroupsOfItsStage() {
        stage(A, "{'items': ['@mod', '!#mod:shiny', 'mod:gem']}");
        stage(B, "{'items': ['#mod:shiny', '!mod:gem']}");
        StageBook book = book();
        assertEquals(Set.of(A), book.index().stages(ContentKind.ITEM).get(WRENCH));
        assertEquals(Set.of(B), book.index().stages(ContentKind.ITEM).get(ORE));
        assertEquals(Set.of(A), book.index().stages(ContentKind.ITEM).get(GEM), "listed by itself, so it stays");
        assertEquals(List.of(), contentProblems());
    }

    @Test
    void recipesAreLockedByModAndByType() {
        stage(A, "{'recipes': ['@mod', '!mod:craft_wrench']}");
        stage(B, "{'recipe_types': ['mod:crushing']}");
        assertEquals(
                Map.of(id("mod:crush_ore"), Set.of(A, B), id("other:crush_gem"), Set.of(B)),
                book().index().stages(ContentKind.RECIPE));
        assertEquals(ContentKind.RECIPE, ContentKind.ofScriptEntry("recipe_type:mod:crushing"));
        assertEquals("#mod:crushing", ContentKind.RECIPE.withoutPrefix("recipe_type:mod:crushing"));
        assertTrue(book().needsRunningServer(), "the first load has no recipes yet");
    }

    /** The components themselves need the registries of a game: {@code StageRuleGameTests} reads some. */
    @Test
    void componentsLockNothingOfTheItemItself() {
        stage(A, "{'items': [{'id': 'mod:gem', 'components': {'b': 1.0, 'a': {'d': 2, 'c': 3}}, 'preventUse': false}]}");
        stage(B, "{'items': [{'id': 'mod:gem', 'components': {'a': {'c': 3, 'd': 2}, 'b': 1}}]}");
        StageBook book = book();
        assertFalse(isLocked(book, GEM, Set.of()));
        assertTrue(book.isListed(ContentKind.ITEM, GEM));
        LockIndex sent = EncodedLockIndex.decode(EncodedLockIndex.of(book.index()).bytes()).index();
        assertEquals(book.index().variants(), sent.variants());
        VariantLock lock = sent.variants().get(GEM).getFirst();
        assertEquals("{\"components\":{\"a\":{\"c\":3,\"d\":2},\"b\":1}}", lock.components());
        assertEquals(Set.of(A, B), lock.stages());
        assertTrue(lock.flags().allows(Restriction.USE));
    }

    @Test
    void mistakesAreReported() {
        stage(A, "{'requires': ['test:b', 'test:none'], 'items': [{'id': 'mod:gem', 'withStages': ['test:a', 'test:gone']}]}");
        stage(B, "{'requires': ['test:a']}");
        StageProblems rules = new StageProblems();
        StageRuleCheck.check(stages, rules);
        String found = String.join("\n", rules.lines());
        for (String expected : List.of(
                "requires 'test:none', which no file or script defines",
                "requires itself, so nobody can get it: test:a > test:b > test:a",
                "withStages names the stage itself",
                "withStages names 'test:gone'")) {
            assertTrue(found.contains(expected), expected + "\n" + found);
        }

        stages.clear();
        stage(A, "{'items': ['mod:gem', '!mod:ore'], 'recipes': ['@mod', '!@mod'], 'recipe_types': ['mod:none']}");
        String content = String.join("\n", contentProblems());
        for (String expected : List.of(
                "recipe_type 'mod:none' is unknown or matches no recipe",
                "the item entries have a '!' but no #tag or @mod to take it out of",
                "'@mod' is listed with and without '!'")) {
            assertTrue(content.contains(expected), expected + "\n" + content);
        }

        StageProblems shape = new StageProblems();
        StageJsonCheck.check(json("{'requires': 'test:b', 'items': ['!!mod:gem', {'id': 'mod:gem', 'withStages': ['no id']}]}"),
                shape.forStage(A));
        assertEquals(3, shape.count(), shape.lines().toString());
    }

    @Test
    void aWholeModIsLockedInEveryKind() {
        catalog.add(ContentKind.BLOCK, id("mod:anvil")).add(ContentKind.SCREEN, id("mod:press"))
                .add(ContentKind.ENTITY, id("mod:robot")).add(ContentKind.FLUID, id("mod:oil"));
        stage(A, "{'mods': ['mod'], 'entities': ['!@mod'], 'items': ['!mod:gem']}");
        stage(B, "{'items': ['@mod']}");
        LockIndex index = book().index();
        assertEquals(Set.of(A), index.stages(ContentKind.BLOCK).get(id("mod:anvil")));
        assertEquals(Set.of(A), index.stages(ContentKind.SCREEN).get(id("mod:press")));
        assertEquals(Set.of(A), index.stages(ContentKind.RECIPE).get(id("mod:craft_wrench")));
        assertEquals(Set.of(A, B), index.stages(ContentKind.FLUID).get(id("mod:oil")));
        assertEquals(Set.of(A, B), index.stages(ContentKind.ITEM).get(ORE));
        assertEquals(Set.of(B), index.stages(ContentKind.ITEM).get(GEM));
        assertEquals(Map.of(), index.stages(ContentKind.ENTITY), "left out");
        assertEquals(List.of(), contentProblems());

        StageDefinition.Builder script = new StageDefinition.Builder(A);
        script.add(ContentKind.ITEM, "mod:@mod", RestrictionFlags.ALL);
        assertEquals(StageDefinition.fromJson(A, json("{'mods': ['mod']}")).content(), script.build().content());

        stages.clear();
        stage(A, "{'mods': ['nothere'], 'items': ['mod:nothere']}");
        String problems = String.join("\n", contentProblems());
        assertTrue(problems.contains("'mod:@nothere' matches nothing") && problems.contains("write 'mod:@nothere'"), problems);
    }

    @Test
    void aStageWithoutANamespaceIsReportedWithItsRealId() {
        stage(id("iron_age"), "{}");
        stage(A, "{'requires': ['b']}");
        stage(B, "{}");
        StageProblems rules = new StageProblems();
        StageRuleCheck.check(stages, rules);
        String found = String.join("\n", rules.lines());
        assertEquals(2, rules.count(), found);
        assertTrue(found.contains("it is really 'minecraft:iron_age'"), found);
        assertTrue(found.contains("an id without a namespace means 'minecraft:', so write 'test:b'"), found);
    }

    private List<String> contentProblems() {
        StageProblems problems = new StageProblems();
        StageContentCheck.check(stages.values(), catalog, problems);
        return problems.isEmpty() ? List.of() : problems.lines();
    }

    private void stage(ResourceLocation stage, String json) {
        stages.put(stage, StageDefinition.fromJson(stage, json(json)));
    }

    private static JsonObject json(String json) {
        return JsonParser.parseString(json).getAsJsonObject();
    }

    private StageBook book() {
        StageBook book = new StageBook(catalog);
        book.replaceDatapack(stages);
        return book;
    }

    private static boolean isLocked(StageBook book, ResourceLocation item, Set<ResourceLocation> owned) {
        return book.isRestricted(ContentKind.ITEM, item, owned, Restriction.PICKUP);
    }
}
