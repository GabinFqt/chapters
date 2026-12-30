package com.gabinx.chapters.authoring;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.Restriction;
import com.gabinx.chapters.logic.StageFile;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The text that the stage commands write, and the datapack it goes in. */
class StageFileTest {
    private static final ResourceLocation STAGE = ResourceLocation.parse("mypack:iron_age");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static void assertJson(String expected, StageFile file) {
        JsonObject actual = file.json();
        actual.remove("$schema");
        assertEquals(json(expected), actual);
    }

    @Test
    void entriesGoToTheListOfTheirKind() {
        StageFile file = new StageFile();
        assertTrue(file.add(ContentKind.ITEM, "@create", new JsonObject()));
        assertTrue(file.add(ContentKind.ITEM, "!create:wrench", new JsonObject()));
        assertTrue(file.add(ContentKind.ITEM, "stick", new JsonObject()));
        assertTrue(file.add(ContentKind.RECIPE, "#minecraft:smelting", new JsonObject()));
        assertTrue(file.add(ContentKind.ENTITY, "# c:bosses", new JsonObject()));
        assertFalse(file.add(ContentKind.ITEM, "minecraft:stick", new JsonObject()), "it is there under its short name");
        assertJson("{'items': ['@create', '!create:wrench', 'minecraft:stick'], 'recipe_types': ['minecraft:smelting'],"
                + "'entities': ['#c:bosses']}", file);
        assertEquals(List.of("@create", "!create:wrench", "minecraft:stick", "recipe:#minecraft:smelting", "entity:#c:bosses"),
                file.entries().stream().map(StageFile.Entry::script).toList());
        assertEquals(1, file.remove("recipe_type:minecraft:smelting"));
        assertEquals(0, file.remove("entity:minecraft:pig"));
        StageJsonCheck.check(file.json(), problem -> assertEquals("", problem));
    }

    @Test
    void aFlagIsOnlyWrittenWhereItSaysSomethingNew() {
        StageFile file = StageFile.of(json("{'namespaces': ['create'], 'items': [{'item': 'minecraft:stick', 'hideInJei': false}]}"));
        assertEquals(1, file.flag("@create", Restriction.PICKUP, false));
        assertEquals(1, file.flag("minecraft:stick", Restriction.LOOT, true));
        assertJson("{'namespaces': [{'id': 'create', 'preventPickup': false}],"
                + "'items': [{'item': 'minecraft:stick', 'hideInJei': false, 'preventLoot': true}]}", file);

        assertEquals(1, file.flag("@create", Restriction.PICKUP, true));
        file.flagStage(Restriction.JEI, false);
        assertJson("{'restrictions': {'hideInViewers': false}, 'namespaces': ['create'],"
                + "'items': [{'item': 'minecraft:stick', 'hideInJei': false, 'preventLoot': true}]}", file);
        file.flagStage(Restriction.JEI, true);
        assertFalse(file.json().has("restrictions"));
    }

    @Test
    void aWholeModHasAListOfItsOwn() {
        StageFile file = StageFile.of(json("{'items': ['mod:@create']}"));
        assertFalse(file.add(ContentKind.ITEM, "mod:@create", new JsonObject()));
        assertTrue(file.add(ContentKind.ITEM, "@create", new JsonObject()), "the items and fluids of it are less");
        assertTrue(file.add(ContentKind.ITEM, "mod:@ae2", new JsonObject()));
        assertEquals(1, file.flag("mod:@ae2", Restriction.PICKUP, false));
        assertJson("{'mods': [{'id': 'ae2', 'preventPickup': false}], 'items': ['mod:@create', '@create']}", file);
        assertEquals(List.of("mod:@ae2", "mod:@create", "@create"),
                file.entries().stream().map(StageFile.Entry::script).toList());
        assertEquals(1, file.remove("mod:@ae2"));
        assertEquals(1, file.remove("mod:@create"));
        assertJson("{'items': ['@create']}", file);
    }

    @Test
    void aReplacementAndItsFlagNeverContradictEachOther() {
        ResourceLocation coal = ResourceLocation.parse("minecraft:coal");
        StageFile file = StageFile.of(json("{'items': [{'id': 'a:b', 'preventLoot': false}, 'a:c']}"));
        assertEquals(1, file.lootReplacement("a:b", coal));
        assertJson("{'items': [{'id': 'a:b', 'lootReplacement': 'minecraft:coal'}, 'a:c']}", file);
        file.lootReplacementOfStage(coal);
        assertEquals(1, file.flag("a:b", Restriction.LOOT, false));
        assertJson("{'restrictions': {'lootReplacement': 'minecraft:coal'}, 'items': [{'id': 'a:b', 'preventLoot': false}, 'a:c']}",
                file);
        file.lootReplacementOfStage(null);
        assertEquals(1, file.flag("a:b", Restriction.LOOT, false));
        assertJson("{'items': ['a:b', 'a:c']}", file);
    }

    @Test
    void whatItDoesNotKnowStays() {
        StageFile file = StageFile.of(json("{'_why': 'because', 'items': ['a:b'], 'requires': ['mypack:stone']}"));
        file.require(ResourceLocation.parse("mypack:wood"), true);
        file.remove("a:b");
        assertJson("{'_why': 'because', 'requires': ['mypack:stone', 'mypack:wood']}", file);
    }

    @Test
    void aFileOfAPersonIsNotTakenForOneOfTheCommand(@TempDir Path datapacks) throws IOException {
        GeneratedPack pack = new GeneratedPack(datapacks);
        Path file = pack.write(STAGE, new StageFile());
        assertEquals("data/mypack/chapters/stages/iron_age.json",
                datapacks.toAbsolutePath().normalize().resolve(GeneratedPack.NAME).relativize(file).toString().replace('\\', '/'));
        assertFalse(pack.isEditedByHand(STAGE));
        Files.writeString(file, Files.readString(file).replace("\n", "\r\n"));
        assertFalse(pack.isEditedByHand(STAGE), "other line ends are the same file");
        Files.writeString(file, "{\"items\": [\"minecraft:stick\"]}");
        assertTrue(pack.isEditedByHand(STAGE));

        ResourceLocation other = ResourceLocation.parse("mypack:by_hand");
        assertFalse(pack.isEditedByHand(other));
        Files.writeString(file.resolveSibling("by_hand.json"), "{}");
        assertTrue(pack.isEditedByHand(other));
    }

    @Test
    void anIdCannotLeaveTheDatapack(@TempDir Path datapacks) throws IOException {
        GeneratedPack pack = new GeneratedPack(datapacks);
        // Minecraft 26 refuses "..:x" by itself: a namespace has no way out of its folder any more.
        //? if <26 {
        for (String id : List.of("mypack:../../../../../outside", "..:x", "mypack:a/../b")) {
        //?} else {
        /*for (String id : List.of("mypack:../../../../../outside", "mypack:a/../b")) {
        *///?}
            assertThrows(IllegalArgumentException.class, () -> pack.write(ResourceLocation.parse(id), new StageFile()), id);
        }
        List<Path> written = new ArrayList<>();
        try (Stream<Path> files = Files.walk(datapacks)) {
            files.filter(Files::isRegularFile).forEach(written::add);
        }
        assertEquals(List.of(), written);
    }
}
