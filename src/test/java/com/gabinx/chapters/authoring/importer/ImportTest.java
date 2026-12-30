package com.gabinx.chapters.authoring.importer;

import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

//? if <26 {
import java.net.URISyntaxException;
//?} else {
/*import com.gabinx.chapters.ProjectFiles;
*///?}

/** Files written as the documentation of each mod shows them, in {@code src/test/resources/import}. */
class ImportTest {
    //? if <26 {
    private static StageImport read(ImportSource source) throws IOException, URISyntaxException {
        Path folder = Path.of(ImportTest.class.getResource("/import/" + source.id()).toURI());
    //?} else {
    /*private static StageImport read(ImportSource source) throws IOException {
        Path folder = ProjectFiles.find("src/test/resources/import/" + source.id());
    *///?}
        Map<String, String> files = new TreeMap<>();
        try (Stream<Path> paths = Files.walk(folder)) {
            for (Path path : paths.filter(Files::isRegularFile).toList()) {
                files.put(folder.relativize(path).toString().replace('\\', '/'), Files.readString(path));
            }
        }
        StageImport read = source.read(files, BuiltInRegistries.BLOCK::containsKey);
        read.stages().forEach((id, file) ->
                StageJsonCheck.check(file.json(), problem -> assertEquals("", problem, "mistake in " + id)));
        return read;
    }

    private static void assertStage(StageImport read, String id, String expected) {
        StageFile file = read.stages().get(ResourceLocation.parse(id));
        assertTrue(file != null, id + " is not in " + read.stages().keySet());
        JsonObject actual = file.json();
        actual.remove("$schema");
        assertEquals(JsonParser.parseString(expected), actual, id);
    }

    private static void assertNote(StageImport read, String... parts) {
        assertTrue(read.notes().stream().anyMatch(note -> Stream.of(parts).allMatch(note::contains)),
                "no line with " + String.join(", ", parts) + " in\n" + String.join("\n", read.notes()));
    }

    @Test
    //? if <26 {
    void stagelock() throws IOException, URISyntaxException {
    //?} else {
    /*void stagelock() throws IOException {
    *///?}
        StageImport read = read(ImportSource.STAGELOCK);
        assertStage(read, "stagelock:iron_age", """
                {
                  "name": "Iron Age",
                  "global": true,
                  "requires": ["stagelock:stone_age"],
                  "grantedBy": {"advancements": ["minecraft:story/smelt_iron"]},
                  "items": [
                    {"id": "#c:gems/diamond", "preventPickup": false, "dropFromInventory": false, "hideInViewers": false},
                    {"id": "@mekanism", "preventPickup": false, "dropFromInventory": false, "hideInViewers": false},
                    {"id": "minecraft:beacon", "withStages": ["stagelock:nether"]},
                    {"id": "minecraft:diamond_sword", "components": {"minecraft:damage": 5}},
                    "!mekanism:configurator"
                  ],
                  "blocks": [{"id": "#c:ores/diamond", "preventBreak": false, "preventInteract": false}],
                  "fluids": [{"id": "#minecraft:lava", "dropFromInventory": false, "preventStationCraft": false, "hideInViewers": false}],
                  "entities": [{"id": "minecraft:witch", "preventInteract": false, "preventSpawn": false}]
                }
                """);
        // Two rules on the Nether: both stages are needed.
        assertStage(read, "stagelock:nether",
                "{'dimensions': [{'id': 'minecraft:the_nether', 'withStages': ['stagelock:iron_age']}], 'enchantments': ['minecraft:mending']}");
        assertStage(read, "stagelock:stone_age", """
                {
                  "items": [{"id": "minecraft:iron_axe", "preventPickup": false, "dropFromInventory": false, "hideInViewers": false, "preventUse": false}],
                  "recipes": ["minecraft:iron_pickaxe", "@create"],
                  "recipe_types": ["minecraft:blasting"]
                }
                """);
        // "a and b, or c".
        assertStage(read, "stagelock:a", "{'items': [{'id': 'minecraft:elytra', 'withStages': ['stagelock:b']}]}");
        assertStage(read, "stagelock:b", "{}");
        assertStage(read, "stagelock:c", "{'items': ['minecraft:elytra']}");
        assertNote(read, "items.json rule 3", "'not'");
        assertNote(read, "disguise_as");
        assertNote(read, "broken.json", "cannot be read");
        assertFalse(read.report("Stagelock", List.of()).contains("made or changed by hand"));
    }

    @Test
    //? if <26 {
    void historyStages() throws IOException, URISyntaxException {
    //?} else {
    /*void historyStages() throws IOException {
    *///?}
        StageImport read = read(ImportSource.HISTORY_STAGES);
        assertStage(read, "historystages:bronze_age", """
                {
                  "name": "Bronze Age",
                  "global": true,
                  "requires": ["historystages:stone_age"],
                  "items": [
                    "minecraft:iron_ingot",
                    "minecraft:blast_furnace",
                    {"id": "minecraft:diamond_sword", "preventPickup": false, "dropFromInventory": false},
                    "#c:ores/iron",
                    "@create",
                    "!create:andesite_alloy"
                  ],
                  "blocks": [
                    {"id": "minecraft:blast_furnace", "preventPlace": false, "preventBreak": false},
                    {"id": "@create", "preventPlace": false, "preventBreak": false}
                  ],
                  "recipes": ["minecraft:iron_pickaxe"],
                  "fluids": [
                    {"id": "minecraft:lava", "preventLoot": true},
                    {"id": "minecraft:water", "dropFromInventory": false, "preventTransfer": false, "preventLoot": true}
                  ],
                  "dimensions": ["minecraft:the_nether"],
                  "entities": [
                    {"id": "minecraft:zombie", "preventSpawn": false},
                    {"id": "minecraft:villager", "preventAttack": false, "preventSpawn": false},
                    {"id": "minecraft:ghast", "preventAttack": false, "preventInteract": false}
                  ],
                  "structures": ["minecraft:desert_pyramid", "#minecraft:village"],
                  "enchantments": [{"id": "minecraft:mending", "preventLoot": true}]
                }
                """);
        assertStage(read, "historystages:stone_age", """
                {
                  "name": "Stone Age",
                  "global": true,
                  "grantedBy": {
                    "advancements": ["minecraft:story/mine_stone"],
                    "kills": ["minecraft:zombie"],
                    "items": ["minecraft:cobblestone"]
                  }
                }
                """);
        assertNote(read, "stone_age.json", "interact");
        assertNote(read, "stone_age.json", "playtime");
        assertNote(read, "minecraft:sharpness", "min_level", "NOT translated");
        assertFalse(read.stages().get(ResourceLocation.parse("historystages:individual/magic")).json().has("global"));
        // "(magic or mining) and endgame", and the stage of the player with the same name as the global one.
        assertEquals(Set.of(
                Set.of("historystages:endgame", "historystages:individual/magic", "historystages:magic"),
                Set.of("historystages:endgame", "historystages:individual/magic", "historystages:mining")),
                waysToOpen(read, "minecraft:beacon"));
        assertFalse(read.stages().containsKey(ResourceLocation.parse("historystages:era")), "a file in _templates is a draft");
        assertNote(read, "minecraft:enchanted_book", "NOT translated");
        assertNote(read, "minecraft:phantom", "NOT translated");
        assertNote(read, "zones");
        assertNote(read, "bronze_age.json", "they can walk in");
        assertNote(read, "conditions to earn it", "items");
        assertNote(read, "lose_on_death");
        assertNote(read, "minecraft:diamond_sword", "preventUse");
    }

    private static Set<Set<String>> waysToOpen(StageImport read, String item) {
        Set<Set<String>> ways = new HashSet<>();
        read.stages().forEach((id, file) -> file.find(item).forEach(entry -> {
            Set<String> needed = new HashSet<>(Set.of(id.toString()));
            if (entry.options().has("withStages")) {
                entry.options().getAsJsonArray("withStages").forEach(stage -> needed.add(stage.getAsString()));
            }
            ways.add(needed);
        }));
        return ways;
    }

    @Test
    //? if <26 {
    void progressiveStages() throws IOException, URISyntaxException {
    //?} else {
    /*void progressiveStages() throws IOException {
    *///?}
        StageImport read = read(ImportSource.PROGRESSIVE_STAGES);
        assertStage(read, "progressivestages:iron_age", """
                {
                  "name": "Iron Age",
                  "global": true,
                  "requires": ["progressivestages:stone_age"],
                  "grantedBy": {"advancements": ["minecraft:story/smelt_iron"], "kills": ["#c:bosses"]},
                  "items": [
                    "minecraft:iron_pickaxe",
                    {"id": "minecraft:shield", "withStages": ["progressivestages:diamond"]},
                    "@create",
                    "#c:ingots/steel",
                    "#c:gems",
                    {"id": "minecraft:saddle", "preventPickup": false, "dropFromInventory": false, "preventCraft": false,
                     "hideInViewers": false, "preventUse": false, "preventLoot": true},
                    {"id": "minecraft:bucket", "preventPickup": false, "dropFromInventory": false, "hideInViewers": false, "preventUse": false},
                    "!create:wrench"
                  ],
                  "recipes": ["minecraft:blaze_powder"],
                  "blocks": [
                    {"id": "minecraft:anvil", "preventBreak": false},
                    {"id": "minecraft:crafting_table", "preventPlace": false, "preventBreak": false}
                  ],
                  "entities": [{"id": "minecraft:creeper", "preventAttack": false, "preventInteract": false}],
                  "structures": ["minecraft:stronghold", "#minecraft:village"],
                  "enchantments": ["minecraft:mending"]
                }
                """);
        // A folder with a stage.toml is one stage, named after the folder.
        assertStage(read, "progressivestages:diamond", """
                {"name": "Diamond Age", "requires": ["progressivestages:iron_age", "mypack:nether"], "dimensions": ["minecraft:the_end"]}
                """);
        assertNote(read, "name:netherite", "NOT translated");
        assertNote(read, "mypack:backpack");
        assertNote(read, "[enchants]", "max_levels");
        assertNote(read, "craft", "64");
        assertNote(read, "several conditions together");
        assertNote(read, "priority");
        assertNote(read, "broken.toml");
        assertNote(read, "iron_age.toml", "they can walk in");
        assertFalse(read.notes().stream().anyMatch(note -> note.contains("[structures] is NOT")), "they are translated");
        assertFalse(read.notes().stream().anyMatch(note -> note.contains("[crops]")), "an empty list is nothing to report");
    }
}
