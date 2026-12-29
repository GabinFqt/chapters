package com.gabinx.chapters;

import com.gabinx.chapters.logic.ScriptStage;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A script writes one list for every kind; the rest of Chapters only reads stage files. */
class ScriptStageTest {
    @Test
    void entriesGoToTheListOfTheirKind() {
        List<String> problems = new ArrayList<>();
        JsonObject file = ScriptStage.toFile(List.of(
                "minecraft:stick", "#c:ingots", "!minecraft:iron_ingot", "@create", "fluid:minecraft:lava",
                "recipe_type:minecraft:smelting", "entity:@mobs",
                Map.of("item", "minecraft:apple", "preventUse", false),
                Map.of("id", "dimension:minecraft:the_nether"),
                Map.of("preventUse", true)), null, problems::add);
        assertEquals(json("""
                {"items": ["minecraft:stick", "#c:ingots", "!minecraft:iron_ingot", "@create",
                           {"preventUse": false, "id": "minecraft:apple"}],
                 "fluids": ["minecraft:lava"],
                 "recipes": ["#minecraft:smelting"],
                 "entities": ["@mobs"],
                 "dimensions": [{"id": "minecraft:the_nether"}]}"""), file);
        assertEquals(List.of("entry {\"preventUse\":true} has no id"), problems);
    }

    @Test
    void whatIsNoFlagGoesNextToTheRestrictions() {
        assertEquals(json("""
                {"grantedBy": {"items": ["minecraft:stick"]}, "global": true, "restrictions": {"preventUse": false},
                 "enchantments": ["minecraft:mending"]}"""),
                ScriptStage.toFile(List.of("enchantment:minecraft:mending"),
                        json("{'grantedBy': {'items': ['minecraft:stick']}, 'global': true, 'preventUse': false}"), Assertions::fail));
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }
}
