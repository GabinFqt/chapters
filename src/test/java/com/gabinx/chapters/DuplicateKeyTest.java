package com.gabinx.chapters;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** A key written twice in a JSON file: the game keeps the last one without a word, and the other is lost. */
class DuplicateKeyTest {
    @Test
    void noJsonFileOfTheProjectHasAKeyTwice() throws IOException {
        List<Path> files = new ArrayList<>();
        for (String folder : List.of("src", "versions", "schema", "examples")) {
            Path root = ProjectFiles.shared(folder);
            try (Stream<Path> found = Files.walk(root)) {
                found.filter(path -> path.toString().endsWith(".json") && isWritten(root.relativize(path).toString()))
                        .forEach(files::add);
            }
        }
        assertFalse(files.stream().noneMatch(file -> file.endsWith("en_us.json")), "the language file should be among them");
        List<String> twice = new ArrayList<>();
        for (Path file : files) {
            try (Reader reader = Files.newBufferedReader(file)) {
                keysWrittenTwice(reader).forEach(key -> twice.add(file.getFileName() + ": " + key));
            }
        }
        assertEquals(List.of(), twice);
    }

    /**
     * Not what Gradle and the runs leave in {@code versions/}. The files of other stage mods for the import are samples, and
     * one of them is broken on purpose.
     */
    private static boolean isWritten(String path) {
        return !path.contains("import") && !path.matches("[^/\\\\]+[/\\\\](build|run).*");
    }

    @Test
    void aKeyIsOnlyComparedWithThoseOfItsObject() throws IOException {
        assertEquals(List.of("a", "c"), keysWrittenTwice(new StringReader(
                "{\"a\": {\"b\": 1}, \"b\": [{\"c\": 1, \"d\": 2, \"c\": 3}, {\"d\": 1}], \"a\": null}")).stream().sorted().toList());
    }

    private static List<String> keysWrittenTwice(Reader json) throws IOException {
        List<String> twice = new ArrayList<>();
        JsonReader reader = new JsonReader(json);
        read(reader, twice);
        return twice;
    }

    private static void read(JsonReader reader, List<String> twice) throws IOException {
        JsonToken next = reader.peek();
        if (next == JsonToken.BEGIN_OBJECT) {
            Set<String> seen = new HashSet<>();
            reader.beginObject();
            while (reader.hasNext()) {
                String key = reader.nextName();
                if (!seen.add(key)) {
                    twice.add(key);
                }
                read(reader, twice);
            }
            reader.endObject();
        } else if (next == JsonToken.BEGIN_ARRAY) {
            reader.beginArray();
            while (reader.hasNext()) {
                read(reader, twice);
            }
            reader.endArray();
        } else {
            reader.skipValue();
        }
    }
}
