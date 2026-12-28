package com.gabinx.chapters;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dependency rule written in {@code com.gabinx.chapters.stage}'s {@code package-info.java}, read from the sources. */
class PackageRulesTest {
    private static final String ROOT = "com.gabinx.chapters.";
    /** The lowercase packages, then the outer class. Written out in full in the code counts too, not only imports. */
    private static final Pattern REFERENCE = Pattern.compile("com\\.gabinx\\.chapters\\.((?:[a-z_]+\\.)*[A-Z]\\w*|(?:[a-z_]+\\.)+\\*)");
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);

    /** Holds the log, the options and the attachments: everybody may use these three. */
    private static final List<String> SHARED = List.of("Chapters", "ChaptersConfig", "ChaptersRegistries");
    /** Plain types of the public API, which cannot move because other mods use them. They know nothing of the mod. */
    private static final List<String> API_TYPES = List.of("api.event.", "api.TeamStageResult");

    private static final Map<String, List<String>> ALLOWED = Map.of(
            // StageDefinition is what a stage file says. It belongs in logic and is still in stage.
            "logic", List.of("logic.", "stage.StageDefinition"),
            "stage", concat(List.of("stage.", "logic."), API_TYPES, SHARED),
            // network for the four deprecated sync methods.
            "api", concat(List.of("api.", "stage.", "logic.", "network."), SHARED),
            "hook", List.of("hook."));

    @Test
    void corePackagesDoNotKnowWhatIsAboveThem() throws IOException {
        List<String> broken = new ArrayList<>();
        for (Map.Entry<String, List<String>> rule : ALLOWED.entrySet()) {
            for (Path file : sources(rule.getKey())) {
                for (String used : references(file)) {
                    if (rule.getValue().stream().noneMatch(used::startsWith)) {
                        broken.add(rule.getKey() + "/" + file.getFileName() + " uses " + used);
                    }
                }
            }
        }
        assertEquals(List.of(), broken, "see stage/package-info.java for the rule and how to plug something in");
    }

    /** What makes the two exceptions above harmless: neither can close a cycle. */
    @Test
    void typesSharedDownwardsUseNothingFromAbove() throws IOException {
        for (Path file : sources("api")) {
            String path = file.toString().replace('\\', '/');
            if (path.contains("/api/event/") || path.endsWith("/api/TeamStageResult.java")) {
                assertEquals(List.of(), references(file), path);
            }
        }
        Path definition = sources("stage").stream().filter(f -> f.endsWith("StageDefinition.java")).findFirst().orElseThrow();
        assertTrue(references(definition).stream().allMatch(used -> used.startsWith("logic.")), references(definition).toString());
    }

    private static List<String> references(Path file) throws IOException {
        String code = COMMENT.matcher(Files.readString(file)).replaceAll("");
        List<String> found = new ArrayList<>();
        Matcher matcher = REFERENCE.matcher(code);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    private static List<Path> sources(String packagePath) throws IOException {
        Path dir = ProjectFiles.find("src/main/java/" + ROOT.replace('.', '/') + packagePath);
        try (Stream<Path> files = Files.walk(dir)) {
            List<Path> found = files.filter(file -> file.toString().endsWith(".java")).toList();
            assertFalse(found.isEmpty(), "no source in " + dir);
            return found;
        }
    }

    @SafeVarargs
    private static List<String> concat(List<String>... lists) {
        return Stream.of(lists).flatMap(List::stream).toList();
    }
}
