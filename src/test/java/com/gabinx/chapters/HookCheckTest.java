package com.gabinx.chapters;

import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.HookCheck.Hook;
import com.gabinx.chapters.hook.HookCheck.HookedClass;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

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
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class HookCheckTest {
    /** An injector annotation, then the first method name after it. */
    private static final Pattern INJECTOR = Pattern.compile(
            "@(?:Inject|WrapOperation|WrapMethod|ModifyExpressionValue|ModifyReturnValue|ModifyVariable|ModifyArg)\\b.*?(chapters\\$\\w+)\\(",
            Pattern.DOTALL);

    private static final Hook FOUND = new Hook("chapters$found", "a");
    private static final Hook LOST = new Hook("chapters$lost", "b");
    private static final HookedClass HOOKED = new HookedClass("AMixin", "a.Target", null, List.of(FOUND, LOST));

    /** Mixin merges both handlers into the class. Only the one it found a place for is called. */
    @Test
    void handlerWithoutCallIsMissing() {
        ClassNode target = new ClassNode();
        target.methods.add(method("vanillaMethod", "handler$abc000$chapters$found"));
        target.methods.add(method("handler$abc000$chapters$found", null));
        target.methods.add(method("handler$abc001$chapters$lost", null));
        assertEquals(List.of(LOST), HookCheck.missing(HOOKED, target));
    }

    @Test
    void callFromTheHandlerItselfDoesNotCount() {
        ClassNode target = new ClassNode();
        target.methods.add(method("vanillaMethod", "chapters$found"));
        target.methods.add(method("bridge$chapters$lost$1", "chapters$lost"));
        assertEquals(List.of(LOST), HookCheck.missing(HOOKED, target));
    }

    @Test
    void mixinThatWasNeverAppliedMissesEverything() {
        assertEquals(List.of(FOUND, LOST), HookCheck.missing(HOOKED, null));
    }

    /**
     * So a new injector cannot fail in silence: it must say here which lock it carries. Read from the config, because
     * the Mekanism mixin of this branch is neither built nor declared.
     */
    @Test
    void everyInjectorOfTheModIsChecked() throws IOException {
        Map<String, Set<String>> inSources = new TreeMap<>();
        for (JsonElement declared : mixinConfig().getAsJsonArray("mixins")) {
            String path = declared.getAsString().replace('.', '/');
            Set<String> handlers = new TreeSet<>();
            Matcher matcher = INJECTOR.matcher(
                    Files.readString(ProjectFiles.find("src/main/java/com/gabinx/chapters/mixin/" + path + ".java")));
            while (matcher.find()) {
                handlers.add(matcher.group(1));
            }
            inSources.put(path.substring(path.lastIndexOf('/') + 1), handlers);
        }
        Map<String, Set<String>> checked = new TreeMap<>();
        for (HookedClass hooked : HookCheck.ALL) {
            Set<String> handlers = new TreeSet<>();
            hooked.hooks().forEach(hook -> handlers.add(hook.handler()));
            checked.put(hooked.mixin(), handlers);
        }
        assertEquals(inSources, checked);
    }

    /** An injector that finds no place must cost its lock, not the game. */
    @Test
    void noInjectorCanStopTheGame() throws IOException {
        assertEquals(0, mixinConfig().getAsJsonObject("injectors").get("defaultRequire").getAsInt());
        try (Stream<Path> files = Files.walk(ProjectFiles.find("src/main/java/com/gabinx/chapters/mixin"))) {
            for (Path file : files.filter(f -> f.toString().endsWith("Mixin.java")).toList()) {
                String source = Files.readString(file);
                assertFalse(source.contains("CAPTURE_FAILHARD"), file + " captures local variables");
                assertFalse(source.matches("(?s).*require\\s*=\\s*[1-9].*"), file + " requires an injector");
            }
        }
    }

    private static JsonObject mixinConfig() throws IOException {
        return JsonParser.parseString(
                Files.readString(ProjectFiles.find("src/main/resources/chapters.mixins.json"))).getAsJsonObject();
    }

    private static MethodNode method(String name, String called) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, "()V", null, null);
        if (called != null) {
            method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "a/Target", called, "()V", false));
        }
        return method;
    }
}
