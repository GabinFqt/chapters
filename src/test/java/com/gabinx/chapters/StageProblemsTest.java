package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageContentCheck;
import com.gabinx.chapters.logic.StageDefinition;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.gabinx.chapters.logic.StageProblems;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.gabinx.chapters.TutorialFixtures.id;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StageProblemsTest {
    private static final ResourceLocation STAGE = id("test:stage");

    private static List<String> check(String json) {
        List<String> problems = new ArrayList<>();
        StageJsonCheck.check(JsonParser.parseString(json), problems::add);
        return problems;
    }

    @Test
    void wrongShapeNamesTheKey() {
        assertEquals("\"items\" must be a list, found \"minecraft:diamond\"",
                assertThrows(JsonParseException.class, () -> check("{'items': 'minecraft:diamond'}")).getMessage());
        assertEquals("\"fluid_namespaces\" must be a list, found an object",
                assertThrows(JsonParseException.class, () -> check("{'fluid_namespaces': {}}")).getMessage());
        assertThrows(JsonParseException.class, () -> check("[]"));
    }

    @Test
    void validEntriesAreSilent() {
        assertEquals(List.of(), check("""
                {'items': ['minecraft:diamond', ' stick ', '#c:ingots', '@create', {'id': 'a:b', 'hideInJei': false}],
                 'recipes': ['a:b/c'], 'namespaces': ['create', '@mekanism'], 'restrictions': {'preventCraft': true}}"""));
    }

    @Test
    void droppedEntriesAndFlagsAreReported() {
        assertEquals(List.of(
                "items: 'Minecraft:Diamond' is not a valid id",
                "items: '#' is not a valid id",
                "items: entry 3 has no id",
                "items 'a:b': \"hideInJei\" must be true or false, found \"no\", so it is ignored",
                "recipes: 'a b' is not a valid id",
                "namespaces: 'My Mod' is not a valid id",
                "\"restrictions\" must be an object, found true, so it is ignored"
        ), check("""
                {'items': ['Minecraft:Diamond', '#', {'hideInJei': true}, {'id': 'a:b', 'hideInJei': 'no'}],
                 'recipes': ['a b'], 'namespaces': ['My Mod'], 'restrictions': true}"""));
    }

    @Test
    void unknownKeysAreReported() {
        assertEquals(List.of(
                "unknown key \"item\", so it is ignored",
                "unknown key \"hideInJei\", so it is ignored",
                "items 'a:b': unknown key \"preventCrafting\", so it is ignored",
                "restrictions: unknown key \"hideInJEI\", so it is ignored"
        ), check("""
                {'item': ['a:b'], 'hideInJei': false, '_comment': 'why',
                 'items': [{'id': 'a:b', 'preventCrafting': true, '_why': 1}, {'item': 'a:c', 'preventUse': false}],
                 'restrictions': {'hideInJEI': false, 'preventCraft': true}}"""));
    }

    @Test
    void contentTheGameDoesNotHaveIsReported() {
        JsonObject json = JsonParser.parseString("""
                {'items': ['minecraft:diamond', 'minecraft:dimaond', '#test:none', '@absent', '@minecraft'],
                 'recipes': ['test:none'], 'dimensions': ['test:nowhere', '@absent']}""").getAsJsonObject();
        StageProblems problems = new StageProblems();
        StageContentCheck.check(
                List.of(StageDefinition.fromJson(STAGE, json)),
                TutorialFixtures.tutorialCatalog(),
                problems);
        assertEquals(List.of(
                "Stage definitions: 6 problems in 1 stage",
                "  test:stage: unknown item 'minecraft:dimaond'; unknown recipe 'test:none'; "
                        + "unknown dimension 'test:nowhere'; item tag '#test:none' is empty or unknown; "
                        + "'@absent' matches no item or fluid; and 1 more"
        ), problems.lines());
    }

    /** Of a mod whose items the game has: only what the entry asked for is missing. */
    @Test
    void aWholeModOnlyNamesTheKindsThatItAskedFor() {
        JsonObject json = JsonParser.parseString("""
                {'items': ['minecraft:diamond'], 'fluid_namespaces': ['mekanism']}""").getAsJsonObject();
        StageProblems problems = new StageProblems();
        StageContentCheck.check(
                List.of(StageDefinition.fromJson(STAGE, json)),
                new FixedContentCatalog().add(ContentKind.ITEM, id("minecraft:diamond")).add(ContentKind.ITEM, id("mekanism:ingot")),
                problems);
        assertEquals(List.of(
                "Stage definitions: 1 problem in 1 stage",
                "  test:stage: '@mekanism' matches no fluid"
        ), problems.lines());
    }

    @Test
    void aBigPackStaysShort() {
        StageProblems problems = new StageProblems();
        for (int stage = 0; stage < 50; stage++) {
            for (int entry = 0; entry < 100; entry++) {
                problems.add(id("test:s" + stage), "problem " + entry);
            }
        }
        List<String> lines = problems.lines();
        assertEquals(22, lines.size(), "header, 20 stages, and the count of the others");
        assertEquals("Stage definitions: 5000 problems in 50 stages", lines.getFirst());
        assertTrue(lines.get(1).endsWith("; and 95 more"), lines.get(1));
        assertEquals("  and 30 more stages", lines.getLast());
    }
}
