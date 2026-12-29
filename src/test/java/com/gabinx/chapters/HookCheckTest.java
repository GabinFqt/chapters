package com.gabinx.chapters;

import com.gabinx.chapters.hook.HookCheck;
import com.gabinx.chapters.hook.HookCheck.Hook;
import com.gabinx.chapters.hook.HookCheck.HookedClass;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HookCheckTest {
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

    /** Two handlers of one mixin can have names that start alike. */
    @Test
    void aLongerNameIsAnotherHandler() {
        ClassNode target = new ClassNode();
        target.methods.add(method("vanillaMethod", "handler$abc000$chapters$found"));
        target.methods.add(method("otherMethod", "handler$abc001$chapters$lostAndFound"));
        assertEquals(List.of(LOST), HookCheck.missing(HOOKED, target));
    }

    @Test
    void mixinThatWasNeverAppliedMissesEverything() {
        assertEquals(List.of(FOUND, LOST), HookCheck.missing(HOOKED, null));
    }

    private static MethodNode method(String name, String called) {
        MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC, name, "()V", null, null);
        if (called != null) {
            method.instructions.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "a/Target", called, "()V", false));
        }
        return method;
    }
}
