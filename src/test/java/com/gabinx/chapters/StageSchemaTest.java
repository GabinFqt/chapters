package com.gabinx.chapters;

import com.gabinx.chapters.logic.ContentKind;
import com.gabinx.chapters.logic.StageJsonCheck;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The schema that editors use is written by hand. This keeps its keys the same as those of the parser. */
class StageSchemaTest {
    private final JsonObject schema = JsonParser.parseString(
            Files.readString(ProjectFiles.find("schema/chapters-stage.schema.json"))).getAsJsonObject();

    StageSchemaTest() throws IOException {
    }

    @Test
    void theSchemaHasTheKeysOfTheParser() {
        JsonObject definitions = schema.getAsJsonObject("definitions");
        assertEquals(new TreeSet<>(StageJsonCheck.FILE_KEYS), keys(schema), "keys of a stage file");
        assertEquals(new TreeSet<>(StageJsonCheck.ENTRY_KEYS), keys(definitions.getAsJsonObject("entryObject")), "keys of an entry");
        assertEquals(new TreeSet<>(StageJsonCheck.FLAG_KEYS), keys(definitions.getAsJsonObject("flags")), "flags");
    }

    /** An editor must not underline an entry that works. */
    @Test
    void theSchemaTakesTheEntriesOfTheParser() {
        String pattern = schema.getAsJsonObject("definitions").getAsJsonObject("idOrGroup").get("pattern").getAsString();
        for (String entry : List.of("a:b", "stick", "#a:b", "@create", "!a:b", "! #a:b", "!@create", "mod:@create", "a b", "!!a:b", "@", "A:b")) {
            List<String> problems = new ArrayList<>();
            StageJsonCheck.checkEntry("items", entry, ContentKind.ITEM, problems::add);
            assertEquals(problems.isEmpty(), Pattern.compile(pattern).matcher(entry).find(), entry);
        }
    }

    private static TreeSet<String> keys(JsonObject object) {
        return new TreeSet<>(object.getAsJsonObject("properties").keySet());
    }
}
