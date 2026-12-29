package com.gabinx.chapters;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A message whose key is not in the language file shows the key to the player, and no other test would see it. */
class LanguageFileTest {
    /** One that ends with a dot is the start of several keys. */
    private static final Pattern KEY = Pattern.compile("\"((?:commands\\.)?chapters\\.[a-z_.]+)\"");
    /** The start of the keys that packs write for their own stages. */
    private static final Set<String> OF_PACKS = Set.of("chapters.stage");

    @Test
    void theCodeAndTheLanguageFileHaveTheSameKeys() throws IOException {
        Set<String> translated = new TreeSet<>(JsonParser.parseString(Files.readString(
                ProjectFiles.find("src/main/resources/assets/chapters/lang/en_us.json"))).getAsJsonObject().keySet());
        // Named by Jade.
        translated.removeIf(key -> key.startsWith("config.jade."));
        Set<String> used = usedKeys();

        List<String> missing = used.stream()
                .filter(key -> translated.stream().noneMatch(line -> key.endsWith(".") ? line.startsWith(key) : line.equals(key)))
                .toList();
        List<String> unused = translated.stream()
                .filter(line -> used.stream().noneMatch(key -> key.endsWith(".") ? line.startsWith(key) : line.equals(key)))
                // Written as a key and an ending.
                .filter(line -> !line.matches("commands\\.chapters\\.why\\.(stage|with|lock|locked|open)\\..+"))
                .toList();
        assertEquals(List.of(), missing, "used in the code and not translated");
        assertEquals(List.of(), unused, "translated and not used");
    }

    private static Set<String> usedKeys() throws IOException {
        Path sources = ProjectFiles.find("src/main/java/com/gabinx/chapters");
        Set<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.walk(sources)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = KEY.matcher(Files.readString(file));
                while (matcher.find()) {
                    found.add(matcher.group(1));
                }
            }
        }
        found.removeAll(OF_PACKS);
        found.remove("chapters.mixins.json");
        return found;
    }
}
