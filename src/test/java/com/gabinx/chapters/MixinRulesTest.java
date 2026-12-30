package com.gabinx.chapters;

import com.gabinx.chapters.hook.Guards;
import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.HookCheck.HookedClass;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rules for mixins that CONTRIBUTING.md writes down, read from the sources: a change in the game or in another mod may
 * cost one lock, never the game, and never in silence.
 */
class MixinRulesTest {
    private static final String MIXINS = "src/main/java/com/gabinx/chapters/mixin";

    /** An injector annotation, then the first method name after it. */
    private static final Pattern INJECTOR = Pattern.compile(
            "@(?:Inject|WrapOperation|WrapMethod|ModifyExpressionValue|ModifyReturnValue|ModifyVariable|ModifyArg)\\b.*?(chapters\\$\\w+)\\(",
            Pattern.DOTALL);
    private static final Pattern ANY_INJECTOR = Pattern.compile("(?m)^    @(?!Guards|Shadow|Unique|Final|Mutable|Nullable|Override|SuppressWarnings)(\\w+)");
    /** One class, as a class or by its name. */
    private static final Pattern TARGET = Pattern.compile("@Mixin\\((?:value = )?(?:([\\w.]+)\\.class|targets = \"([^\"]+)\")");
    private static final Pattern LOCAL = Pattern.compile("@Local(\\([^)]*\\))?");

    /** They replace the code of the game, so two mods that do it to the same place cannot both work. */
    @Test
    void onlyInjectorsThatOtherModsCanShareAreUsed() throws IOException {
        Set<String> known = Set.of("Inject", "WrapOperation", "WrapMethod", "ModifyExpressionValue", "ModifyReturnValue",
                "ModifyVariable", "ModifyArg");
        forEachMixin((file, source) -> {
            Matcher used = ANY_INJECTOR.matcher(source);
            while (used.find()) {
                assertTrue(known.contains(used.group(1)), file + " uses @" + used.group(1));
            }
        });
    }

    /** {@code defaultRequire} says it once for all of them. */
    @Test
    void noInjectorIsRequired() throws IOException {
        JsonObject config = JsonParser.parseString(
                Files.readString(ProjectFiles.shared("src/main/resources/chapters.mixins.json"))).getAsJsonObject();
        assertEquals(0, config.getAsJsonObject("injectors").get("defaultRequire").getAsInt());
        forEachMixin((file, source) -> {
            assertFalse(source.matches("(?s).*\\b(require|expect|allow)\\s*=.*"), file + " has a rule of its own for a missing place");
            assertFalse(source.contains("LocalCapture"), file + " captures locals by position");
        });
    }

    /** By type, a variable that another mod adds or moves changes nothing. By position, it would give the wrong one. */
    @Test
    void localsAreFoundByTypeOnly() throws IOException {
        forEachMixin((file, source) -> {
            Matcher local = LOCAL.matcher(source);
            while (local.find()) {
                String how = local.group(1);
                assertTrue(how == null || how.equals("(argsOnly = true)"), file + " finds a local by its position: " + local.group());
            }
        });
    }

    /** So a new injector cannot fail in silence: it must say with {@link Guards} which lock it carries. */
    @Test
    void everyInjectorIsChecked() throws IOException {
        Map<String, Set<String>> inSources = new TreeMap<>();
        forEachMixin((file, source) -> {
            Set<String> handlers = new TreeSet<>();
            Matcher matcher = INJECTOR.matcher(source);
            while (matcher.find()) {
                handlers.add(matcher.group(1));
            }
            inSources.put(nameOf(file), handlers);
        });
        Map<String, Set<String>> checked = new TreeMap<>();
        for (HookedClass hooked : HookCheck.all()) {
            Set<String> handlers = new TreeSet<>();
            hooked.hooks().forEach(hook -> handlers.add(hook.handler()));
            checked.put(hooked.mixin(), handlers);
        }
        assertEquals(inSources, checked);
    }

    /** The folder decides whether a mixin is applied, and the class it names has to be the one that is looked for. */
    @Test
    void everyMixinHasItsModAndItsTarget() throws IOException {
        Map<String, String> inSources = new TreeMap<>();
        forEachMixin((file, source) -> {
            Path folder = file.getParent();
            Matcher target = TARGET.matcher(source);
            assertTrue(target.find(), file.toString());
            // A class inside another one is A.B in the code, and A$B for the game.
            String name = target.group(1) != null ? target.group(1).replace('.', '$') : target.group(2);
            inSources.put(nameOf(file), (folder.getParent().endsWith("compat") ? folder.getFileName() + " " : "")
                    + name.substring(name.lastIndexOf('.') + 1));
        });
        Map<String, String> listed = new TreeMap<>();
        HookCheck.all().forEach(hooked -> listed.put(hooked.mixin(), (hooked.mod() == null ? "" : hooked.mod() + " ")
                + hooked.target().substring(hooked.target().lastIndexOf('.') + 1)));
        assertEquals(inSources, listed);
    }

    /** A new Java compiler or mapping renumbers these classes, and nothing in the code says so. */
    @Test
    void noMixinTargetsAnAnonymousClass() {
        HookCheck.all().forEach(hooked -> assertFalse(hooked.target().matches(".*\\$\\d+"), hooked.toString()));
    }

    private interface Check {
        void read(Path file, String source);
    }

    private static void forEachMixin(Check check) throws IOException {
        List<Path> mixins = ProjectFiles.sources("mixin").stream()
                .filter(file -> file.toString().endsWith("Mixin.java"))
                .toList();
        assertFalse(mixins.isEmpty());
        for (Path file : mixins) {
            check.read(file, ProjectFiles.read(file));
        }
    }

    private static String nameOf(Path file) {
        return file.getFileName().toString().replace(".java", "");
    }
}
