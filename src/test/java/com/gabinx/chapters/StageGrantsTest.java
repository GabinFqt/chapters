package com.gabinx.chapters;

import com.gabinx.chapters.logic.BothSets;
import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageBook;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageGrants.Trigger;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.gabinx.chapters.logic.StageRuleCheck;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What gives a stage, and the stages of the whole server. */
class StageGrantsTest {
    private static final ResourceLocation A = id("test:a");
    private static final ResourceLocation B = id("test:b");
    private static final ResourceLocation C = id("test:c");

    private final FixedContentCatalog catalog = new FixedContentCatalog()
            .addTag(ContentKind.ENTITY, id("mod:bosses"), id("mod:king"), id("mod:queen"))
            .add(ContentKind.ITEM, id("mod:gem"));
    private final Map<ResourceLocation, StageDefinition> stages = new LinkedHashMap<>();

    @Test
    void oneThingGivesItsStagesInTheOrderTheyRequireEachOther() {
        stage(C, "{'requires': ['test:b'], 'grantedBy': {'kills': ['mod:king']}}");
        stage(B, "{'requires': ['test:a'], 'grantedBy': {'kills': ['#mod:bosses']}}");
        stage(A, "{'grantedBy': {'kills': ['@mod'], 'items': ['mod:gem']}}");
        StageBook book = book();
        assertEquals(List.of(A, B, C), book.grants().givenBy(Trigger.KILLS, id("mod:king")));
        assertEquals(List.of(A, B), book.grants().givenBy(Trigger.KILLS, id("mod:queen")));
        assertEquals(List.of(A), book.grants().givenBy(Trigger.ITEMS, id("mod:gem")));
        assertEquals(List.of(), book.grants().givenBy(Trigger.ITEMS, id("mod:king")));
        assertFalse(book.grants().uses(Trigger.DIMENSIONS));
    }

    @Test
    void mistakesAreReported() {
        List<String> problems = new ArrayList<>();
        StageJsonCheck.check(json("{'global': 'yes', 'grantedBy': {'kill': [], 'items': 'mod:gem', 'advancements': ['#a:b'], '_why': 1}}"), problems::add);
        assertEquals(4, problems.size(), problems.toString());

        stage(A, "{'grantedBy': {'kills': ['mod:nobody', 'mod:king'], 'items': ['mod:gem']}, 'items': ['mod:gem']}");
        stage(B, "{'grantedBy': {'items': ['mod:gem']}}");
        StageProblems unknown = new StageProblems();
        StageContentCheck.check(stages.values(), catalog, unknown);
        assertEquals(1, unknown.count(), unknown.lines().toString());
        StageProblems own = new StageProblems();
        StageRuleCheck.checkGrants(book(), own);
        assertEquals(1, own.count(), "only a stage that locks what gives it: " + own.lines());
    }

    @Test
    void aStageFileIsChangedOneLineAtATime() {
        StageFile file = new StageFile();
        assertTrue(file.grant(Trigger.KILLS, "wither", true));
        assertFalse(file.grant(Trigger.KILLS, "minecraft:wither", true), "it is there already");
        assertFalse(file.grant(Trigger.ADVANCEMENTS, "#a:b", true), "advancements have no tags");
        file.global(true);
        StageDefinition read = StageDefinition.fromJson(A, file.json());
        assertTrue(read.global());
        assertEquals("minecraft:wither", read.grants().of(Trigger.KILLS).getFirst().text());
        assertTrue(file.grant(Trigger.KILLS, "minecraft:wither", false));
        file.global(false);
        assertEquals(Set.of("$schema"), file.json().keySet());
    }

    @Test
    void theStagesOfTheServerComeOnTop() {
        Set<ResourceLocation> own = Set.of(A, B);
        assertSame(own, BothSets.of(own, Set.of()));
        assertEquals(null, BothSets.of(null, own), "a player whom nobody knows stays unknown");
        assertEquals(Set.of(A, B, C), BothSets.of(own, Set.of(B, C)));
        assertEquals(BothSets.of(own, Set.of(B, C)), Set.of(A, B, C));
    }

    private StageBook book() {
        StageBook book = new StageBook(catalog);
        book.replaceDatapack(stages);
        return book;
    }

    private void stage(ResourceLocation id, String json) {
        stages.put(id, StageDefinition.fromJson(id, json(json)));
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text.replace('\'', '"')).getAsJsonObject();
    }
}
