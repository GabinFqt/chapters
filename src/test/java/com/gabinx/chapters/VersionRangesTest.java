package com.gabinx.chapters;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code neoforge.mods.toml} promises versions. The lowest and the one in the usual runs are the two that are tested. */
class VersionRangesTest {
    /** Mod id, then the property with its version, for the mods that a run has. */
    private static final Map<String, String> TESTED = Map.ofEntries(
            Map.entry("kubejs", "kubejs_version"),
            Map.entry("jei", "jei_version"),
            Map.entry("emi", "emi_version"),
            Map.entry("roughlyenoughitems", "rei_version"),
            Map.entry("jade", "jade_version"),
            Map.entry("mekanism", "mekanism_version"),
            Map.entry("create", "create_version"),
            Map.entry("ae2", "ae2_version"),
            Map.entry("curios", "curios_version"),
            Map.entry("accessories", "accessories_version"),
            Map.entry("ftblibrary", "ftb_library_version"),
            Map.entry("ftbteams", "ftb_teams_version"),
            Map.entry("ftbquests", "ftb_quests_version"));
    /** Everything below the first bound and from the second one on. */
    private static final Pattern OUTSIDE = Pattern.compile("\\(,([^)]+)\\),\\[([^,]+),\\)");

    @Test
    void theLowestVersionsAreTheTestedOnes() throws IOException, InvalidVersionSpecificationException {
        Map<String, String> outside = outsideByMod();
        assertEquals(new TreeMap<>(TESTED).keySet(), outside.keySet());
        Properties lowest = properties("lowest-versions.properties");
        Properties usual = properties("gradle.properties");
        for (Map.Entry<String, String> mod : outside.entrySet()) {
            String property = TESTED.get(mod.getKey());
            Matcher bounds = OUTSIDE.matcher(mod.getValue());
            assertTrue(bounds.matches(), mod.toString());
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
