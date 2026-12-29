package com.gabinx.chapters.hook;

import com.gabinx.chapters.hook.HookCheck.Hook;
import com.gabinx.chapters.hook.HookCheck.HookedClass;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the mixins that {@code chapters.mixins.json} lists from their class files: the game may not load such a class.
 */
final class MixinHooks {
    private static final String CONFIG = "chapters.mixins.json";
    private static final String MIXIN = "Lorg/spongepowered/asm/mixin/Mixin;";
    private static final String GUARDS = Type.getDescriptor(Guards.class);
    /** A mixin for another mod sits in the package of that mod. */
    private static final Pattern FOR_MOD = Pattern.compile("(?:^|\\.)compat\\.(\\w+)\\.");

    private MixinHooks() {
    }

    static List<HookedClass> read(ClassLoader classes) {
        List<HookedClass> found = new ArrayList<>();
        try (Reader config = new InputStreamReader(open(classes, CONFIG), StandardCharsets.UTF_8)) {
            JsonObject json = JsonParser.parseReader(config).getAsJsonObject();
            String root = json.get("package").getAsString() + ".";
            for (String side : List.of("mixins", "client")) {
                for (JsonElement mixin : json.getAsJsonArray(side)) {
                    found.add(read(classes, root, mixin.getAsString()));
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("The Chapters jar is damaged", e);
        }
        return List.copyOf(found);
    }

    private static HookedClass read(ClassLoader classes, String root, String mixin) throws IOException {
        ClassNode node = new ClassNode();
        try (InputStream file = open(classes, (root + mixin).replace('.', '/') + ".class")) {
            new ClassReader(file).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
        List<Hook> hooks = new ArrayList<>();
        for (MethodNode method : node.methods) {
            Object lock = valueOf(method.invisibleAnnotations, GUARDS, "value");
            if (lock != null) {
                boolean display = Boolean.TRUE.equals(valueOf(method.invisibleAnnotations, GUARDS, "display"));
                hooks.add(new Hook(method.name, (String) lock, display));
            }
        }
        return new HookedClass(mixin.substring(mixin.lastIndexOf('.') + 1), targetOf(node), modOf(mixin), List.copyOf(hooks));
    }

    /** The mod that a mixin is for, by its name in the config or its full class name. {@code null} for the game itself. */
    static String modOf(String mixin) {
        Matcher folder = FOR_MOD.matcher(mixin);
        return folder.find() ? folder.group(1) : null;
    }

    /** Given as a class, or as a name when the code cannot name it. */
    private static String targetOf(ClassNode mixin) {
        Object type = first(valueOf(mixin.invisibleAnnotations, MIXIN, "value"));
        Object name = first(valueOf(mixin.invisibleAnnotations, MIXIN, "targets"));
        return type == null ? (String) name : ((Type) type).getClassName();
    }

    private static Object first(Object list) {
        return list instanceof List<?> values && !values.isEmpty() ? values.getFirst() : null;
    }

    private static Object valueOf(List<AnnotationNode> annotations, String type, String key) {
        for (AnnotationNode annotation : annotations == null ? List.<AnnotationNode>of() : annotations) {
            if (annotation.desc.equals(type) && annotation.values != null) {
                int at = annotation.values.indexOf(key);
                return at < 0 ? null : annotation.values.get(at + 1);
            }
        }
        return null;
    }

    private static InputStream open(ClassLoader classes, String file) throws IOException {
        InputStream found = classes.getResourceAsStream(file);
        if (found == null) {
            throw new IOException("No " + file);
        }
        return found;
    }
}
