package com.gabinx.chapters;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * No static field may hold what belongs to one server or one connection: those go in {@code stage.ServerState} and
 * {@code stage.ClientState}. A static field that can change is listed here with the reason why it may.
 */
class StaticStateTest {
    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);
    /** The name of a static field, with its modifiers and type before it, and what it starts with after it. */
    private static final Pattern STATIC_FIELD = Pattern.compile(
            "(?m)^ {4,8}((?:(?:public|protected|private|static|final|volatile)\\s+)*static\\s+(?:(?:final|volatile)\\s+)*)"
                    + "([\\w.<>,?\\[\\] ]+?)\\s+(\\w+)\\s*(?:=\\s*([^;]*?))?;", Pattern.DOTALL);
    /** A final field that starts like this can still change inside. */
    private static final Pattern MUTABLE = Pattern.compile(
            "^(?:new\\s+(?:\\w*Map|\\w*Set|\\w*List|\\w*Deque|\\w*Queue|\\w*Cache|\\w*Memory|Atomic\\w+|ThreadLocal|\\w+\\[)"
                    + "|ConcurrentHashMap\\.|ThreadLocal\\.|Collections\\.synchronized)");

    //? if <26 {
    private static final Map<String, String> ALLOWED = Map.ofEntries(
            Map.entry("ServerState.current", "the state of the server itself"),
            Map.entry("ClientState.current", "the state of the connection itself"),
            Map.entry("EffectiveStages.ownership", "plugged in while the mod is constructed"),
            Map.entry("EffectiveStages.outOfReach", "plugged in while the mod is constructed"),
            Map.entry("Extensions.SLOTS", "registered while mods are constructed"),
            Map.entry("Extensions.EFFECTS", "registered while mods are constructed"),
            Map.entry("Extensions.SOURCES", "registered while mods are constructed"),
            Map.entry("Extensions.SCRIPTS", "registered while mods are constructed"),
            Map.entry("Extensions.closed", "whether every mod is constructed"),
            Map.entry("LoadingProblems.NOT_CONNECTED", "filled while the mod is constructed"),
            Map.entry("LoadingProblems.SLOWER", "what the installed versions of other mods can do"),
            Map.entry("RecipeViewerCompat.untold", "what the installed versions of other mods can do, until the player was told"),
            Map.entry("FtbCompat.teamsActive", "whether a mod is installed"),
            Map.entry("ChaptersJeiModPlugin.current", "what JEI shows: JEI makes a new one for each connection"),
            Map.entry("JeiCompleteLocks.last", "compared with the hash of every recipe before use, so another server is fine"),
            Map.entry("JeiOutputs.KNOWN", "compared with the content of the recipe before use, so another server is fine"),
            Map.entry("ChaptersEmiView.hidden", "what EMI shows, set again when the client's stages change"),
            Map.entry("ChaptersEmiView.shownFor", "what EMI shows, compared with the list EMI holds"),
            Map.entry("ChaptersEmiView.shownIndex", "what EMI shows, compared with the list EMI holds"),
            Map.entry("ChaptersEmiView.fullIndex", "what EMI shows, replaced when EMI loads"),
            Map.entry("ChaptersEmiView.fullReload", "what this EMI version can do"),
            Map.entry("ChaptersReiView.hidden", "what REI shows, set again when the client's stages change"),
            Map.entry("ChaptersReiView.loading", "whether REI loads its lists now"),
            Map.entry("ChaptersReiView.entries", "what REI shows, made again when REI makes its list for a server"),
            Map.entry("ChaptersReiView.shownFor", "what REI shows, forgotten when REI makes its list for a server"),
            Map.entry("EmiInternals.MISSING", "what this EMI version can do"),
            Map.entry("ChemicalGate.SIMULATING", "set and removed within one call"),
            Map.entry("ChemicalInteractionActor.ACTOR", "set and removed within one call"),
            Map.entry("FluidUtilMixin.CHAPTERS_FLUID_ACTOR", "set and removed within one call"),
            Map.entry("LockIndexCache.CACHE", "a folder on the disk of the client, for every server"),
            Map.entry("CreateMachines.WORKING", "set and removed within one call"),
            Map.entry("GenericGate.OWN_GATES", "filled while mods are constructed"),
            Map.entry("CoveredRecipeTypes.TYPES", "filled while mods are constructed and set up"),
            Map.entry("MachineOwners.MACHINES", "filled while mods are constructed"),
            Map.entry("MachineResults.SLOTS", "filled while mods are constructed"),
            Map.entry("HookCheck.APPLIED", "what the mixin plugin did to classes, once per run"),
            Map.entry("HookCheck.notShown", "what the mixin plugin did to classes, once per run"),
            Map.entry("HookCheck.missingAtStartup", "what the mixin plugin did to classes, once per run"));
    //?} else {
    /*private static final Map<String, String> ALLOWED = Map.ofEntries(
            Map.entry("ServerState.current", "the state of the server itself"),
            Map.entry("ClientState.current", "the state of the connection itself"),
            Map.entry("EffectiveStages.ownership", "plugged in while the mod is constructed"),
            Map.entry("EffectiveStages.outOfReach", "plugged in while the mod is constructed"),
            Map.entry("Extensions.SLOTS", "registered while mods are constructed"),
            Map.entry("Extensions.EFFECTS", "registered while mods are constructed"),
            Map.entry("Extensions.SOURCES", "registered while mods are constructed"),
            Map.entry("Extensions.SCRIPTS", "registered while mods are constructed"),
            Map.entry("Extensions.closed", "whether every mod is constructed"),
            Map.entry("LoadingProblems.NOT_CONNECTED", "filled while the mod is constructed"),
            Map.entry("LoadingProblems.SLOWER", "what the installed versions of other mods can do"),
            Map.entry("RecipeViewerCompat.untold", "what the installed versions of other mods can do, until the player was told"),
            Map.entry("FtbCompat.teamsActive", "whether a mod is installed"),
            Map.entry("ChaptersJeiModPlugin.current", "what JEI shows: JEI makes a new one for each connection"),
            Map.entry("JeiCompleteLocks.last", "compared with the hash of every recipe before use, so another server is fine"),
            Map.entry("JeiOutputs.KNOWN", "compared with the content of the recipe before use, so another server is fine"),
            Map.entry("ChaptersReiView.hidden", "what REI shows, set again when the client's stages change"),
            Map.entry("ChaptersReiView.loading", "whether REI loads its lists now"),
            Map.entry("ChaptersReiView.entries", "what REI shows, made again when REI makes its list for a server"),
            Map.entry("ChaptersReiView.shownFor", "what REI shows, forgotten when REI makes its list for a server"),
            Map.entry("ChemicalInteractionActor.ACTOR", "set and removed within one call"),
            Map.entry("FluidUtilMixin.CHAPTERS_FLUID_ACTOR", "set and removed within one call"),
            Map.entry("LockIndexCache.CACHE", "a folder on the disk of the client, for every server"),
            Map.entry("GenericGate.OWN_GATES", "filled while mods are constructed"),
            Map.entry("CoveredRecipeTypes.TYPES", "filled while mods are constructed and set up"),
            Map.entry("MachineOwners.MACHINES", "filled while mods are constructed"),
            Map.entry("MachineResults.SLOTS", "filled while mods are constructed"),
            Map.entry("HookCheck.APPLIED", "what the mixin plugin did to classes, once per run"),
            Map.entry("HookCheck.notShown", "what the mixin plugin did to classes, once per run"),
            Map.entry("HookCheck.missingAtStartup", "what the mixin plugin did to classes, once per run"));
    *///?}

    @Test
    void onlyKnownStaticFieldsCanChange() throws IOException {
        TreeSet<String> found = new TreeSet<>();
        try (Stream<Path> files = Files.walk(ProjectFiles.find("src/main/java/com/gabinx/chapters"))) {
            //? if <26 {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
            //?} else {
            /*for (Path file : files.filter(StaticStateTest::isCompiled).toList()) {
            *///?}
                String owner = file.getFileName().toString().replace(".java", "");
                Matcher field = STATIC_FIELD.matcher(COMMENT.matcher(Files.readString(file)).replaceAll(""));
                while (field.find()) {
                    boolean fixed = field.group(1).contains("final");
                    if (!fixed || field.group(4) != null && MUTABLE.matcher(field.group(4)).find()) {
                        found.add(owner + "." + field.group(3));
                    }
                }
            }
        }
        assertEquals(new TreeSet<>(ALLOWED.keySet()), found);
    }

    /** The classes for Mekanism stay out of the jar until it has a version for Minecraft 26. */
    //? if >=26 {
    /*private static boolean isCompiled(Path file) {
        return file.toString().endsWith(".java") && !file.toString().contains("mekanism");
    }
    *///?}
}
