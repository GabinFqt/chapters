package com.gabinx.chapters;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** The dependency rule written in {@code com.gabinx.chapters.stage}'s {@code package-info.java}, read from the sources. */
class PackageRulesTest {
    private static final String ROOT = "com.gabinx.chapters.";
    /** The lowercase packages, then the outer class. Written out in full in the code counts too, not only imports. */
    private static final Pattern REFERENCE = Pattern.compile("com\\.gabinx\\.chapters\\.((?:[a-z_]+\\.)*[A-Z]\\w*|(?:[a-z_]+\\.)+\\*)");
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);

    /** Holds the log, the options and the attachments: everybody may use these three. */
    private static final List<String> SHARED = List.of("Chapters", "ChaptersConfig", "ChaptersRegistries");
    /** Plain types of the public API, which cannot move because other mods use them. They know nothing of the mod. */
    private static final List<String> API_TYPES = List.of("api.event.", "api.extension.", "api.TeamStageResult");

    private static final List<String> ON_THE_API = List.of("immersiveengineering");

    private static final Map<String, List<String>> ALLOWED = Map.of(
            "logic", List.of("logic."),
            "stage", concat(List.of("stage.", "logic."), API_TYPES, SHARED),
            "api", concat(List.of("api.", "stage.", "logic."), SHARED),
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

    /**
     * A mod that came after 3.0 only uses the public API, so that it can move to a mod of its own. What connects it, the
     * {@code Compat} class, stays behind then, as do the names of the locks in {@code Guards}.
     */
    @Test
    void newModsOnlyUseTheApi() throws IOException {
        List<String> broken = new ArrayList<>();
        for (String folder : List.of("compat", "mixin/compat")) {
            for (Path file : sources(folder)) {
                String mod = file.getParent().getFileName().toString();
                if (!ON_THE_API.contains(mod) || file.toString().endsWith("Compat.java")) {
                    continue;
                }
                for (String used : references(file)) {
                    if (!used.startsWith("api.") && !used.equals("hook.Guards") && !used.startsWith("compat." + mod + ".")) {
                        broken.add(file.getFileName() + " uses " + used);
                    }
                }
            }
        }
        assertEquals(List.of(), broken, "add what is missing to the API, other mods will need it too");
    }

    /** What keeps {@code logic} testable without a game: whatever the server knows comes in as a parameter. */
    @Test
    void logicDoesNotAskTheRunningServer() throws IOException {
        for (Path file : sources("logic")) {
            assertFalse(ProjectFiles.read(file).contains("ServerLifecycleHooks"), file.toString());
        }
    }

    /** What makes the exception above harmless: it cannot close a cycle. */
    @Test
    void typesSharedDownwardsUseNothingFromAbove() throws IOException {
        for (Path file : sources("api")) {
            String path = file.toString().replace('\\', '/');
            if (path.contains("/api/event/") || path.endsWith("/api/TeamStageResult.java")) {
                assertEquals(List.of(), references(file), path);
            }
            if (path.contains("/api/extension/")) {
                assertEquals(List.of(), references(file).stream().filter(used -> !used.startsWith("api.extension.")).toList(), path);
            }
        }
    }

    /** An internal type in a signature would be part of the promise that the API does not change. */
    @Test
    void theApiShowsNoInternalType() throws ReflectiveOperationException, IOException {
        List<String> shown = new ArrayList<>();
        for (Path file : sources("api")) {
            String path = file.toString().replace('\\', '/');
            String name = path.substring(path.indexOf("com/gabinx/")).replace(".java", "").replace('/', '.');
            if (!name.endsWith("package-info")) {
                collectSignatures(Class.forName(name, false, getClass().getClassLoader()), shown);
            }
        }
        assertEquals(List.of(), shown.stream()
                .filter(signature -> signature.replace(ROOT + "api.", "").contains(ROOT))
                .toList());
    }

    private static void collectSignatures(Class<?> type, List<String> found) {
        if (!isShown(type.getModifiers())) {
            return;
        }
        found.add(type.toGenericString() + " extends " + type.getGenericSuperclass() + List.of(type.getGenericInterfaces()));
        Stream.of(type.getDeclaredMethods(), type.getDeclaredConstructors(), type.getDeclaredFields())
                .flatMap(Stream::of)
                .filter(member -> isShown(((Member) member).getModifiers()))
                .forEach(member -> found.add(member instanceof Field field
                        ? field.toGenericString()
                        : ((Executable) member).toGenericString()));
        for (Class<?> nested : type.getDeclaredClasses()) {
            collectSignatures(nested, found);
        }
    }

    private static boolean isShown(int modifiers) {
        return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers);
    }

    private static List<String> references(Path file) throws IOException {
        String code = COMMENT.matcher(ProjectFiles.read(file)).replaceAll("");
        List<String> found = new ArrayList<>();
        Matcher matcher = REFERENCE.matcher(code);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }

    private static List<Path> sources(String packagePath) throws IOException {
        return ProjectFiles.sources(packagePath.replaceFirst("^/", ""));
    }

    @SafeVarargs
    private static List<String> concat(List<String>... lists) {
        return Stream.of(lists).flatMap(List::stream).toList();
    }
}
