package com.gabinx.chapters;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import com.gabinx.chapters.hook.HookCheck;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code neoforge.mods.toml} is the one list of the optional mods. It promises versions of them: the lowest and the one in
 * the usual runs are the two that are tested. Whatever else names these mods is compared with it here.
 */
class OptionalModsTest {
    /** Everything below the first bound and from the second one on. */
    private static final Pattern OUTSIDE = Pattern.compile("\\(,([^)]+)\\),\\[([^,]+),\\)");

    /** A mod id, or the constant that holds it. {@code isUsable(mod)} of the mixin plugin has the folders of the mixins. */
    private static final Pattern ASKED = Pattern.compile("isUsable\\((?:\"(\\w+)\"|([A-Z_]+))\\)");

    @Test
    void theLowestVersionsAreTheTestedOnes() throws IOException, InvalidVersionSpecificationException {
        Map<String, String> outside = outsideByMod();
        assertEquals(optionalMods(), outside.keySet(), "every optional mod names the versions that are not supported");
        Properties lowest = properties("lowest-versions.properties");
        Properties usual = properties("gradle.properties");
        for (Map.Entry<String, String> mod : outside.entrySet()) {
            String property = mod.getKey() + "_version";
            Matcher bounds = OUTSIDE.matcher(mod.getValue());
            assertTrue(bounds.matches(), mod.toString());
            assertTrue(lowest.containsKey(property) && usual.containsKey(property), "no version of " + mod.getKey());
            String tested = versionOf(lowest.getProperty(property));
            assertTrue(tested.matches(Pattern.quote(bounds.group(1)) + "([.+-].*)?"),
                    mod.getKey() + " is tested from " + tested + " and promised from " + bounds.group(1));
            VersionRange range = VersionRange.createFromVersionSpec(mod.getValue());
            assertFalse(range.containsVersion(new DefaultArtifactVersion(tested)), mod.getKey() + " " + tested);
            String current = versionOf(usual.getProperty(property));
            assertFalse(range.containsVersion(new DefaultArtifactVersion(current)), mod.getKey() + " " + current);
        }
    }

    /** The other kind of entry would stop the game, and with it a pack that only wants a newer JEI. */
    @Test
    void noOptionalModStopsTheGame() throws IOException {
        for (Config dependency : dependencies()) {
            if (dependency.get("type").equals("optional")) {
                assertEquals("[0,)", dependency.get("versionRange"), dependency.<String>get("modId"));
            }
            if (dependency.get("type").equals("discouraged")) {
                assertFalse(dependency.<String>get("reason").isBlank());
            }
        }
    }

    /** For an id that is not in the list, {@code InstalledMods} would accept every version. */
    @Test
    void theCodeNamesOnlyModsOfTheList() throws IOException {
        Set<String> named = new TreeSet<>();
        for (Path file : ProjectFiles.sources("")) {
            String code = ProjectFiles.read(file);
            Matcher asked = ASKED.matcher(code);
            while (asked.find()) {
                named.add(asked.group(1) != null ? asked.group(1) : constant(code, asked.group(2)));
            }
        }
        HookCheck.all().stream().map(HookCheck.HookedClass::mod).filter(Objects::nonNull).forEach(named::add);
        // What Chapters does for FTB Quests goes through FTB Library.
        named.add("ftbquests");
        assertEquals(optionalMods(), named);
    }

    /** With {@code -Plowest}, each of them is in some run with its lowest version. */
    @Test
    void theBuildRunsEachModOfTheList() throws IOException {
        String build = Files.readString(ProjectFiles.find("build.gradle.kts"));
        for (String mod : optionalMods()) {
            assertTrue(build.contains("runVersion(\"" + mod + "_version\")"), "no run has " + mod);
        }
    }

    /** Every GameTest run has a job with the lowest versions too, and the full workflow starts every group of the list. */
    @Test
    void theWorkflowRunsTheSameGameTestsWithTheLowestVersions() throws IOException {
        Set<String> groups = new TreeSet<>();
        for (String line : Files.readAllLines(ProjectFiles.find("scripts/test-runs.txt"))) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] run = line.split("\\s+");
            groups.add(run[3]);
            if (!run[4].equals("-")) {
                groups.add(run[4]);
            }
            boolean gameTests = !run[2].equals("report") && !run[2].equals("-");
            assertTrue(!gameTests || run[3].equals("perf") || !run[4].equals("-"), run[0] + " has no run with the lowest versions");
        }
        assertEquals(groups, groupsOf("full.yml"));
        assertTrue(groups.containsAll(groupsOf("build.yml")));
    }

    /** A folder of {@code versions/} that no job names would never be tested on GitHub. */
    @Test
    void theWorkflowsRunEveryMinecraft() throws IOException {
        Set<String> versions;
        try (Stream<Path> folders = Files.list(ProjectFiles.shared("versions"))) {
            versions = folders.filter(folder -> Files.exists(folder.resolve("gradle.properties")))
                    .map(folder -> "'" + folder.getFileName() + "'")
                    .collect(Collectors.toCollection(TreeSet::new));
        }
        assertEquals(versions, matrixOf("minecraft", "full.yml"));
        assertEquals(versions, matrixOf("minecraft", "build.yml"));
    }

    private static Set<String> groupsOf(String workflow) throws IOException {
        return matrixOf("group", workflow);
    }

    private static Set<String> matrixOf(String name, String workflow) throws IOException {
        Matcher matrix = Pattern.compile(name + ": \\[(.+)]").matcher(Files.readString(ProjectFiles.find(".github/workflows/" + workflow)));
        assertTrue(matrix.find(), workflow);
        return new TreeSet<>(List.of(matrix.group(1).split(", ")));
    }

    private static String constant(String code, String name) {
        Matcher value = Pattern.compile("String " + name + " = \"(\\w+)\"").matcher(code);
        assertTrue(value.find(), name);
        return value.group(1);
    }

    private static Set<String> optionalMods() throws IOException {
        return dependencies().stream()
                .filter(dependency -> dependency.get("type").equals("optional"))
                .map(dependency -> dependency.<String>get("modId"))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Map<String, String> outsideByMod() throws IOException {
        Map<String, String> outside = new TreeMap<>();
        for (Config dependency : dependencies()) {
            if (dependency.get("type").equals("discouraged")) {
                outside.put(dependency.get("modId"), dependency.get("versionRange"));
            }
        }
        return outside;
    }

    private static List<Config> dependencies() throws IOException {
        String toml = Files.readString(ProjectFiles.find("src/main/resources/META-INF/neoforge.mods.toml"))
                .replace("${mod_id}", "chapters");
        return new TomlParser().parse(toml).get("dependencies.chapters");
    }

    /** The version that the mod has in the game, from the one of its file: some put the version of Minecraft before it. */
    private static String versionOf(String file) {
        return file.replaceFirst("^1\\.21\\.1-", "");
    }

    private static Properties properties(String file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(ProjectFiles.find(file))) {
            properties.load(reader);
        }
        return properties;
    }
}
